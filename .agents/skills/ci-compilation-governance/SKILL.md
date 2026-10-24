---
name: ci-compilation-governance
description: >-
  Enforces compilation, testing, and CI/CD governance for the Stint Android project. Use when building, testing, verifying code changes, preparing pull requests, or monitoring GitHub Actions builds when merging to the main branch instead of compiling heavy release artifacts locally.
---

# CI/CD Compilation Governance & GitHub Actions Monitoring Skill (Stint)

This skill enforces the build delegation policy for the **Stint** project: **heavy compilation, release packaging, and production artifact generation must always be executed and monitored in GitHub Actions upon merging to `main`, rather than running heavy release builds locally.**

---

## 1. Governance Rules: Local vs. Cloud CI

| Task / Responsibility | Local Environment (Developer / Agent) | GitHub Actions CI (`main` Branch) |
| :--- | :--- | :--- |
| **Unit Testing** | Allowed (Targeted: `./gradlew :module:testDebugUnitTest`) | Mandatory (Automated CI validation) |
| **Code Formatting & Lint** | Allowed (`./gradlew lintDebug` or quick check) | Mandatory (Enforced before artifact generation) |
| **Release Compilation (`assembleRelease`)** | **PROHIBITED** (Avoid local CPU drain, signing risks) | **MANDATORY** (Automated runner with cloud caching) |
| **APK Signing & Packaging** | Only standard debug keystore | Production keystore from GitHub Secrets |
| **Artifact Publishing** | Never local | Cloud Artifacts (`actions/upload-artifact@v4`) |

### Core Directives for Developers and AI Agents:
1. **Never run `assembleRelease` locally**: Production builds require specific signing configurations and memory allocations that belong exclusively in the automated CI container.
2. **Local checks must be targeted**: Run only the specific module test that was touched (e.g., `./gradlew :feature:livetiming:testDebugUnitTest`) or check syntax.
3. **Trigger on Merge to `main`**: When code changes are merged into the `main` branch, GitHub Actions workflow `.github/workflows/android-release.yml` triggers automatically.

---

## 2. GitHub Actions Workflow Architecture

The repository's build pipeline is defined in [`.github/workflows/android-release.yml`](file:///c:/Users/Usuario/Documents/stint-app-2/.github/workflows/android-release.yml):

* **Triggers**:
  - `push` to `main` branch.
  - Manual execution via `workflow_dispatch`.
* **Execution Environment**:
  - `ubuntu-latest` with Temurin JDK and Gradle cache enabled.
* **Keystore Setup**:
  - If `SIGNING_KEY` secret is provided in GitHub repository settings, it decodes it into `app/release.keystore`.
  - If absent, it automatically provisions an ephemeral CI signing keystore to guarantee reproducible artifact generation.
* **Build Step**:
  - Executes `./gradlew assembleRelease --stacktrace`.
* **Artifact Delivery**:
  - Uploads the signed release APK to GitHub Actions run artifacts with 14-day retention.

---

## 3. Monitoring CI/CD Builds via GitHub CLI (`gh`)

Developers and AI agents can observe, monitor, and retrieve build results from GitHub Actions without leaving the terminal:

### 3.1 List Recent Workflow Runs
```powershell
gh run list --workflow=android-release.yml --limit 5
```

### 3.2 Watch Build Progress in Real Time
```powershell
gh run watch <run-id>
```

### 3.3 Inspect Logs on Build Failures
```powershell
gh run view <run-id> --log-failed
```

### 3.4 Download Release Artifacts
Once the workflow run completes with status `completed` and conclusion `success`:
```powershell
gh run download <run-id> --name stint-app-release-apk --dir ./build-artifacts
```

---

## 4. Pull Request & Merge Workflow Checklist

Before merging any feature or fix branch into `main`:
1. [ ] Targeted unit tests pass locally (`./gradlew :core:network:testDebugUnitTest :feature:livetiming:testDebugUnitTest`).
2. [ ] No uncommitted files or secrets in local git status (`git status`).
3. [ ] Commit with clean, descriptive message following Conventional Commits (`fix(livetiming): ...`).
4. [ ] Push branch to remote and create Pull Request to `main`.
5. [ ] Merge PR into `main`.
6. [ ] Monitor the automated GitHub Actions execution using `gh run watch` to verify green release build.

