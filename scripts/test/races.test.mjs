import assert from 'node:assert/strict';
import { test } from 'node:test';
import { fetchSeasonRaces, getJson, planWrites } from '../lib/races.mjs';

const noWait = async () => {};
const respond = (status, body) => ({ ok: status === 200, status, json: async () => body });

const row = (position) => ({
  position: String(position),
  number: String(position),
  Driver: { driverId: `d${position}`, givenName: 'G', familyName: `F${position}` },
  Constructor: { constructorId: 'c', name: 'C' },
});

const page = (total, races) => ({ MRData: { total: String(total), RaceTable: { season: '2026', Races: races } } });
const race = (round, rows) => ({ season: '2026', round: String(round), raceName: `GP ${round}`, date: '2026-03-08', Results: rows });

test('joins a race split across two pages', async () => {
  const urls = [];
  const fetchImpl = async (url) => {
    urls.push(url);
    const first = page(102, [race(1, Array.from({ length: 99 }, (_, i) => row(i + 1))), race(2, [row(1)])]);
    return respond(200, url.includes('offset=0') ? first : page(102, [race(2, [row(2), row(3)])]));
  };

  const races = await fetchSeasonRaces('2026', { fetchImpl, wait: noWait });

  assert.equal(urls.length, 2);
  assert.deepEqual(races.map((r) => [r.round, r.resultsCount]), [[1, 99], [2, 3]]);
});

test('refuses a season with rows missing', async () => {
  const fetchImpl = async () => respond(200, page(5, [race(1, [row(1)])]));

  await assert.rejects(fetchSeasonRaces('2026', { fetchImpl, wait: noWait }), /1 filas de 5/);
});

test('retries a transient answer and gives up on a permanent one', async () => {
  let calls = 0;
  const flaky = async () => respond(++calls === 1 ? 429 : 200, { ok: true });
  assert.deepEqual(await getJson('u', { fetchImpl: flaky, wait: noWait }), { ok: true });

  await assert.rejects(getJson('u', { fetchImpl: async () => respond(404), wait: noWait }), /404/);
});

const stored = (round, results, extra = {}) => ({ round, results: Array.from({ length: results }, (_, i) => ({ position: i + 1 })), ...extra });

test('writes new and changed races, leaves equal ones alone', () => {
  const existing = new Map([
    ['round_01', { results: stored(1, 2).results, round: 1, updatedAt: 'yesterday' }],
    ['round_02', stored(2, 2)],
  ]);
  const penalised = { round: 2, results: [{ position: 2 }, { position: 1 }] };

  const plan = planWrites([stored(1, 2), penalised, stored(3, 2)], existing);

  assert.deepEqual(plan.unchanged.map((x) => x.id), ['round_01']);
  assert.deepEqual(plan.write.map((x) => x.id), ['round_02', 'round_03']);
});

test('never replaces a classification with a shorter or empty one', () => {
  const plan = planWrites([stored(1, 12), stored(2, 0)], new Map([['round_01', stored(1, 22)]]));

  assert.deepEqual(plan.write, []);
  assert.deepEqual(plan.skipped.map((x) => x.id), ['round_01', 'round_02']);
});

test('completes a race stored with only part of its drivers', () => {
  const plan = planWrites([stored(5, 22)], new Map([['round_05', stored(5, 12)]]));

  assert.deepEqual(plan.write.map((x) => x.id), ['round_05']);
});
