# AGENTS.md — Contexto y Manual Técnico del Proyecto Stint para Agentes de IA

Este documento proporciona contexto arquitectónico, directrices de diseño, contratos de datos, directrices de seguridad y convenciones de compilación y CI/CD para que cualquier agente de inteligencia artificial (o desarrollador) mantenga la coherencia, calidad, seguridad y rendimiento del proyecto **Stint**.

---

## 1. Visión General del Proyecto

* **Nombre de la App**: Stint — Formula 1® Hub & Live Tracker
* **Plataforma**: Android Nativo (minSdk 26, compileSdk 37, targetSdk 36; AGP 9.5, Gradle 9.6)
* **Lenguaje**: Kotlin 2.4.21
* **Inyección de dependencias**: Hilt (KSP). Un único `F1Repository` y `LiveTimingRepository` singleton (`core/data/.../di/DataModule.kt`); los ViewModels son `@HiltViewModel` y las pantallas usan `hiltViewModel()`. No se crean repositorios a mano.
* **UI**: 100% Jetpack Compose declarativo con Material 3 Expressive
* **Propósito**: Proporcionar información en tiempo real, cronogramas con cuenta regresiva precisa, clasificaciones completas con estadísticas y telemetría de la Fórmula 1 (temporada 2026).

---

## 2. Mapa y Convenciones de Módulos Gradle

El proyecto sigue una estructura multi-módulo modularizada por funcionalidad (*Feature-first*) y capas base (*Core*):

```
:app                     -> Ensambla la aplicación, navegación global (StintApp) y Scaffold adaptativo.
:feature:home            -> Pantalla de inicio (Next GP hero, cuenta regresiva, líderes, podio).
:feature:standings       -> Pantalla de clasificaciones (Pestañas Pilotos y Equipos, Coil headshots, poles, victorias).
:feature:calendar        -> Calendario de la temporada y sesiones por GP.
:feature:livetiming      -> Live timing, sesiones inter-sesión y telemetría en tiempo real.
:feature:results         -> GPs ya disputados (lista y resultados de todas las sesiones; las que no son la carrera se cargan al abrirlas) y flujo de carrera (`RaceFlowChart`, en `:core:designsystem`). Otras pantallas piden abrir una ronda a través de `:app` (`requestedRound`).
:core:common             -> Utilidades de tiempo (TimeUtils), motor de cuenta regresiva (CountdownEngine), Result<T>.
:core:model              -> Modelos de dominio inmutables (DriverStanding, ConstructorStanding, GrandPrix, SessionResultRow).
:core:database          -> Room (`stint_room.db`): entidades internas y DAOs fachada que exponen modelos de dominio. Solo lo usa :core:data.
:core:data              -> Repositorios (F1Repository, LiveTimingRepository): combinan las APIs de :core:network con la caché de :core:database, mapean DTO -> dominio y deciden fallbacks. **No usa Ktor.** Inyección en DataModule.
:core:network           -> Solo acceso remoto: cliente Ktor, APIs de transporte (JolpicaApi, OpenF1Api, RelayApi), DTOs y la fuente de Firestore. Devuelven DTOs crudos y lanzan en error; sin caché, sin base de datos ni UI. Inyección en NetworkModule.
:core:designsystem       -> Tema Material 3 Expressive, fuentes variables (GoogleSansFlexFamily), colores (TeamColors, F1Red).
:core:testing            -> Utilidades de test compartidas (MainDispatcherRule, coroutines-test, turbine). Solo `testImplementation`.
build-logic/convention  -> Plugins de convención de Gradle (stint.android.application/library/library.compose/feature, stint.kotlin.serialization, stint.jvm.library). Ahí viven compileSdk/minSdk/JVM 17.
```

