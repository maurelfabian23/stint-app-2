# Stint — Formula 1® Hub & Live Tracker

<p align="center">
  <img src="app/src/main/res/drawable/stint_logo.jpg" alt="Stint Logo" width="160" style="border-radius: 24px; box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
</p>

<p align="center">
  <b>Una aplicación moderna, reactiva y de alto rendimiento para seguir la temporada 2026 de Fórmula 1 en tiempo real.</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
  <img src="https://img.shields.io/badge/Compose-BOM%202024.09.02-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Material%203-Expressive-34A853?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3" />
  <img src="https://img.shields.io/badge/Ktor-2.3.12-E10600?style=for-the-badge" alt="Ktor" />
  <img src="https://img.shields.io/badge/MinSdk-26-orange?style=for-the-badge" alt="MinSdk" />
  <img src="https://img.shields.io/badge/TargetSdk-35-blue?style=for-the-badge" alt="TargetSdk" />
</p>

---

## 🏁 Características Principales

* **🏎️ Tablero de Inicio (Home Dashboard)**:
  * Próximo Gran Premio con cuenta regresiva dinámica en tiempo real (días, horas, minutos, segundos) hacia la siguiente sesión activa (FP1, FP2, FP3, Clasificación, Sprint o Carrera).
  * Estado de sesión en vivo (*Live Session Indicator*) con acento verde de alto contraste.
  * Líderes vigentes del Campeonato Mundial de Pilotos y Constructores.
  * Resumen y podio de la última carrera disputada.

* **🏆 Clasificaciones Completas del Campeonato (`feature:standings`)**:
  * Pestañas fluidas para **Pilotos** y **Equipos**.
  * **Fotografías oficiales de F1**: Integración directa con los headshots en alta resolución de Formula 1 a través de OpenF1.
  * **Colores oficiales de escudería**: Paleta cromática por equipo incluyendo las nuevas incorporaciones del reglamento 2026 (**Audi** y **Cadillac**).
  * Estadísticas de temporada: Puntos acumulados, insignias de posición (P1 Oro, P2 Plata, P3 Bronce) y en la parte inferior **victorias** y **pole positions** calculadas a partir de las sesiones de clasificación oficiales.

* **⏱️ Live Timing & Telemetría (`feature:livetiming`)**:
  * Centro de telemetría y tiempos por sector sincronizado con las sesiones en curso.

* **📅 Calendario de la Temporada (`feature:calendar`)**:
  * Cronograma íntegro de grandes premios con horarios convertidos a la zona horaria local del usuario.

* **🎨 Icono Adaptativo Centrado y Optimizado**:
  * Icono de aplicación con margen seguro (*safe-zone inset* de 18dp) sobre fondo limpio `#FFFFFF`, garantizando visualización idéntica y sin recortes en lanzadores circulares, squircle o cuadrados.

---

## 🏗️ Arquitectura Modular

El proyecto implementa los principios de **Clean Architecture** y patrón **MVI / MVVM reactivo**, desacoplado en módulos Gradle con responsabilidades claramente delimitadas:

```
stint-app/
├── app/                  # Orquestador de la aplicación, navegación global y tema
│
├── feature/              # Módulos de interfaz de usuario por dominio
│   ├── home/             # Pantalla principal, countdown dinámico y tarjetas resumen
│   ├── standings/        # Pantalla de clasificaciones (Pilotos y Constructores con fotos y poles)
│   ├── calendar/         # Calendario oficial de carreras
│   └── livetiming/       # Telemetría y tiempos en vivo
│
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

## 🚀 Compilación y Ejecución

### Prerrequisitos
* **Java Development Kit (JDK)**: Versión 17 o superior.
* **Android SDK**: SDK 35 (Android 15) instalado.
* **Android Studio**: Koala Feature Drop (2024.1.2) o Ladybug (2024.2.1)+ recomendado.

### Comandos de Gradle

1. **Clonar el repositorio**:
   ```bash
   git clone https://github.com/maurelfabian23/stint-app-2.git
   cd stint-app-2
   ```

2. **Compilar variante Debug**:
   ```bash
   ./gradlew assembleDebug
   ```

3. **Ejecutar pruebas unitarias**:
   ```bash
   ./gradlew test
   ```

4. **Instalar en dispositivo o emulador conectado**:
   ```bash
   ./gradlew installDebug
   ```

5. **Generar APK de producción**:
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
