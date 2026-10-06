<p align="center">
  <img src="art/icon.svg" width="128" height="128" alt="Stint App Icon" />
</p>

<h1 align="center">Stint - Formula 1 Experience Hub</h1>

<p align="center">
  <strong>Aplicación moderna para Android diseñada para entusiastas de la Fórmula 1, impulsada por Jetpack Compose y las APIs oficiales de la comunidad de motorsport.</strong>
</p>

<p align="center">
  <a href="#"><img src="https://img.shields.io/badge/F1%20Red-%23FF1E00?style=for-the-badge&logoColor=white" alt="F1 Racing Red" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Dark%20Asphalt-%2315151E?style=for-the-badge&logoColor=white" alt="F1 Dark Asphalt" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Kotlin-2.0.20-%237F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Jetpack%20Compose-2024.09.02-%234285F4?style=for-the-badge&logo=android&logoColor=white" alt="Jetpack Compose" /></a>
</p>

---

## 🏎️ Descripción General

**Stint** ofrece una experiencia inmersiva y de alto rendimiento para seguir cada detalle de la temporada de Fórmula 1. Diseñada con los colores oficiales de la competición, elimina la coloración dinámica impredecible (Material You) para mantener una estética pura de paddock y telemetría.

### ✨ Características Principales

- **Dashboard Principal (`:feature:home`)**: Resumen del próximo Gran Premio con cuenta regresiva, sesiones del fin de semana y tabla rápida de líderes.
- **Telemetría y Tiempos en Vivo (`:feature:livetiming`)**: Integración con la API de OpenF1 para streaming de datos de carrera, sectores e intervalos.
- **Calendario Oficial de la Temporada (`:feature:calendar`)**: Lista completa de grandes premios con trazados de circuitos, horarios locales y rondas completadas.
- **Clasificación del Campeonato (`:feature:standings`)**: Tablas de posiciones de Pilotos y Constructores actualizadas tras cada carrera.

---

## 🎨 Identidad Visual Oficial F1

La interfaz de Stint adopta una estética oscura inspirada en la noche de carrera y los sistemas de telemetría de los garajes de F1:

| Elemento | Token | Código Hexadecimal | Propósito |
| :--- | :--- | :--- | :--- |
| **Fondo Principal** | `F1DarkAsphalt` | `#15151E` | Superficie y fondo principal de la aplicación, barra de estado y navegación. |
| **Acento Primario** | `F1Red` | `#FF1E00` | Color oficial de competición, llamadas a la acción y elementos destacados. |
| **Superficie de Tarjetas** | `F1Carbon` | `#1E1F2B` | Elevación sutil para contenedores y tarjetas de contenido. |
| **Bordes y Delimitadores** | `F1CardBorderDark` | `#32364A` | Separación limpia de componentes de carrera. |

> **Nota sobre Material You**: Se ha eliminado conscientemente la tematización dinámica del fondo de pantalla del sistema operativo para preservar la consistencia visual y la identidad de marca de la Fórmula 1 en cualquier dispositivo Android.

---

## 📐 Ícono de la Aplicación

El ícono oficial de Stint está desarrollado en formato vectorial SVG y adaptado para los estándares de **Android Adaptive Icons** (`mipmap-anydpi-v26`):

- **SVG Maestro**: [`art/icon.svg`](art/icon.svg) (utilizado en GitHub y material de difusión).
- **Foreground Vectorial**: [`app/src/main/res/drawable/ic_launcher_foreground.xml`](app/src/main/res/drawable/ic_launcher_foreground.xml), escalado dentro de la zona segura de 72dp del canvas de 108dp.
- **Background Vectorial**: [`app/src/main/res/drawable/ic_launcher_background.xml`](app/src/main/res/drawable/ic_launcher_background.xml) utilizando el fondo oficial `#15151E`.

---

## 🏛️ Arquitectura Modular

El proyecto implementa una arquitectura modular siguiendo las directrices oficiales de Android (Now in Android):

```
stint-app/
├── app/                        # Módulo de aplicación principal y navegación raíz
├── core/
│   ├── common/                 # Utilidades generales, dispatchers de coroutines
│   ├── designsystem/           # Tokens de diseño F1, tipografía, componentes y tema
│   ├── model/                  # Entidades de dominio y modelos de datos
│   └── network/                # Clientes HTTP (Ktor) y repositorios de datos
├── feature/
│   ├── home/                   # Pantalla de inicio y tarjeta de próxima carrera
│   ├── livetiming/             # Telemetría y tiempos de sesión
│   ├── calendar/               # Calendario de grandes premios
│   └── standings/              # Clasificación del campeonato
└── art/
    └── icon.svg                # Ícono oficial del proyecto en formato SVG
```

---

## 🌐 Fuentes de Datos

- **[Jolpica Ergast API](https://api.jolpi.ca/ergast/f1/)**: Proveedor moderno para calendarios, resultados históricos y clasificaciones de pilotos y constructores.
- **[OpenF1 API](https://openf1.org/)**: Proveedor en tiempo real para datos de telemetría, sesiones en directo e intervalos de pilotos.

---

## 🚀 Compilación y Ejecución

### Prerrequisitos

- **JDK 17** o superior
- **Android SDK** con API 35 (compileSdk 35, minSdk 26)

### Comandos de Compilación

Clonar el repositorio y ejecutar con el wrapper de Gradle:

```bash
# Compilar versión Debug
./gradlew assembleDebug

# Compilar versión Release
./gradlew assembleRelease

# Ejecutar verificación de linter
./gradlew lint
```
