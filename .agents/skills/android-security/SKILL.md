---
name: android-security
description: >-
  Provides security best practices, vulnerability prevention guidelines, and defensive coding rules for the Stint Android application. Use when handling network requests, SQLite queries, secrets, signing keys, manifest configurations, ProGuard/R8 rules, or external data sanitization.
---

# Android Security & Defensive Engineering Skill (Stint)

This skill establishes defensive security standards and vulnerability mitigations across all modules of the **Stint** project (`minSdk 26`, `targetSdk 35`).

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
  Activities, services, and receivers that are not deep-link targets must be marked `android:exported="false"`:
  ```xml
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

## 5. ProGuard / R8 Obfuscation & Serialization Safety

* Keep data models annotated with `@Serializable` protected from aggressive shrinking:
  ```proguard
  -keepattributes *Annotation*,Signature
  -keepclassmembers class * {
      @kotlinx.serialization.SerialName <fields>;
  }
  ```
* Strip logging and debugging statements (`Log.d`, `Log.v`) in production builds through ProGuard rules where appropriate.

