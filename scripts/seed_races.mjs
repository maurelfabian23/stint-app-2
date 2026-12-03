#!/usr/bin/env node
// Copies finished race results from Jolpica to Firestore (`races_<season>/round_NN`).
//
//   node seed_races.mjs                 current season
//   node seed_races.mjs 2024 2025       those seasons
//   node seed_races.mjs --all           every season since 2023
//   ... --dry-run                       fetch and report only: no credentials, nothing written
//
// Safe to run as often as wanted: only new or changed races are written. The sync-results workflow
// runs it after every race weekend. Credentials come ONLY from GOOGLE_APPLICATION_CREDENTIALS.

import { existsSync } from 'node:fs';
import { FIRST_SEASON, currentSeason, documentId, fetchSeasonRaces, planWrites } from './lib/races.mjs';

const args = process.argv.slice(2);
const dryRun = args.includes('--dry-run');
const all = args.includes('--all');
const requested = args.filter((arg) => !arg.startsWith('--'));

const invalid = [
  ...requested.filter((season) => !/^\d{4}$/.test(season)),
  ...args.filter((arg) => arg.startsWith('--') && !['--dry-run', '--all'].includes(arg)),
];
if (invalid.length > 0) {
  console.error(`❌ Argumentos no válidos: ${invalid.join(' ')}`);
  process.exit(1);
}

async function openFirestore() {
  const credentialsPath = process.env.GOOGLE_APPLICATION_CREDENTIALS;
  if (!credentialsPath || !existsSync(credentialsPath)) {
    console.error('\n❌ ERROR: GOOGLE_APPLICATION_CREDENTIALS no apunta a un archivo de credenciales válido.');
    console.error('\n📋 Pasos:');
    console.error('   1. Consola de Firebase -> Configuración del proyecto -> Cuentas de servicio.');
    console.error('   2. "Generar nueva clave privada" y guarda el JSON FUERA del repositorio.');
    console.error('   3. Ejecuta: GOOGLE_APPLICATION_CREDENTIALS=/ruta/a/clave.json node seed_races.mjs [temporada]');
    console.error('\n   Para probar sin credenciales ni escribir nada: node seed_races.mjs --dry-run\n');
    process.exit(1);
  }
  const { initializeApp, applicationDefault } = await import('firebase-admin/app');
  const { getFirestore } = await import('firebase-admin/firestore');
  initializeApp({ credential: applicationDefault() });
  return getFirestore();
}

async function seasonsToSync() {
  if (all) {
    const current = Number(await currentSeason());
    return Array.from({ length: current - FIRST_SEASON + 1 }, (_, i) => String(FIRST_SEASON + i));
  }
  return requested.length > 0 ? requested : [await currentSeason()];
}

async function syncSeason(db, season) {
  const races = await fetchSeasonRaces(season);
  if (races.length === 0) {
    console.log(`${season}: todavía no hay carreras terminadas.`);
    return;
  }

  const collection = db?.collection(`races_${season}`);
  const stored = collection ? (await collection.get()).docs : [];
  const plan = planWrites(races, new Map(stored.map((doc) => [doc.id, doc.data()])));

  for (const { id, race } of plan.write) {
    const winner = race.results.find((r) => r.position === 1);
    console.log(`  ${dryRun ? '(simulado) ' : ''}${id} ${race.raceName}: ${race.results.length} resultados, ganó ${winner?.fullName ?? '—'}`);
    await collection?.doc(id).set({ ...race, updatedAt: new Date().toISOString() }, { merge: true });
  }
  for (const { id, reason } of plan.skipped) console.warn(`  ⚠️ ${id} no se toca: ${reason}`);

  const last = documentId(races.at(-1));
  console.log(`${season}: ${races.length} carreras (hasta ${last}), ${plan.write.length} ${dryRun ? 'por escribir' : 'escritas'}, ${plan.unchanged.length} sin cambios.`);
}

try {
  const db = dryRun ? null : await openFirestore();
  for (const season of await seasonsToSync()) await syncSeason(db, season);
} catch (error) {
  console.error('\n❌ Ocurrió un error durante la sincronización:', error.message);
  process.exit(1);
}