> Los módulos **no** declaran `compileSdk`, `minSdk`, `compileOptions` ni `jvmTarget`: los aplica el plugin de convención (`id("stint.android.library")`, `id("stint.android.feature")`, ...). Para cambiar un nivel de SDK, edita `build-logic/convention/src/main/kotlin/StintBuild.kt`.

### Reglas de Dependencias
1. **Los módulos `:feature:*` nunca deben depender unos de otros**. La navegación entre módulos se coordina en `:app`.
2. **Los módulos `:core:*` no deben depender de módulos `:feature:*`**.
3. `:core:model` no tiene dependencias de Android ni de UI; solo Kotlin puro.
4. `:core:network` depende únicamente de `:core:model`. Los `:feature:*` dependen de `:core:data` y **nunca** de `:core:network` (los DTOs no cruzan esa frontera: las interfaces usan modelos de dominio como `LiveSessionInfo`).
5. Si necesitas un nuevo recurso visual o color, añádelo en `:core:designsystem`.

---

## 3. Convenciones de UI y Jetpack Compose Material 3 Expressive

### 3.1 Tipografías Variables (`GoogleSansFlexFamily`)
* El proyecto utiliza **fuentes variables** (*Variable Fonts*) ubicadas en `core/designsystem/src/main/res/font/google_sans_flex.ttf`.
* **Regla estricta**: Al definir estilos tipográficos personalizados o pesos, utiliza `GoogleSansFlexFamily` con `FontVariation.Settings(FontVariation.weight(...), FontVariation.width(...))` o copia los estilos base de `MaterialTheme.typography`.
* No instancies `FontFamily` estáticos tradicionales con nombres duplicados.
* Cifras que cambian en su sitio (tiempos, gaps, cuentas atrás): `GoogleSansFlexFamily` con `fontFeatureSettings = TABULAR_NUMBERS` (`"tnum"`), nunca `FontFamily.Monospace`.
* Colores semánticos compartidos (oro/plata/bronce, positivo/negativo/aviso): `StatusColors`, no literales hex.

### 3.2 Paleta de Colores de Escuderías (`TeamColors`)
Ubicado en `com.stint.core.designsystem.theme.TeamColors`:
* Contiene constantes de color oficiales para cada equipo de la parrilla (incluyendo la temporada 2026):
  * `Ferrari`, `Mercedes`, `RedBull`, `McLaren`, `AstonMartin`, `Alpine`, `Williams`, `KickSauber`, `Haas`, `RB`, `Audi` (`0xFFF50537`), `Cadillac` (`0xFF909090`).
* Para obtener el color de cualquier constructor a partir de su ID o nombre:
  ```kotlin
  val teamColor = TeamColors.forConstructor(driver.constructorId)
  ```

### 3.3 Logos Oficiales de Escuderías (`TeamLogos`)
Ubicado en `com.stint.core.designsystem.theme.TeamLogos`:
* Activos de imagen oficiales para las 11 escuderías ubicados en:
  * Drawables optimizados en `core/designsystem/src/main/res/drawable-nodpi/ic_team_<equipo>.png` (formato ARGB 32-bit con fondo transparente anti-aliased).
  * Fuentes vectoriales SVG en `art/teams/`.
* Colores y logos se resuelven con **una sola normalización**, `TeamId.from(raw)`; `TeamColors.forConstructor` y `TeamLogos.forConstructor` delegan en ella (no dupliques tablas de alias).
* Mapeo unificado a través de `TeamLogos.forConstructor(constructorId: String): Int`, con soporte para alias y variantes (`mercedes`, `ferrari`, `red_bull`, `mclaren`, `aston_martin`, `alpine`, `williams`, `haas`, `rb`, `audi`, `cadillac`).
* En tarjetas como `ConstructorStandingCard`, los logos se renderizan con `ContentScale.Fit` dentro de un contenedor cuadrado (`46.dp`).

