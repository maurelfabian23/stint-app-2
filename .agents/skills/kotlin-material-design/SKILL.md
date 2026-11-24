---
name: kotlin-material-design
description: >-
  Provides guidelines, design system rules, and Jetpack Compose Material 3 Expressive patterns for the Stint application. Use whenever developing or refactoring UI components, screens, styling, typography, animations, motion tokens, or team visual identities.
---

# Kotlin 2.0 + Material 3 Expressive Design Skill (Stint)

This skill governs the development of UI components and screens within the **Stint** project, adhering to **Jetpack Compose**, **Material 3 Expressive**, and the **Formula 1®** visual identity.

---

## 1. Core Visual Principles & F1 Identity

* **Dark Performance Theme**: The primary canvas consists of `F1DarkAsphalt` (`0xFF15151E`, background), `F1Carbon` (`0xFF1E1F2B`, cards/surface), `F1SurfaceVariantDark` (`0xFF262837`) and `F1CardBorderDark` (`0xFF32364A`, borders). Shared semantic colours (medals, gain/loss, caution) are in `StatusColors`; team colours and crests resolve through `TeamId.from(...)` (`TeamColors.forConstructor` / `TeamLogos.forConstructor`). High contrast is maintained for split-second readability.
* **Official Team Palette (`TeamColors`)**:
  Always resolve constructor branding colors using `TeamColors.forConstructor(constructorId)`:
  ```kotlin
  val teamColor = TeamColors.forConstructor(driver.constructorId)
  ```
  Available official colors include 2026 teams: Audi (`0xFFF50537`), Cadillac (`0xFF909090`), Ferrari, Red Bull, Mercedes, McLaren, Aston Martin, Alpine, Williams, Haas, Kick Sauber, RB.
* **Team Crests & Logos (`TeamLogos`)**:
  Render team insignias via `TeamLogos.forConstructor(constructorId: String): Int` using `ContentScale.Fit` inside square containers (standard `44.dp` or `46.dp`).

---

## 2. Typography: Variable Fonts (`GoogleSansFlexFamily`)

* **Strict Rule**: All text styles and font weights must use the variable font located in `core/designsystem/src/main/res/font/google_sans_flex.ttf`.
* Do **NOT** instantiate static `FontFamily` with duplicate names.
* `GoogleSansFlexFamily` (`theme/Type.kt`) registers each weight with its `FontVariation.Settings`, so a normal `fontWeight` picks the right axis value:
  ```kotlin
  val style = MaterialTheme.typography.titleMedium.copy(
      fontFamily = GoogleSansFlexFamily,
      fontWeight = FontWeight.Bold
  )
  ```
* Custom axes (e.g. width) go through `FontVariation.Settings` when declaring a `Font`:
  ```kotlin
  Font(
      resId = R.font.google_sans_flex,
      weight = FontWeight.Bold,
      variationSettings = FontVariation.Settings(
          FontVariation.weight(700),
          FontVariation.width(90f)
      )
  )
  ```
* **Numbers that change in place** (times, gaps, counters): keep the family and add tabular digits, never `FontFamily.Monospace`:
  ```kotlin
  style.copy(fontFamily = GoogleSansFlexFamily, fontFeatureSettings = TABULAR_NUMBERS) // "tnum"
  ```
* Base typographies should be derived from `MaterialTheme.typography` (e.g. `titleMedium`, `labelSmall`, `headlineMedium`).

---

## 3. Motion & Physics-Based Animations (`MotionTokens`)

Located in `com.stint.core.designsystem.motion`:

### 3.1 Spring Physics Tokens
Use the official spring physics tokens for interactive and transitional elements:
* `bouncySpring()` (`ExpressiveBouncyFloat`): `dampingRatio = 0.7f`, `stiffness = 400f`. Ideal for tactile touch/release feedback.
* `snappySpring()` (`ExpressiveSnappyFloat`): `dampingRatio = 0.65f`, `stiffness = 1500f`. Ideal for tabs, month selectors, and chip switching.
* `spatialSpring()` (`ExpressiveSpatialFloat`): For screen transitions, expanding sheets, and container transforms.
* `gentleSpring()` (`ExpressiveGentleFloat`): For subtle opacity fades and content reveals.

### 3.2 Tactile Compression (`Modifier.expressiveBounceClickable`)
Every interactive card, timing row, or clickable surface must apply tactile compression:
```kotlin
Modifier
    .expressiveBounceClickable(
        scaleDown = 0.955f,
        onClick = { /* action */ }
    )
```

### 3.3 Rolling Digits (`RollingDigitsText`)
For countdown timers, clock updates, and lap delta changes, use `RollingDigitsText` to render an odometer-style rolling animation per digit:
```kotlin
RollingDigitsText(
    value = timeOrGapString,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurface
)
```

### 3.4 Smooth Lazy List Reordering
Always supply a stable `key` and attach `Modifier.animateItem()` to items in `LazyColumn` or `LazyRow` (TimingTower, Standings, Calendar):
```kotlin
LazyColumn {
    items(
        items = standings,
        key = { it.driverNumber }
    ) { standing ->
        StandingRow(
            standing = standing,
            modifier = Modifier.animateItem(
                placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
            )
        )
    }
}
```

---

## 4. Screen Architecture: MVI / MVVM Standards

Each feature module must follow the unidirectional data flow contract:

1. **Immutable `UiState`**:
   ```kotlin
   sealed interface FeatureUiState {
       data object Loading : FeatureUiState
       data class Success(val data: FeatureData) : FeatureUiState
       data class Error(val message: String) : FeatureUiState
   }
   ```
2. **StateFlow ViewModel**:
   - Injects repository via `F1Repository.create()`.
   - Exposes `val uiState: StateFlow<FeatureUiState>`.
   - Preserves user tab/filter selections across network refreshes.
3. **Stateless UI Pattern**:
   - The root `@Composable FeatureScreen` collects `uiState` and passes data/lambdas down.
   - Child components must be stateless, receiving pure models and emitting event lambdas.

