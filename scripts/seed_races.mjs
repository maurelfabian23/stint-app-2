import { initializeApp, cert } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { readFileSync, existsSync, readdirSync } from 'fs';
import { resolve, dirname } from 'path';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = dirname(__filename);

let serviceAccountPath = resolve(__dirname, 'serviceAccountKey.json');

if (!existsSync(serviceAccountPath)) {
  const adminSdkFile = readdirSync(__dirname).find(f => f.includes('firebase-adminsdk') && f.endsWith('.json'));
  if (adminSdkFile) {
    serviceAccountPath = resolve(__dirname, adminSdkFile);
  }
}

if (!existsSync(serviceAccountPath)) {
  console.error('\n❌ ERROR: No se encontró el archivo de credenciales de Firebase Admin.');
  console.error(`   Esperado en: ${serviceAccountPath}`);
  console.error('\n📋 Pasos para obtenerlo:');
  console.error('   1. Ve a la Consola de Firebase -> Configuración del proyecto (icono de engranaje).');
  console.error('   2. Ve a la pestaña "Cuentas de servicio" (Service accounts).');
  console.error('   3. Haz clic en "Generar nueva clave privada" (Generate new private key).');
  console.error('   4. Guarda el archivo descargado como "serviceAccountKey.json" dentro de la carpeta "scripts/".\n');
  process.exit(1);
}

const serviceAccount = JSON.parse(readFileSync(serviceAccountPath, 'utf8'));

initializeApp({
  credential: cert(serviceAccount)
});

const db = getFirestore();

async function seedSeason(season = '2026') {
  console.log(`\n🏎️  Descargando resultados oficiales de la temporada ${season} desde Jolpica F1 API...`);
  
  const url = `https://api.jolpi.ca/ergast/f1/${season}/results.json?limit=1000`;
  const response = await fetch(url);
  
  if (!response.ok) {
    throw new Error(`Error en la API de F1: ${response.status} ${response.statusText}`);
  }
  
  const data = await response.json();
  const races = data.MRData?.RaceTable?.Races || [];
  
  console.log(`✅ Se encontraron ${races.length} Grandes Premios concluidos.`);
  
  const collectionName = `races_${season}`;
  const collectionRef = db.collection(collectionName);
  
  for (const race of races) {
    const roundNum = parseInt(race.round, 10);
    const docId = `round_${String(roundNum).padStart(2, '0')}`;
    
    const formattedRace = {
      season: race.season,
      round: roundNum,
      raceName: race.raceName,
      circuitId: race.Circuit?.circuitId || '',
      circuitName: race.Circuit?.circuitName || '',
      country: race.Circuit?.Location?.country || '',
      locality: race.Circuit?.Location?.locality || '',
      date: race.date,
      time: race.time || null,
      resultsCount: race.Results?.length || 0,
      updatedAt: new Date().toISOString(),
      results: (race.Results || []).map((r) => ({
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
        fastestLapTime: r.FastestLap?.Time?.time || null
      }))
    };
    
    await collectionRef.doc(docId).set(formattedRace, { merge: true });
    
    const winner = formattedRace.results.find((r) => r.position === 1);
    console.log(`   🏁 [${docId}] ${formattedRace.raceName} -> Ganador: ${winner ? winner.fullName + ' (' + winner.constructorName + ')' : 'N/A'}`);
  }
  
  console.log(`\n🎉 ¡Carga completada exitosamente en la colección '${collectionName}' de Firestore!\n`);
}

seedSeason('2026').catch((err) => {
  console.error('\n❌ Ocurrió un error durante la carga:', err);
  process.exit(1);
});
