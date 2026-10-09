# AGENTS.md — Contexto y Manual Técnico del Proyecto Stint para Agentes de IA

Este documento proporciona contexto arquitectónico, directrices de diseño, contratos de datos y convenciones de código para que cualquier agente de inteligencia artificial (o desarrollador) mantenga la coherencia, calidad y rendimiento del proyecto **Stint**.

---

## 1. Visión General del Proyecto

* **Nombre de la App**: Stint — Formula 1® Hub & Live Tracker
* **Plataforma**: Android Nativo (minSdk 26, compileSdk/targetSdk 35)
* **Lenguaje**: Kotlin 2.0.20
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
:feature:livetiming      -> Live timing y telemetría en tiempo real.
:core:common             -> Utilidades de tiempo (TimeUtils), motor de cuenta regresiva (CountdownEngine), Result<T>.
:core:model              -> Modelos de dominio inmutables (DriverStanding, ConstructorStanding, GrandPrix, RaceResult).
:core:network            -> Cliente Ktor OkHttp, DTOs de Jolpica y OpenF1, F1Repository y F1RepositoryImpl.
:core:designsystem       -> Tema Material 3, tipografías variables (GoogleSansFlexFamily), colores (TeamColors, F1Red).
```

### Reglas de Dependencias
1. **Los módulos `:feature:*` nunca deben depender unos de otros**. La navegación entre módulos se coordina en `:app`.
2. **Los módulos `:core:*` no deben depender de módulos `:feature:*`**.
3. `:core:model` no tiene dependencias de Android ni de UI; solo Kotlin puro.
4. `:core:network` depende únicamente de `:core:common` y `:core:model`.
5. Si necesitas un nuevo recurso visual o color, añádelo en `:core:designsystem`.

---

## 3. Convenciones de UI y Jetpack Compose

### 3.1 Tipografías Variables (`GoogleSansFlexFamily`)
* El proyecto utiliza **fuentes variables** (*Variable Fonts*) ubicadas en `core/designsystem/src/main/res/font/google_sans_flex.ttf`.
* **Regla estricta**: Al definir estilos tipográficos personalizados o pesos, utiliza `GoogleSansFlexFamily` con `FontVariation.Settings(FontVariation.weight(...), FontVariation.width(...))` o copia los estilos base de `MaterialTheme.typography`.
* No instancies `FontFamily` estáticos tradicionales con nombres duplicados.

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
  * Fuentes vectoriales SVGs respaldadas en `core/designsystem/src/main/assets/teams/` y `art/teams/`.
* Mapeo unificado a través de `TeamLogos.forConstructor(constructorId: String): Int`, con soporte para alias y variantes (`mercedes`, `ferrari`, `red_bull`, `mclaren`, `aston_martin`, `alpine`, `williams`, `haas`, `rb`, `audi`, `cadillac`).
* En tarjetas como `ConstructorStandingCard`, los logos se renderizan con `ContentScale.Fit` dentro de un contenedor cuadrado (`46.dp`).

### 3.4 Estilo de Barra de Navegación Inferior (`StintApp`)
* En `app/src/main/java/com/stint/app/ui/StintApp.kt`, los ítems de navegación (`NavigationSuiteItemColors` y `Icon`) utilizan `F1Red` (`#FFFF1E00`) como color de acento activo (`selectedIconColor`, `selectedTextColor`).
* El indicador de fondo se configura transparente (`Color.Transparent`) para preservar la nitidez del isotipo en estado seleccionado con consistencia visual con el resto de la aplicación.

### 3.5 Iconos Adaptativos
* El logo oficial se encuentra en `app/src/main/res/drawable/stint_logo.jpg`.
* Para evitar que la máscara de recorte del lanzador (círculo/squircle con safe zone de 72dp) recorte el neumático o el texto superior "STINT", el foreground se define con un `<inset>` de `18dp`:
  ```xml
  <!-- app/src/main/res/drawable/ic_launcher_foreground.xml -->
  <inset xmlns:android="http://schemas.android.com/apk/res/android"
      android:drawable="@drawable/stint_logo"
      android:insetTop="18dp"
      android:insetBottom="18dp"
      android:insetLeft="18dp"
      android:insetRight="18dp" />
  ```
* En `mipmap-anydpi-v26/ic_launcher.xml` e `ic_launcher_round.xml`, siempre se vincula `@drawable/ic_launcher_foreground` con `@color/ic_launcher_background` (`#FFFFFF`).

### 3.6 Animaciones y Movimiento Material Design 3 Expressive (`MotionTokens` & `ExpressiveModifiers`)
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

---

## 4. Fuentes de Datos y APIs

### 4.1 Jolpica F1 API (Ergast V1 compatible)
* Base URL: `https://api.jolpi.ca/ergast/f1/`
* Endpoints clave:
  * `/current.json`: Calendario de grandes premios y sesiones del año en curso.
  * `/current/driverStandings.json?limit=100`: Tabla completa de posiciones de pilotos con puntos y victorias.
  * `/current/constructorStandings.json?limit=100`: Tabla de posiciones de constructores con puntos y victorias.
  * `/current/qualifying/1.json?limit=100`: Retorna los clasificados P1 de todas las rondas disputadas. Se utiliza para calcular dinámicamente las **pole positions** de cada piloto y constructor.
  * `/current/last/results.json`: Resultados de la última carrera disputada.

