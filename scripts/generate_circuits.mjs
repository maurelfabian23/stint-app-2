#!/usr/bin/env node
// Builds the circuit outlines bundled with the app from the GPS positions published by OpenF1.
//
//   node generate_circuits.mjs [--year 2026] [--only monza,spa] [--missing-only]
//
// Older seasons are added with --year 2025 --missing-only: it keeps the newer outlines and only
// builds the circuits that have none.
//
// For every circuit of the season's calendar it takes the fastest qualifying laps of different
// drivers, averages their positions into one closed outline, marks where sectors 2 and 3 start and
// writes core/data/src/main/assets/circuits/<circuitId>.json (circuitId as used by Jolpica).
// Circuits whose weekend has not been run yet use the latest earlier season at the same track.
//
// Read-only public APIs, no credentials. OpenF1 data is licensed CC BY-NC-SA 4.0.

import { existsSync, mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const OPENF1 = 'https://api.openf1.org/v1';
const JOLPICA = 'https://api.jolpi.ca/ergast/f1';
const FIRST_OPENF1_YEAR = 2023;
const OUT_DIR = join(dirname(fileURLToPath(import.meta.url)), '..', 'core', 'data', 'src', 'main', 'assets', 'circuits');

const LAPS_TO_AVERAGE = 5;
const RESAMPLE = 720;
const OUTPUT_POINTS = 360;
/** Size of the longest side of the stored outline. */
const BOX = 1000;
/** A lap this far (metres, mean) from the others is a GPS glitch or an excursion. */
const OUTLIER_METRES = 12;

const args = process.argv.slice(2);
const option = (name) => (args.includes(name) ? args[args.indexOf(name) + 1] : undefined);
const season = Number(option('--year') ?? new Date().getUTCFullYear());
const only = option('--only')?.split(',');
const missingOnly = args.includes('--missing-only');

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function getJson(url) {
  for (let attempt = 0; attempt < 6; attempt++) {
    await sleep(url.startsWith(OPENF1) ? 2100 : 400);
    const response = await fetch(url);
    if (response.ok) return response.json();
    // OpenF1 answers 404 when it has no data.
    if (response.status === 404) return [];
    if (response.status !== 429 && response.status < 500) throw new Error(`${response.status} ${url}`);
    await sleep(15000 * (attempt + 1));
  }
  throw new Error(`Gave up: ${url}`);
}

const sessionsByYear = new Map();
async function sessions(year) {
  if (!sessionsByYear.has(year)) sessionsByYear.set(year, await getJson(`${OPENF1}/sessions?year=${year}`));
  return sessionsByYear.get(year);
}

/** Qualifying sessions of this track already run: the race weekend of the season first, then older ones. */
async function candidateSessions(raceDate) {
  const race = Date.parse(`${raceDate}T23:59:59Z`);
  const weekend = (await sessions(season)).filter(
    (s) => !s.is_cancelled && race - Date.parse(s.date_start) >= 0 && race - Date.parse(s.date_start) < 4 * 86400e3,
  );
  if (weekend.length === 0) return [];
  const circuitKey = weekend[0].circuit_key;
  const found = [];
  for (let year = season; year >= FIRST_OPENF1_YEAR; year--) {
    const pool = year === season ? weekend : await sessions(year);
    found.push(
      ...pool.filter(
        (s) => s.circuit_key === circuitKey && s.session_name === 'Qualifying' && !s.is_cancelled &&
          Date.parse(s.date_end) < Date.now(),
      ),
    );
    if (found.length > 0) break;
  }
  return found;
}

const distance = (a, b) => Math.hypot(a.x - b.x, a.y - b.y);

function interpolateAt(samples, time) {
  const after = samples.findIndex((s) => s.t >= time);
  if (after <= 0) return null;
  const a = samples[after - 1];
  const b = samples[after];
  const f = (time - a.t) / (b.t - a.t || 1);
  return { x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f, t: time };
}

/** Positions of one lap, from the exact moment it started to the moment it ended. */
async function lapTrace(sessionKey, lap) {
  const start = Date.parse(lap.date_start);
  const end = start + lap.lap_duration * 1000;
  const iso = (ms) => encodeURIComponent(new Date(ms).toISOString().replace('Z', '+00:00'));
  const raw = await getJson(
    `${OPENF1}/location?session_key=${sessionKey}&driver_number=${lap.driver_number}` +
      `&date%3E=${iso(start - 1500)}&date%3C=${iso(end + 1500)}`,
  );
  const samples = raw
    .filter((p) => p.x !== 0 || p.y !== 0)
    .map((p) => ({ t: Date.parse(p.date), x: p.x, y: p.y }))
    .sort((a, b) => a.t - b.t);
  const first = interpolateAt(samples, start);
  const last = interpolateAt(samples, end);
  if (!first || !last) return null;
  const points = [first, ...samples.filter((s) => s.t > start && s.t < end), last];
  if (points.length < 150) return null;

  const lengths = [0];
  for (let i = 1; i < points.length; i++) lengths.push(lengths[i - 1] + distance(points[i - 1], points[i]));
  const total = lengths.at(-1) + distance(points.at(-1), points[0]);

  // Evenly spaced along the closed loop, so that laps can be averaged point by point.
  const loop = [...points, points[0]];
  const loopLengths = [...lengths, total];
  const resampled = [];
  let j = 1;
  for (let i = 0; i < RESAMPLE; i++) {
    const target = (total * i) / RESAMPLE;
    while (loopLengths[j] < target) j++;
    const f = (target - loopLengths[j - 1]) / (loopLengths[j] - loopLengths[j - 1] || 1);
    resampled.push({
      x: loop[j - 1].x + (loop[j].x - loop[j - 1].x) * f,
      y: loop[j - 1].y + (loop[j].y - loop[j - 1].y) * f,
    });
  }

  const fractionAt = (time) => {
    const k = points.findIndex((p) => p.t >= time);
    if (k <= 0) return null;
    const f = (time - points[k - 1].t) / (points[k].t - points[k - 1].t || 1);
    return (lengths[k - 1] + (lengths[k] - lengths[k - 1]) * f) / total;
  };
  const s1 = lap.duration_sector_1;
  const s2 = lap.duration_sector_2;
  return {
    resampled,
    metres: total / 10,
    sector2: s1 ? fractionAt(start + s1 * 1000) : null,
    sector3: s1 && s2 ? fractionAt(start + (s1 + s2) * 1000) : null,
  };
}

const median = (values) => {
  const sorted = values.filter((v) => v !== null).sort((a, b) => a - b);
  return sorted.length ? sorted[Math.floor(sorted.length / 2)] : null;
};

const average = (traces) =>
  traces[0].resampled.map((_, i) => ({
    x: traces.reduce((sum, t) => sum + t.resampled[i].x, 0) / traces.length,
    y: traces.reduce((sum, t) => sum + t.resampled[i].y, 0) / traces.length,
  }));

async function tracesFor(session) {
  const laps = (await getJson(`${OPENF1}/laps?session_key=${session.session_key}`))
    .filter((l) => l.lap_duration && l.date_start && !l.is_pit_out_lap)
    .sort((a, b) => a.lap_duration - b.lap_duration);
  const traces = [];
  const drivers = new Set();
  for (const lap of laps) {
    if (traces.length === LAPS_TO_AVERAGE || drivers.size === LAPS_TO_AVERAGE * 2) break;
    if (drivers.has(lap.driver_number)) continue;
    drivers.add(lap.driver_number);
    const trace = await lapTrace(session.session_key, lap);
    if (trace) traces.push(trace);
  }
  return traces;
}

/** Rotates the outline so the start straight is horizontal and below the track, then fits the box. */
function layOut(outline) {
  const before = outline.at(-8);
  const after = outline[8];
  let angle = -Math.atan2(after.y - before.y, after.x - before.x);
  const rotate = (p, a) => ({ x: p.x * Math.cos(a) - p.y * Math.sin(a), y: p.x * Math.sin(a) + p.y * Math.cos(a) });
  const centreY = outline.reduce((sum, p) => sum + rotate(p, angle).y, 0) / outline.length;
  if (rotate(outline[0], angle).y > centreY) angle += Math.PI;

  const rotated = outline.map((p) => rotate(p, angle));
  const minX = Math.min(...rotated.map((p) => p.x));
  const maxX = Math.max(...rotated.map((p) => p.x));
  const minY = Math.min(...rotated.map((p) => p.y));
  const maxY = Math.max(...rotated.map((p) => p.y));
  const scale = BOX / Math.max(maxX - minX, maxY - minY);
  return {
    // Screen coordinates: y grows downwards.
    points: rotated.map((p) => [Math.round((p.x - minX) * scale), Math.round((maxY - p.y) * scale)]),
    width: Math.round((maxX - minX) * scale),
    height: Math.round((maxY - minY) * scale),
    // Lets the app place live car coordinates (same system as OpenF1) on this outline.
    transform: {
      angle: Number(angle.toFixed(6)),
      minX: Number(minX.toFixed(2)),
      maxY: Number(maxY.toFixed(2)),
      scale: Number(scale.toFixed(8)),
    },
  };
}

async function build(circuitId, raceDate) {
  for (const session of await candidateSessions(raceDate)) {
    let traces = await tracesFor(session);
    if (traces.length < 2) continue;

    const reference = traces[0].resampled.map((_, i) => ({
      x: median(traces.map((t) => t.resampled[i].x)),
      y: median(traces.map((t) => t.resampled[i].y)),
    }));
    const offset = (t) => t.resampled.reduce((sum, p, i) => sum + distance(p, reference[i]), 0) / RESAMPLE / 10;
    const kept = traces.filter((t) => offset(t) <= OUTLIER_METRES);
    if (kept.length >= 2) traces = kept;

    const outline = average(traces).filter((_, i) => i % (RESAMPLE / OUTPUT_POINTS) === 0);
    const sector2 = median(traces.map((t) => t.sector2));
    const sector3 = median(traces.map((t) => t.sector3));
    const laidOut = layOut(outline);
    const document = {
      circuitId,
      source: { provider: 'OpenF1', season: session.year, sessionKey: session.session_key, laps: traces.length },
      width: laidOut.width,
      height: laidOut.height,
      // Index of the first point of each sector; empty when OpenF1 gave no sector times.
      sectorStarts: sector2 && sector3 ? [0, Math.round(sector2 * OUTPUT_POINTS), Math.round(sector3 * OUTPUT_POINTS)] : [],
      transform: laidOut.transform,
      points: laidOut.points,
    };
    writeFileSync(join(OUT_DIR, `${circuitId}.json`), `${JSON.stringify(document)}\n`);
    const metres = median(traces.map((t) => t.metres));
    console.log(
      `OK   ${circuitId.padEnd(15)} ${session.year} ${session.session_key} laps=${traces.length} ` +
        `length=${(metres / 1000).toFixed(3)}km sectors=${document.sectorStarts.join('/')}`,
    );
    return true;
  }
  console.log(`MISS ${circuitId}: OpenF1 has no usable qualifying laps`);
  return false;
}

mkdirSync(OUT_DIR, { recursive: true });
const calendar = (await getJson(`${JOLPICA}/${season}.json?limit=100`)).MRData.RaceTable.Races;
let missing = 0;
for (const race of calendar) {
  const circuitId = race.Circuit.circuitId;
  if (only && !only.includes(circuitId)) continue;
  if (missingOnly && existsSync(join(OUT_DIR, `${circuitId}.json`))) continue;
  try {
    if (!(await build(circuitId, race.date))) missing++;
  } catch (error) {
    console.log(`FAIL ${circuitId}: ${error.message}`);
    missing++;
  }
}
console.log(`Done. ${missing} circuit(s) missing.`);
process.exitCode = missing ? 1 : 0;