### 3.4 Estilo de Barra de Navegación Inferior (`StintApp`)
* En `app/src/main/java/com/stint/app/ui/StintApp.kt`, los ítems de navegación (`NavigationSuiteItemColors` y `Icon`) utilizan `F1Red` (`#FFFF1E00`) como color de acento activo (`selectedIconColor`, `selectedTextColor`).
* El indicador de fondo se configura transparente (`Color.Transparent`) para preservar la nitidez del isotipo en estado seleccionado con consistencia visual con el resto de la aplicación.

### 3.5 Animaciones y Movimiento Material Design 3 Expressive (`MotionTokens` & `ExpressiveModifiers`)
Ubicado en `com.stint.core.designsystem.motion`:
* **Física de Resortes (`MotionTokens`)**:
  * `ExpressiveBouncyFloat` / `bouncySpring()`: `dampingRatio = 0.7f`, `stiffness = 400f`. Utilizado para respuestas táctiles vivas de presión y soltado.
  * `ExpressiveSnappyFloat` / `snappySpring()`: `dampingRatio = 0.65f`, `stiffness = 1500f`. Para cambios de chips, selección de meses y tabs.
  * `ExpressiveSpatialFloat` / `spatialSpring()`: Para transiciones de pantalla con escala elástica, cambios de tamaño de contenedores y modales.
  * `ExpressiveGentleFloat` / `gentleSpring()`: Para fundidos y desvanecimientos armónicos.
* **Efecto Rebote / Táctil "Pegajoso" (`Modifier.expressiveBounceClickable`)**:
  * Todo componente o tarjeta interactiva (como `NextGpHeroCard`, `DriverLeaderCard`, `DriverStandingCard`, chips de meses, filas del `TimingTower`, etc.) debe utilizar `expressiveBounceClickable` (o `StintCard(onClick = ...)`). Esto comprime el elemento a escala `0.955f` al presionar y rebota con inercia elástica al soltar.
* **Odómetro Rodante (`RollingDigitsText`)**:
  * Utilizado para cuentas regresivas de sesiones y cronómetros de GP en tiempo real (`CountdownDisplay`, `PreWeekendView`, `InterSessionView`). Anima cada dígito de forma independiente con deslizamiento vertical y resorte con rebote.
* **Reordenamiento Dinámico de Listas**:
  * Emplea `Modifier.animateItem()` en los elementos de `LazyColumn` (por ejemplo, filas del `TimingTower`, tarjetas de `Standings` y tarjetas del `Calendar`) para que las posiciones y filtros se reorganicen fluidamente.

### 3.6 Rendimiento en Compose (reglas)
* **Recolección con ciclo de vida**: usa `collectAsStateWithLifecycle()` (nunca `collectAsState()`) para los `StateFlow` de los ViewModels: dejan de recolectar con la app en segundo plano.
* **Cuentas atrás**: usa `rememberCountdown(target)` (`core:designsystem`) y **lee el `State` en el composable más pequeño que lo muestra** (`LiveCountdownDisplay`, `OpeningSessionCountdownCard`…). Leerlo arriba recompone toda la lista cada segundo. Los ViewModels no mantienen cuentas atrás para la UI (seguían contando en segundo plano).
* **Claves de `LazyColumn`/`LazyRow`**: identidad del dato (`driverId`, `constructorId`, `driverNumber`), **nunca la posición**: si la clave incluye la posición, un reordenamiento es "borrar + insertar" y `animateItem()` no anima.
* **Trabajo en composición**: lo que se calcula a partir de listas (agrupar, contar, mapear) va dentro de `remember(clave) { … }`. Las animaciones infinitas solo existen mientras hay algo que animar.
* **Errores y refresco (UX)**: los errores llegan a la UI como `DataError` (`:core:model`, mapeado en `:core:data` con `Throwable.toDataError()`); la UI los explica con `DataError.userMessage()` (límite de peticiones, acceso denegado, sin conexión…), nunca con el texto técnico de la excepción. Un refresco fallido **conserva los datos en pantalla** y muestra un snackbar (`RefreshErrorSnackbar` + `onRefreshErrorShown()` en el ViewModel); el pull-to-refresh usa el `isRefreshing` real del estado.
* **Corrutinas en ViewModels**: nunca un `async` suelto dentro de `launch` con `try/catch` en `await()` — un `async` que falla cancela a su padre y el error llega al manejador de excepciones no capturadas (cierre de la app). Usa `coroutineScope { … }` (propaga al `catch`) o `supervisorScope`.
* **Estabilidad**: los modelos de `:core:model` se declaran estables en `compose_stability.conf` (módulo JVM sin runtime de Compose); añade ahí cualquier modelo nuevo inmutable.