### 4.2 OpenF1 API
* Base URL: `https://api.openf1.org/v1/`
* Endpoints clave:
  * `/drivers?session_key=latest`: Retorna información actualizada de todos los pilotos de la temporada, incluyendo el campo `headshot_url` alojado en el CDN oficial de Formula 1 (`media.formula1.com`).
  * Mapeo de headshots: Se vincula por `driver_number`, `name_acronym` o `last_name`.
  * Se cachea en memoria en `F1RepositoryImpl` para optimizar tráfico de red.

### 4.3 Manejo de Errores y Carga
* Toda llamada de red debe estar encapsulada en `Result<T>` (`Result.Loading`, `Result.Success<T>`, `Result.Error`).
* Emplea `asResult()` sobre los flows para manejar de forma reactiva el estado en Compose.

### 4.4 Manejo de Calendario y Fechas Multimes (`:feature:calendar`)
* **Grandes Premios entre dos meses**: Ciertos fines de semana de Gran Premio se disputan a caballo entre el fin de un mes y el inicio del siguiente (por ejemplo, el Gran Premio de la Ciudad de México: 30-31 de octubre y 1 de noviembre).
* **Directrices para el cálculo de fechas (`CalendarDateUtils`)**:
  * `getGrandPrixDates(gp: GrandPrix): Set<LocalDate>`: Extrae todas las fechas locales individuales de las sesiones (`sessions`) y de la carrera (`raceDate`), aplicando un fallback a fin de semana estándar (Viernes, Sábado y Domingo) cuando no haya sesiones detalladas.
  * `getGrandPrixYearMonths(gp: GrandPrix): Set<YearMonth>`: Retorna todos los meses calendario (`YearMonth`) abarcados por el evento (e.g. `[2026-10, 2026-11]`).
  * `isGrandPrixInMonth(gp: GrandPrix, month: YearMonth): Boolean`: Determina si un GP tiene actividad en el mes consultado.
* **Consistencia en UI**:
  * En `MonthSelectorBar`, el conteo de GPs (`gpCount`) y los meses disponibles (`availableMonths`) se calculan con `isGrandPrixInMonth` y `getGrandPrixYearMonths` para que ambos meses reflejen el evento.
  * En `MonthCalendarGrid`, los días de F1 (`f1DaysMap`) se cotejan día por día contra el mes seleccionado (`selectedMonth`), garantizando que en el mes inicial se destaquen las prácticas/clasificación y en el mes siguiente la carrera (y permitiendo abrir el detalle del día correspondiente al hacer clic).
  * En `CalendarViewModel`, el filtrado de carreras (`racesForSelectedMonth`) usa `isGrandPrixInMonth` para que la tarjeta del GP aparezca en el listado de ambos meses.

---

## 5. Arquitectura de Estado en Pantallas (MVI / MVVM)

* Cada pantalla de funcionalidad (`:feature:*`) expone:
  1. `*UiState`: Una `sealed interface` inmutable con estados `Loading`, `Success` y `Error`.
  2. `*ViewModel`: Extiende de `androidx.lifecycle.ViewModel`, inyecta `F1Repository` (con valor por defecto `F1Repository.create()`) y expone un `StateFlow<*UiState>`.
  3. `*Screen`: Función composable que consume el ViewModel mediante `viewModel()` y delega el renderizado a un componente sin estado (*stateless content*).

Ejemplo de implementación en `feature:standings`:
```kotlin
@Composable
fun StandingsScreen(
    modifier: Modifier = Modifier,
    viewModel: StandingsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    StandingsContent(
        uiState = uiState,
        onTabSelected = viewModel::selectTab,
        onRefresh = viewModel::refresh,
        modifier = modifier
    )
}
```

---

## 6. Comandos Frecuentes de Gradle

| Comando | Propósito |
| :--- | :--- |
| `./gradlew assembleDebug` | Compilar APK de depuración |
| `./gradlew test` | Ejecutar suite de pruebas unitarias |
| `./gradlew :feature:calendar:test` | Ejecutar pruebas del módulo de calendario |
| `./gradlew :feature:standings:test` | Ejecutar pruebas del módulo de clasificaciones |
| `./gradlew :core:network:test` | Ejecutar pruebas del módulo de red |
| `./gradlew lint` | Análisis estático de código Android Lint |
| `./gradlew assembleRelease` | Compilar APK de producción |

---

## 7. Buenas Prácticas para Agentes de IA

1. **No inventes dependencias sin añadirlas al catálogo**:
   * Si necesitas una nueva biblioteca, declárala primero en `gradle/libs.versions.toml` y luego agrégala en el `build.gradle.kts` correspondiente.
2. **Consistencia de Version Catalogs**:
   * Utiliza la sintaxis de catálogo `libs.xxx` en todos los archivos `build.gradle.kts`.
3. **Manejo de Errores Defensivo**:
   * Proporciona placeholders y fallbacks visuales para imágenes de red (Coil `SubcomposeAsyncImage` con las iniciales o número del piloto).
   * Al manipular listas o índices en Compose (p. ej. `tabIndicatorOffset`), comprueba que el índice esté dentro del rango de `tabPositions`.
4. **Respeto a la identidad visual de la F1**:
   * Mantén los colores oscuros de asfalto (`F1DarkAsphalt`, `F1Carbon`), bordes sutiles y acentos cromáticos de cada escudería.
