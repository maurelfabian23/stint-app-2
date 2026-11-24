<p align="center">
  <img src="art/icon.svg" width="128" height="128" alt="Stint App Icon" />
</p>

<h1 align="center">Stint — Formula 1® Hub & Live Tracker</h1>

<p align="center">
  <strong>Una aplicación moderna, reactiva y de alto rendimiento para seguir la temporada de Fórmula 1 en tiempo real con Jetpack Compose y las APIs oficiales del automovilismo.</strong>
</p>

<p align="center">
  <a href="#"><img src="https://img.shields.io/badge/F1%20Red-%23FF1E00?style=for-the-badge&logoColor=white" alt="F1 Racing Red" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Dark%20Asphalt-%2315151E?style=for-the-badge&logoColor=white" alt="F1 Dark Asphalt" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Kotlin-2.4.21-%237F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.4" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Compose-BOM%202026.09.00-%234285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Material%203-Expressive-34A853?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3" /></a>
  <a href="#"><img src="https://img.shields.io/badge/MinSdk-26-orange?style=for-the-badge" alt="MinSdk" /></a>
  <a href="#"><img src="https://img.shields.io/badge/TargetSdk-36-blue?style=for-the-badge" alt="TargetSdk" /></a>
</p>

---

## 🏎️ Descripción General

**Stint** ofrece una experiencia inmersiva y de alto rendimiento para seguir cada detalle de la temporada de Fórmula 1. Diseñada con los colores oficiales de la competición, elimina la coloración dinámica impredecible (Material You) para mantener una estética pura de paddock y telemetría.

### ✨ Características Principales

* **🏎️ Tablero de Inicio (Home Dashboard)**:
  * Próximo Gran Premio con cuenta regresiva dinámica en tiempo real (días, horas, minutos, segundos) hacia la siguiente sesión activa (FP1, FP2, FP3, Clasificación, Sprint o Carrera).
  * Estado de sesión en vivo (*Live Session Indicator*) con acento verde de alto contraste.
  * Líderes vigentes del Campeonato Mundial de Pilotos y Constructores.
  * Resumen y podio de la última carrera disputada.

* **🏆 Clasificaciones Completas del Campeonato (`feature:standings`)**:
  * Pestañas fluidas para **Pilotos** y **Equipos**.
  * **Fotografías oficiales de F1**: Integración directa con los retratos en alta resolución de Formula 1.
  * **Colores oficiales de escudería**: Paleta cromática por equipo incluyendo las nuevas incorporaciones del reglamento 2026 (**Audi** y **Cadillac**).
  * Estadísticas de temporada: Puntos acumulados, insignias de posición (P1 Oro, P2 Plata, P3 Bronce) y en la parte inferior **victorias** y **pole positions** calculadas a partir de las sesiones de clasificación oficiales.

* **⏱️ Live Timing & Telemetría (`feature:livetiming`)**:
  * Torre de tiempos, mapa del circuito, telemetría por piloto y radios de equipo (OpenF1 y relay propio).
  * Entre sesiones: resultados oficiales de cada sesión (FP, clasificación por Q1/Q2/Q3, sprint, carrera).
  * Datos honestos: si una API no responde o no tiene datos, la app lo dice; **nunca inventa** tiempos ni telemetría.

* **📅 Calendario de la Temporada (`feature:calendar`)**:
  * Cronograma íntegro de grandes premios con horarios convertidos a la zona horaria local del usuario.
  * Resultados de carreras pasadas.

* **🌍 Español e inglés**, accesible (TalkBack, áreas táctiles de 48 dp, texto escalable) y adaptado a horizontal y tablet.

---

## 🎨 Identidad Visual Oficial F1

La interfaz de Stint adopta una estética oscura inspirada en la noche de carrera y los sistemas de telemetría de los garajes de F1:

| Elemento | Token | Código Hexadecimal | Propósito |
| :--- | :--- | :--- | :--- |
| **Fondo Principal** | `F1DarkAsphalt` | `#15151E` | Superficie y fondo principal de la aplicación, barra de estado y navegación. |
| **Acento Primario** | `F1Red` | `#FF1E00` | Color oficial de competición, llamadas a la acción y elementos destacados. |
| **Superficie de Tarjetas** | `F1Carbon` | `#1E1F2B` | Elevación sutil para contenedores y tarjetas de contenido. |
| **Bordes y Delimitadores** | `F1CardBorderDark` | `#32364A` | Separación limpia de componentes de carrera. |

> **Nota sobre Material You**: Se ha eliminado la tematización dinámica del fondo de pantalla del sistema operativo para preservar la consistencia visual y la identidad de marca de la Fórmula 1 en cualquier dispositivo Android.

---

## 📐 Ícono de la Aplicación

El ícono oficial de Stint está desarrollado en formato vectorial SVG y adaptado para los estándares de **Android Adaptive Icons** (`mipmap-anydpi-v26`):

- **SVG Maestro**: [`art/icon.svg`](art/icon.svg) (utilizado en GitHub y material de difusión).
- **Foreground Vectorial**: [`app/src/main/res/drawable/ic_launcher_foreground.xml`](app/src/main/res/drawable/ic_launcher_foreground.xml), escalado dentro de la zona segura de 72dp del canvas de 108dp.
- **Background Vectorial**: [`app/src/main/res/drawable/ic_launcher_background.xml`](app/src/main/res/drawable/ic_launcher_background.xml) utilizando el fondo oficial `#15151E`.