---

## 4. Fuentes de Datos y Arquitectura de Extracción

### 4.1 Jolpica F1 API (Ergast V1 compatible)
* Base URL: `https://api.jolpi.ca/ergast/f1/`
* Endpoints clave:
  * `/{season}/{round}/qualifying.json`: Resultados oficiales reales de clasificación con tandas completas **Q1, Q2 y Q3**.
  * `/{season}/{round}/results.json`: Resultados oficiales reales de Gran Premio (carrera) con tiempos totales, gaps, abandonos y vueltas.
  * `/{season}/{round}/sprint.json`: Resultados oficiales de Carreras Sprint.
  * `/current/driverStandings.json?limit=100`: Tabla completa de posiciones de pilotos con puntos y victorias.
  * `/current/constructorStandings.json?limit=100`: Tabla de posiciones de constructores con puntos y victorias.
  * `/current/qualifying/1.json?limit=100`: P1 de todas las rondas para poles.
  * `/{season}/{round}/laps.json` y `/pitstops.json` (paginados, máx. 100 por página: ~12 peticiones por carrera): flujo de carrera. Solo se guardan en Room (`race_documents`) si las vueltas del ganador están completas.
  * `/{season}.json`: calendario de temporadas pasadas (pestaña Resultados, desde 2023). La lista de una temporada terminada se guarda en Room y se sirve de ahí; la de la temporada en curso se pide a la red y Room es el respaldo sin conexión.
  * `/{season}/results/1.json?limit=100`: ganador de cada ronda disputada en una sola petición (pestaña Resultados; Firestore queda como respaldo).

### 4.1.1 Límites, reintentos y errores tipados (regla)
* **Límites reales**: Jolpica permite **4 peticiones/s (ráfaga) y 500/hora** y responde `429`; OpenF1 no documenta límites, pero el histórico (desde 2023) es gratuito y los **datos en tiempo real requieren suscripción de pago**, así que durante una sesión en directo puede responder `401/403`.
* Toda llamada pasa por `RateLimiter` (Jolpica 300 ms, OpenF1 350 ms entre peticiones): las ráfagas se encolan, no se pierden. No lances peticiones en paralelo "a pelo" desde un repositorio.
* El cliente (`StintHttpClient.configure`) usa `expectSuccess`: un estado no-2xx lanza `ApiException` (`RateLimited(retryAfterSeconds)`, `AccessDenied`, `NotFound`, `ServerError`, `Unexpected`), que es una `IOException`. Reintenta 429/5xx/errores de E/S con backoff exponencial (2 reintentos) y respeta `Retry-After` **solo si es ≤ 10 s**; uno mayor se muestra como `RateLimited`, no se espera dentro de la petición.
* Las consultas se construyen con `parameter()` de Ktor, nunca concatenando cadenas. Los filtros de OpenF1 `date>`/`date<` están soportados (probado) y evitan descargar sesiones enteras (p. ej. telemetría: ventana de 10 s ≈ 35 filas frente a ~19.000).
* Una petición que dos pantallas piden a la vez (poles, headshots) se hace **una sola vez** (`Mutex` + caché).
* Las fechas de OpenF1 llegan como `+00:00`: usa siempre `TimeUtils.parseIsoInstant` (tolera desfases), nunca `Instant.parse` directo.

