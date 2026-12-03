// Race results from Jolpica, in the shape of the Firestore documents the app reads
// (`races_<season>/round_NN`), and the rules deciding what is worth writing. No Firebase here.

const BASE = 'https://api.jolpi.ca/ergast/f1';
/** Jolpica never returns more rows than this, whatever `limit` asks for: results MUST be paged. */
export const PAGE_SIZE = 100;
/** First season the app lets the user browse. */
export const FIRST_SEASON = 2023;

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

export async function getJson(url, { fetchImpl = fetch, wait = sleep, attempts = 5 } = {}) {
  for (let attempt = 1; ; attempt++) {
    // Stay under Jolpica's burst limit.
    await wait(350);
    const response = await fetchImpl(url, { headers: { 'User-Agent': 'stint-results-sync' } });
    if (response.ok) return response.json();
    // 403 is included because Jolpica's CDN has answered it to a request that worked a minute later.
    const transient = response.status === 429 || response.status === 403 || response.status >= 500;
    if (!transient || attempt === attempts) throw new Error(`Jolpica ${response.status}: ${url}`);
    await wait(5000 * attempt);
  }
}

export async function currentSeason(options) {
  return (await getJson(`${BASE}/current.json?limit=1`, options)).MRData.RaceTable.season;
}

export function formatRace(race) {
  const results = (race.Results || []).map((r) => ({
    position: parseInt(r.position, 10) || 0,
    positionText: r.positionText || '',
    points: parseFloat(r.points) || 0,
    driverId: r.Driver?.driverId || '',
    permanentNumber: r.Driver?.permanentNumber || r.number || '',
    driverCode: r.Driver?.code || '',
    givenName: r.Driver?.givenName || '',
    familyName: r.Driver?.familyName || '',
    fullName: `${r.Driver?.givenName || ''} ${r.Driver?.familyName || ''}`.trim(),
    constructorId: r.Constructor?.constructorId || '',
    constructorName: r.Constructor?.name || '',
    grid: parseInt(r.grid, 10) || 0,
    laps: parseInt(r.laps, 10) || 0,
    status: r.status || '',
    time: r.Time?.time || null,
    timeMillis: r.Time?.millis ? parseInt(r.Time.millis, 10) : null,
    fastestLapRank: r.FastestLap?.rank ? parseInt(r.FastestLap.rank, 10) : null,
    fastestLapTime: r.FastestLap?.Time?.time || null,
  }));
  return {
    season: race.season,
    round: parseInt(race.round, 10),
    raceName: race.raceName,
    circuitId: race.Circuit?.circuitId || '',
    circuitName: race.Circuit?.circuitName || '',
    country: race.Circuit?.Location?.country || '',
    locality: race.Circuit?.Location?.locality || '',
    date: race.date,
    time: race.time || null,
    resultsCount: results.length,
    results,
  };
}

/** Every finished race of a season. A race can be split across two pages: its rows are joined. */
export async function fetchSeasonRaces(season, options) {
  const byRound = new Map();
  let offset = 0;
  let total = 0;
  let rows = 0;
  do {
    const url = `${BASE}/${season}/results.json?limit=${PAGE_SIZE}&offset=${offset}`;
    const data = (await getJson(url, options)).MRData;
    total = parseInt(data.total, 10) || 0;
    for (const race of data.RaceTable.Races) {
      if (!byRound.has(race.round)) byRound.set(race.round, { ...race, Results: [] });
      byRound.get(race.round).Results.push(...race.Results);
      rows += race.Results.length;
    }
    offset += PAGE_SIZE;
  } while (offset < total);

  // Never publish a partial season as if it were complete.
  if (rows !== total) throw new Error(`Temporada ${season}: llegaron ${rows} filas de ${total}`);
  return [...byRound.values()].map(formatRace).sort((a, b) => a.round - b.round);
}

export const documentId = (race) => `round_${String(race.round).padStart(2, '0')}`;

/** Same content regardless of key order, ignoring when it was written. */
function fingerprint(value) {
  if (Array.isArray(value)) return `[${value.map(fingerprint).join(',')}]`;
  if (value && typeof value === 'object') {
    return `{${Object.keys(value)
      .filter((key) => key !== 'updatedAt')
      .sort()
      .map((key) => `${key}:${fingerprint(value[key])}`)
      .join(',')}}`;
  }
  return JSON.stringify(value ?? null);
}

/**
 * What to do with each race given the documents already stored (`Map<id, data>`): write new or
 * changed ones (post-race penalties), leave equal ones alone, and never replace a classification
 * with a shorter one.
 */
export function planWrites(races, existing) {
  const plan = { write: [], unchanged: [], skipped: [] };
  for (const race of races) {
    const id = documentId(race);
    const stored = existing.get(id);
    if (race.results.length === 0) {
      plan.skipped.push({ id, reason: 'sin resultados' });
    } else if ((stored?.results?.length ?? 0) > race.results.length) {
      plan.skipped.push({ id, reason: `llegan ${race.results.length} resultados y hay ${stored.results.length}` });
    } else if (stored && fingerprint(stored) === fingerprint(race)) {
      plan.unchanged.push({ id, race });
    } else {
      plan.write.push({ id, race });
    }
  }
  return plan;
}
