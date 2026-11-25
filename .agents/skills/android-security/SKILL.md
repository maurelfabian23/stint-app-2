---
name: android-security
description: >-
  Provides security best practices, vulnerability prevention guidelines, and defensive coding rules for the Stint Android application. Use when handling network requests, SQLite queries, secrets, signing keys, manifest configurations, ProGuard/R8 rules, or external data sanitization.
---

# Android Security & Defensive Engineering Skill (Stint)

This skill establishes defensive security standards and vulnerability mitigations across all modules of the **Stint** project (`minSdk 26`, `targetSdk 36`).

---

## 1. Secure Network & Transport Layer

* **HTTPS Enforcement**: All remote communications must strictly utilize HTTPS with TLS 1.2+.
  - Jolpica Ergast API: `https://api.jolpi.ca/ergast/f1/`
  - OpenF1 API: `https://api.openf1.org/v1/`
  - Formula 1 Official Media CDN: `https://media.formula1.com/`
* **Cleartext Traffic Disabled**:
  Ensure cleartext HTTP traffic is blocked at the manifest and network security configuration level:
  ```xml
  android:usesCleartextTraffic="false"
  ```
* **Safe Deserialization**:
  Use `kotlinx.serialization` with `ignoreUnknownKeys = true` and `isLenient = false` to prevent deserialization vulnerabilities and payload injection crashes from third-party endpoints.

---

## 2. Safe Database & SQLite Operations (`:core:database`)

* **Strict Prohibition of Raw String Concatenation**:
  Never construct queries using string templates or string concatenation (`"WHERE round = '" + round + "'"`).
* **Mandatory Parameterized Queries**:
  Always pass bound parameters through selection arguments:
  ```kotlin
  // SECURE: Parameterized query
  db.rawQuery(
      "SELECT * FROM session_results WHERE season = ? AND round = ? AND session_id = ?",
      arrayOf(season, round, sessionId)
  )
  ```
* **Defensive Column Reading**:
  Always use `getColumnIndexOrThrow` with safe defaults or coercion to avoid crashes on database migrations:
  ```kotlin
  val positionIndex = cursor.getColumnIndexOrThrow("position")
  val position = cursor.getInt(positionIndex).coerceAtLeast(1)
  ```
* **Transaction Isolation**:
  Wrap batch inserts or updates inside `db.beginTransaction()` and `db.setTransactionSuccessful()` to avoid state corruption during app termination.

---

## 3. Secrets Management & Signing Key Isolation

* **Zero Hardcoded Secrets**:
  Never commit API tokens, passwords, or production keystores to VCS.
* **Release Signing via Environment Variables**:
  Keystores and credentials must be supplied dynamically via environment variables during CI (GitHub Secrets):
  ```kotlin
  val keystorePath = System.getenv("KEYSTORE_PATH")
  val keystorePassword = System.getenv("KEY_STORE_PASSWORD")
  val keyAlias = System.getenv("ALIAS")
  val keyPassword = System.getenv("KEY_PASSWORD")
  ```
* **Git Hygiene**:
  Ensure the following patterns are present in `.gitignore`:
  ```gitignore
  *.keystore
  *.jks
  local.properties
  secrets.properties
  release.keystore
  ```

---

## 4. Android Manifest & Component Hardening

* **Non-Exported Components**:
  Activities, services, and receivers that are not external entry points must be marked `android:exported="false"`. Only the launcher activity is exported (it needs `exported="true"` for its `MAIN`/`LAUNCHER` intent filter):
  ```xml
  <!-- Internal component: not reachable from other apps -->
  <service
      android:name=".sync.SomeInternalService"
      android:exported="false" />

  <!-- The launcher is the only exported entry point -->
  <activity
      android:name=".MainActivity"
      android:exported="true">
      <intent-filter>
          <action android:name="android.intent.action.MAIN" />
          <category android:name="android.intent.category.LAUNCHER" />
      </intent-filter>
  </activity>
  ```
* **Implicit Intent Protection**:
  Use explicit intents (`Intent(context, TargetActivity::class.java)`) for internal component communications.

---

## 5. R8 (minify + resource shrinking)

* Release builds use `isMinifyEnabled = true` and `isShrinkResources = true`; the rules are in `app/proguard-rules.pro`.
* kotlinx.serialization, Room, Hilt, Firebase, Coil and OkHttp ship their own consumer rules: do **not** add blanket `-keep` rules for them. The project file only keeps attributes and silences JVM-only classes referenced by Ktor:
  ```proguard
  -keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
  -keepattributes SourceFile,LineNumberTable
  -renamesourcefileattribute SourceFile
  -dontwarn org.slf4j.**
  -dontwarn java.lang.management.**
  -dontwarn javax.management.**
  ```
* Add a rule only for a real failure: a missing-class error from `:app:minifyReleaseWithR8` (run by `PR Checks`) or a crash in a release build. Keep the R8 `mapping.txt` artifact of each release to de-obfuscate crash traces.
* Never log secrets; `Log.d`/`Log.v` should not carry personal data even in debug.