### 4.2 OpenF1 API (sin datos sintéticos)
* Base URL: `https://api.openf1.org/v1/`
* Endpoints clave:
  * `/drivers?session_key=...`, `/position?session_key=...` y `/laps?session_key=...`: Datos de pilotos, posiciones oficiales y tiempos de vueltas.
  * **Clasificación vía OpenF1 (Sprint Shootout o sin datos de Jolpica)**: las ventanas de Q1/Q2/Q3 salen de `race_control` (`qualifying_phase` 1/2/3 con "SESSION STARTED" → "SESSION FINISHED"; una fase con bandera roja abarca varios inicios). Una vuelta pertenece a la parte en la que **empezó**; se descartan vueltas de salida de boxes y las **anuladas** por los comisarios (mensajes `CAR n (XXX) TIME m:ss.mmm DELETED` / `LAP DELETED … LAP k`). El gap se mide contra el mejor tiempo **de la misma parte**.
  * **Reglas de ordenamiento**:
    * En **Prácticas Libres** (FP1, FP2, FP3) se usa la clasificación oficial de `/session_result`; si OpenF1 no la tiene (responde `404`), las posiciones se calculan por **`best_lap_duration ASC`** (descartando vueltas de salida de pits).
    * Las `session_key` de un fin de semana se casan con el calendario por **tipo de sesión y fecha cercana** (±2 días), no solo por hora: una carrera puede adelantarse (Miami 2026, 3 h).
    * En **Clasificación y Sprint Shootout**, las posiciones se determinan por el **ordenamiento oficial FIA** obtenido de `/position` (o `QualifyingResults` en Jolpica). Esto asegura que los tiempos de Q3 determinen el Top 10, los de Q2 el P11–P16 y los de Q1 el P17–P22 (evitando que una vuelta más rápida en Q2 coloque erróneamente a un piloto por delante de los tiempos de Q3).
  * **Política de datos honestos (regla estricta)**: la app **nunca fabrica** resultados, tiempos, telemetría, radios, clima ni horarios. Si OpenF1 o Jolpica devuelven `403`/`429`, fallan o no tienen datos:
    * los resultados de sesión se sirven desde la caché local si existe; si no, se devuelve una lista vacía ("aún no hay tiempos oficiales") o se propaga el error (`InterSession.resultsError`, "no se pudieron cargar");
    * la telemetría sin muestra es `null` y la UI muestra "sin telemetría disponible"; las radios sin grabación se omiten;
    * los campos que la API no aporta (neumático, vueltas, total de vueltas) son `null`/`0` y la UI los oculta o muestra "—".
    * Solo se persiste en SQLite lo que viene de una respuesta real y no vacía. Los tests (`F1RepositoryHonestDataTest`) fijan este contrato con `MockEngine`.

### 4.2.1 Trazados de circuitos (incluidos en la app)
* `core/data/src/main/assets/circuits/<circuitId de Jolpica>.json`, generados con `node scripts/generate_circuits.mjs [--year N]` a partir del GPS de OpenF1 (`/location` de las vueltas rápidas de clasificación). Datos **CC BY-NC-SA 4.0**: mantener la atribución en pantalla y el uso no comercial.
* Sin archivo para un circuito → no se dibuja nada (`getCircuitOutline` devuelve `null`). **Nunca** un trazado genérico ni dibujado a mano.
* Cada archivo guarda la transformación (`transform`) que sitúa las coordenadas del feed en vivo sobre el contorno.
* Al añadir una temporada o un circuito nuevo, vuelve a ejecutar el script y sube los JSON (`--year 2025 --missing-only` añade solo los que faltan de una temporada anterior).

