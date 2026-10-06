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
  <a href="#"><img src="https://img.shields.io/badge/Kotlin-2.0.20-%237F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Compose-BOM%202024.09.02-%234285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Material%203-Expressive-34A853?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3" /></a>
  <a href="#"><img src="https://img.shields.io/badge/MinSdk-26-orange?style=for-the-badge" alt="MinSdk" /></a>
  <a href="#"><img src="https://img.shields.io/badge/TargetSdk-35-blue?style=for-the-badge" alt="TargetSdk" /></a>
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
  * Centro de telemetría y tiempos por sector sincronizado con las sesiones en curso a través de OpenF1.

* **📅 Calendario de la Temporada (`feature:calendar`)**:
  * Cronograma íntegro de grandes premios con horarios convertidos a la zona horaria local del usuario.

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

El proyecto implementa los principios de **Clean Architecture** y patrón **MVI / MVVM reactivo**, desacoplado en módulos Gradle con responsabilidades claramente delimitadas:

```
stint-app/
├── app/                  # Orquestador de la aplicación, navegación global y tema
├── feature/              # Módulos de interfaz de usuario por dominio
│   ├── home/             # Pantalla principal, countdown dinámico y tarjetas resumen
│   ├── standings/        # Pantalla de clasificaciones (Pilotos y Constructores con fotos y poles)
│   ├── calendar/         # Calendario oficial de carreras
│   └── livetiming/       # Telemetría y tiempos en vivo
└── core/                 # Módulos base transversales
    ├── common/           # Modelos de resultado (Result.Loading/Success/Error), utilidades de tiempo y countdown
    ├── designsystem/     # Tema Material 3 Expressive, paleta TeamColors, fuentes variables GoogleSansFlexFamily
    ├── model/            # Modelos de dominio inmutables (DriverStanding, GrandPrix, RaceResult, etc.)
    └── network/          # Cliente HTTP Ktor OkHttp, deserializadores JSON y F1Repository
```

### Grafo de Dependencias

```mermaid
graph TD
    App[":app"] --> FeatureHome[":feature:home"]
    App --> FeatureStandings[":feature:standings"]
    App --> FeatureCalendar[":feature:calendar"]
    App --> FeatureLiveTiming[":feature:livetiming"]
    App --> CoreDesignSystem[":core:designsystem"]

    FeatureHome --> CoreNetwork[":core:network"]
    FeatureHome --> CoreModel[":core:model"]
    FeatureHome --> CoreDesignSystem
    FeatureHome --> CoreCommon[":core:common"]

    FeatureStandings --> CoreNetwork
    FeatureStandings --> CoreModel
    FeatureStandings --> CoreDesignSystem
    FeatureStandings --> CoreCommon

    CoreNetwork --> CoreModel
    CoreNetwork --> CoreCommon
    CoreDesignSystem --> CoreCommon
```

---

## 🛠️ Stack Tecnológico

| Capa | Tecnología |
| :--- | :--- |
| **Lenguaje** | [Kotlin 2.0.20](https://kotlinlang.org/) |
| **UI Framework** | [Jetpack Compose BOM 2024.09.02](https://developer.android.com/jetpack/compose) |
| **Design System** | Material Design 3 Expressive (v1.4.0-alpha14) |
| **Tipografía** | `GoogleSansFlexFamily` con `FontVariation.Settings` (pesos y anchos variables fluidos) |
| **Arquitectura** | Jetpack ViewModel, Flow, StateFlow, Coroutines 1.8.1 |
| **Networking** | [Ktor 2.3.12](https://ktor.io/) con OkHttp engine |
| **Serialización** | Kotlinx Serialization JSON 1.7.2 |
| **Carga de Imágenes** | [Coil Compose 2.7.0](https://coil-kt.github.io/coil/) |
| **Navegación Adaptativa** | `androidx.compose.material3.adaptive.navigationsuite` |
| **APIs de Datos** | [Jolpica F1](https://api.jolpi.ca/ergast/f1/) (Ergast standard) & [OpenF1 API](https://api.openf1.org/) |

---

## 🚀 Compilación y Pruebas

### Prerrequisitos
* **Java Development Kit (JDK)**: Versión 17 o superior.
* **Android SDK**: SDK 35 (Android 15) instalado.
* **Android Studio**: Koala Feature Drop (2024.1.2) o Ladybug (2024.2.1)+ recomendado.

### Comandos de Gradle

1. **Compilar variante Debug**:
   ```bash
   ./gradlew assembleDebug
   ```

2. **Ejecutar pruebas unitarias**:
   ```bash
   ./gradlew test
   ```

3. **Instalar en dispositivo o emulador conectado**:
   ```bash
   ./gradlew installDebug
   ```

4. **Generar APK de producción**:
   ```bash
   ./gradlew assembleRelease
   ```

---

## 🌐 Fuentes de Datos

Stint opera conectándose a dos fuentes de datos públicas y de alta disponibilidad:
1. **Jolpica F1 API** (`api.jolpi.ca/ergast/f1/`):
   * Calendario de carreras y sesiones de prácticas/qualy/sprint.
   * Clasificación de pilotos (`/current/driverStandings.json`) y constructores (`/current/constructorStandings.json`).
   * Resultados de carreras y cómputo de pole positions (`/current/qualifying/1.json`).
2. **OpenF1 API** (`api.openf1.org/v1/`):
   * Retratos y fotografías oficiales de los pilotos de la temporada actual sincronizados desde el CDN de `media.formula1.com`.
   * Datos de telemetría y live timing en tiempo real.

---

## 📄 Licencia

Este proyecto está bajo la Licencia MIT. Consulta el archivo `LICENSE` para más detalles.
*Formula 1, F1, y marcas relacionadas son marcas registradas de Formula One Licensing B.V.*
