import { initializeApp, applicationDefault } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { existsSync } from 'fs';

// Credentials come ONLY from the standard GOOGLE_APPLICATION_CREDENTIALS variable. The script no
// longer scans the folder for "*adminsdk*.json" files, so a service-account key can never be
// picked up by accident (and none must ever be committed: they are git-ignored).
const credentialsPath = process.env.GOOGLE_APPLICATION_CREDENTIALS;

if (!credentialsPath || !existsSync(credentialsPath)) {
  console.error('\n❌ ERROR: GOOGLE_APPLICATION_CREDENTIALS no apunta a un archivo de credenciales válido.');
  console.error('\n📋 Pasos:');
  console.error('   1. Consola de Firebase -> Configuración del proyecto -> Cuentas de servicio.');
  console.error('   2. "Generar nueva clave privada" y guarda el JSON FUERA del repositorio.');
  console.error('   3. Ejecuta: GOOGLE_APPLICATION_CREDENTIALS=/ruta/a/clave.json node seed_races.mjs [temporada]\n');
  process.exit(1);
}

initializeApp({
  credential: applicationDefault()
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

seedSeason(process.argv[2] || String(new Date().getFullYear())).catch((err) => {
  console.error('\n❌ Ocurrió un error durante la carga:', err);
  process.exit(1);
});