### 4.3 Preservación de Estado y Caché en Live Timing
* **Preservación de Pestaña**: En `LiveTimingViewModel`, `refresh()` **nunca** debe sobreescribir `selectedSessionId` con `completed.lastOrNull()`. Si el usuario estaba visualizando FP1, debe permanecer en FP1 tras el refresco.
* **Caché en Memoria y SQLite (`session_results`)**: Las sesiones concluidas se consultan primero en la caché local (`sessionResultsCache` y `SessionResultsDao`), evitando parpadeos de red y garantizando funcionamiento offline.

---

## 5. Directrices de Seguridad para Android

1. **Tráfico HTTPS Estricto**: Todo consumo de red debe utilizar HTTPS cifrado; el tráfico en texto claro está bloqueado (`android:usesCleartextTraffic="false"`).
2. **Defensa contra Inyecciones SQL**: Prohibida toda concatenación directa de cadenas en SQLite. Toda consulta debe usar sentencias parametrizadas (`selectionArgs = arrayOf(...)` o `ContentValues`).
3. **Aislamiento de Secretos y Keystores**: Ninguna clave de firma (`.keystore`, `.jks`), contraseña o secreto de API debe ser versionada en Git. El firmado de producción se gestiona exclusivamente mediante variables de entorno en GitHub Actions.
4. **Hardening de Componentes**: Todas las actividades, servicios y receptores que no sean puntos de entrada externos deben tener `android:exported="false"`.
5. **Copias de seguridad**: `android:allowBackup="false"`; la app solo guarda caché reconstruible y no debe salir del dispositivo.
6. **Reglas de Firestore**: `firestore.rules` (versionado, con `firebase.json`) permite solo lectura pública de `races_<año>` y deniega toda escritura de clientes. El script `scripts/seed_races.mjs` escribe con el Admin SDK y toma las credenciales únicamente de `GOOGLE_APPLICATION_CREDENTIALS` (el JSON vive fuera del repositorio). **La app nunca escribe en Firestore**: los resultados los sube el workflow `sync-results.yml` (domingo y lunes cada 6 h, y los miércoles por las sanciones; también a mano con temporadas concretas o `all`), con la clave en el secreto `FIREBASE_SERVICE_ACCOUNT`. Solo escribe carreras nuevas o cambiadas y nunca sustituye una clasificación por otra más corta. Jolpica entrega como máximo 100 filas por petición: hay que paginar (`scripts/lib/races.mjs`, tests con `npm test` en `scripts/`). Restringe además la API key en GCP (paquete + SHA-1) y valora App Check.
7. **R8**: las builds de release usan `isMinifyEnabled` + `isShrinkResources`. Las reglas están en `app/proguard-rules.pro` y se añaden solo ante un fallo real de R8 o un crash. `PR Checks` ejecuta `:app:minifyReleaseWithR8` (en AGP 9 R8 también reduce recursos; no necesita clave de firma) para detectar errores antes del merge.
8. **Versionado**: `versionCode` = `GITHUB_RUN_NUMBER` y `versionName` = `1.0.<run>` en CI; en local `1` y `1.0.0`.

---

## 6. Gobernanza de Compilación y CI/CD (GitHub Actions vs. Local)

> [!IMPORTANT]
> **REGLA DE COMPILACIÓN ESTRICTA**:
> La compilación y empaquetado de artefactos de producción (`assembleRelease`, firmado de APK, optimización ProGuard/R8) **NUNCA DEBE EJECUTARSE EN EL ENTORNO LOCAL**.
>
> Toda compilación pesada y generación de binarios de lanzamiento debe ser realizada y monitorizada automáticamente en **GitHub Actions** al hacer merge a la rama `main`.

### Matriz de Responsabilidades
* **Localmente (Desarrollador / Agente)**:
  * Ejecutar pruebas unitarias específicas y rápidas:
    ```bash
    # Linux/macOS (en Windows: gradlew.bat). Requiere JDK 17+ y el Android SDK.
    ./gradlew :core:network:testDebugUnitTest :feature:livetiming:testDebugUnitTest
    ```
  * Verificaciones de sintaxis y linting ligero.