---

## 🏗️ Arquitectura Modular

Arquitectura por capas (MVVM con `StateFlow`) separada en módulos Gradle. La configuración común (SDK, JVM 17, Compose, Hilt, Room) vive en plugins de convención en `build-logic/`.

```
stint-app/
├── app/                  # Ensambla la app: navegación (pager + NavigationSuiteScaffold), tema, Hilt
├── feature/              # Pantallas (cada una con su ViewModel @HiltViewModel)
│   ├── home/             # Próximo GP, cuenta atrás, líderes, última carrera
│   ├── standings/        # Clasificación de pilotos y constructores
│   ├── calendar/         # Calendario, detalle de GP y resultados pasados
│   └── livetiming/       # Live timing, mapa, telemetría, radios, resultados por sesión
├── core/
│   ├── common/           # Utilidades de tiempo y cuenta atrás
│   ├── model/            # Modelos de dominio (Kotlin puro, sin Android)
│   ├── network/          # Ktor: APIs de Jolpica, OpenF1 y relay, DTOs, Firestore
│   ├── database/         # Room: caché local
│   ├── data/             # Repositorios: red + caché -> modelos de dominio (único punto que ven las features)
│   ├── designsystem/     # Tema Material 3 Expressive, colores, tipografía, componentes compartidos
│   └── testing/          # Utilidades de test (MainDispatcherRule, Turbine, coroutines-test)
└── build-logic/          # Plugins de convención de Gradle
```

### Grafo de Dependencias

```mermaid
graph TD
    App[":app"] --> Features[":feature:home / standings / calendar / livetiming"]
    App --> CoreData
    Features --> CoreData[":core:data"]
    Features --> CoreDesignSystem[":core:designsystem"]
    Features --> CoreModel[":core:model"]
    Features --> CoreCommon[":core:common"]
    CoreData --> CoreNetwork[":core:network"]
    CoreData --> CoreDatabase[":core:database"]
    CoreData --> CoreModel
    CoreNetwork --> CoreModel
    CoreDatabase --> CoreModel
    CoreDesignSystem --> CoreModel
```

Las features **nunca** dependen de `:core:network` ni entre sí; `:core:model` no tiene dependencias de Android.

---

## 🛠️ Stack Tecnológico

| Capa | Tecnología |
| :--- | :--- |
| **Lenguaje** | Kotlin 2.4.21 (AGP 9.5, Gradle 9.6, JVM 17) |
| **UI** | Jetpack Compose (BOM 2026.09.00), Material 3 Expressive |
| **Tipografía** | Google Sans Flex variable, cifras tabulares (`tnum`) |
| **Inyección de dependencias** | Hilt 2.60 (KSP) |
| **Asincronía** | Coroutines + Flow / StateFlow |
| **Red** | Ktor 3.6 (OkHttp), reintentos con backoff y errores tipados |
| **Caché local** | Room 2.8 |
| **Serialización** | kotlinx.serialization |
| **Imágenes** | Coil 3.6 |
| **Datos remotos** | Jolpica F1, OpenF1, Firebase Firestore, relay de live timing |
| **Calidad** | Tests unitarios (JUnit, Turbine, MockEngine), Android Lint, R8, Dependabot |

---

## 🚀 Compilación y Pruebas

### Prerrequisitos
* **JDK 17** o superior.
* **Android SDK** con la plataforma **API 37** (compileSdk 37, targetSdk 36, minSdk 26).
* Android Studio reciente compatible con AGP 9.5.

### Comandos de Gradle (Linux/macOS: `./gradlew`; Windows: `gradlew.bat`)

```bash
./gradlew assembleDebug        # Compilar la variante debug
./gradlew testDebugUnitTest    # Tests unitarios
./gradlew lintDebug            # Android Lint
./gradlew installDebug         # Instalar en un dispositivo o emulador
```

> **Las builds de release no se generan en local.** El APK/AAB firmado lo produce GitHub Actions (`android-release.yml`) en cada merge a `main`, con la clave de los secretos del repositorio. Cada PR pasa `PR Checks` (tests, lint, build debug y comprobación de R8).

---

## 🌐 Fuentes de Datos

1. **Jolpica F1 API** (`api.jolpi.ca/ergast/f1/`): calendario, clasificaciones, resultados oficiales de carrera, sprint y clasificación (Q1/Q2/Q3). Límite: 4 peticiones/s y 500/hora.
2. **OpenF1 API** (`api.openf1.org/v1/`): pilotos y retratos, posiciones, vueltas, telemetría, radios y control de carrera. El histórico es gratuito; **los datos en tiempo real requieren suscripción**, así que sin ella el live muestra un aviso en lugar de datos.
3. **Firebase Firestore**: resultados de temporadas pasadas (colecciones `races_<año>`, solo lectura; reglas en `firestore.rules`). Se cargan con `scripts/seed_races.mjs`.
4. **Relay de live timing** (opcional): servidor WebSocket propio que retransmite la sesión en directo. Si no responde, la pantalla Live lo indica con su estado de conexión.

La app **no fabrica datos**: ante un error muestra la caché (si existe) o un mensaje explicando el problema (sin conexión, límite de peticiones, acceso denegado).

---

## 📄 Licencia

Este proyecto está bajo la Licencia MIT.
*Formula 1, F1, y marcas relacionadas son marcas registradas de Formula One Licensing B.V.*