* **En GitHub Actions (Al hacer merge a `main`)**:
  * Ejecución del flujo [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml).
  * Inyección del keystore de producción seguro desde GitHub Secrets (`SIGNING_KEY`).
  * Verificación de los cuatro secretos de firma (`SIGNING_KEY`, `KEY_STORE_PASSWORD`, `ALIAS`, `KEY_PASSWORD`): si falta alguno, el job falla (no hay clave de respaldo).
  * Tests y `./gradlew assembleRelease bundleRelease --stacktrace` (con R8).
  * Artefactos `stint-app-release-apk`, `stint-app-release-aab` y `stint-app-release-mapping`, retención de 14 días.
* **En cada PR** (`pr-checks.yml`): `testDebugUnitTest lintDebug assembleDebug`, cobertura con Kover (`koverXmlReportCoverage`/`koverHtmlReportCoverage`, porcentaje en el resumen del job e informe HTML en los artefactos) y `:app:minifyReleaseWithR8`.
* **Cobertura**: el plugin `stint.kover` (aplicado por los plugins de convención) define en cada módulo la variante `coverage` (tests unitarios debug o JVM); la raíz (`stint.kover.aggregate`) las une. Local: `./gradlew koverHtmlReportCoverage` → `build/reports/kover/htmlCoverage/`.

### Monitorización de CI con GitHub CLI (`gh`)
Para verificar y monitorear la compilación remota tras hacer merge:
```bash
# Listar las últimas ejecuciones del workflow
gh run list --workflow=android-release.yml --limit 5

# Ver el progreso en tiempo real de una ejecución
gh run watch <run-id>

# Inspeccionar logs en caso de fallo
gh run view <run-id> --log-failed

# Descargar el APK compilado en GitHub Actions
gh run download <run-id> --name stint-app-release-apk --dir ./build-artifacts
```

---

## 7. Skills del Proyecto (`.agents/skills/`)

El repositorio incluye skills modulares para que los agentes asuman de inmediato los estándares de Stint:

1. **[`kotlin-material-design`](.agents/skills/kotlin-material-design/SKILL.md)**: Directrices de Jetpack Compose Material 3 Expressive, `GoogleSansFlexFamily`, paleta `TeamColors`, físicas de resortes `MotionTokens` y `RollingDigitsText`.
2. **[`android-security`](.agents/skills/android-security/SKILL.md)**: Reglas de seguridad en Android, consultas parametrizadas en SQLite, aislamiento de credenciales y hardening de componentes.
3. **[`ci-compilation-governance`](.agents/skills/ci-compilation-governance/SKILL.md)**: Políticas de delegación de compilación hacia GitHub Actions, comandos de monitorización con `gh` y checklist para Pull Requests.

---

## 8. Buenas Prácticas para Agentes de IA

1. **No inventes dependencias sin añadirlas al catálogo**:
   * Si necesitas una nueva biblioteca, declárala primero en `gradle/libs.versions.toml` y luego agrégala en el `build.gradle.kts` correspondiente.
2. **Consistencia de Version Catalogs**:
   * Utiliza la sintaxis de catálogo `libs.xxx` en todos los archivos `build.gradle.kts`.
3. **Manejo de Errores Defensivo**:
   * Proporciona placeholders y fallbacks visuales para imágenes de red (Coil `SubcomposeAsyncImage` con las iniciales o número del piloto).
   * Al manipular listas o índices en Compose (p. ej. `tabIndicatorOffset`), comprueba que el índice esté dentro del rango de `tabPositions`.
4. **Respeto a la identidad visual de la F1**:
   * Mantén los colores oscuros de asfalto (`F1DarkAsphalt`, `F1Carbon`), bordes sutiles y acentos cromáticos de cada escudería.
