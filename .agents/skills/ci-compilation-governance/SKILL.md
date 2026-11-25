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
| **Artifact Publishing** | Never local | Cloud Artifacts (`actions/upload-artifact`) |

### Core Directives for Developers and AI Agents:
1. **Never run `assembleRelease` locally**: Production builds require specific signing configurations and memory allocations that belong exclusively in the automated CI container.
2. **Local checks must be targeted**: Run only the specific module test that was touched (e.g., `./gradlew :feature:livetiming:testDebugUnitTest`) or check syntax.
3. **Trigger on Merge to `main`**: When code changes are merged into the `main` branch, GitHub Actions workflow `.github/workflows/android-release.yml` triggers automatically.

---

## 2. GitHub Actions Workflow Architecture

Two workflows live in `.github/workflows/`:

**`pr-checks.yml`** (every pull request and every push to a non-`main` branch):
* `./gradlew testDebugUnitTest lintDebug assembleDebug`
* `./gradlew :app:minifyReleaseWithR8` (R8 needs no signing key, so shrinking errors surface in the PR).

**[`android-release.yml`](../../../.github/workflows/android-release.yml)** (push to `main`, or manual `workflow_dispatch`):
* `ubuntu-latest`, Temurin JDK 17, Gradle cache (`gradle/actions/setup-gradle`). Actions are pinned by commit SHA (Dependabot keeps them current).
* **Signing is strict**: the job fails if any of `SIGNING_KEY` (base64 keystore), `KEY_STORE_PASSWORD`, `ALIAS` or `KEY_PASSWORD` is missing. There is **no** ephemeral or debug-key fallback. The keystore is decoded to the runner's temp dir and deleted at the end.
* Runs the unit tests, then `./gradlew assembleRelease bundleRelease` (R8 + resource shrinking enabled).
* Uploads `stint-app-release-apk`, `stint-app-release-aab` and `stint-app-release-mapping` (R8 mapping, needed to read obfuscated crash traces), 14-day retention.
* `versionCode` = `GITHUB_RUN_NUMBER`.

---

## 3. Monitoring CI/CD Builds via GitHub CLI (`gh`)

Developers and AI agents can observe, monitor, and retrieve build results from GitHub Actions without leaving the terminal:

### 3.1 List Recent Workflow Runs
```bash
gh run list --workflow=android-release.yml --limit 5
```

### 3.2 Watch Build Progress in Real Time
```bash
gh run watch <run-id>
```

### 3.3 Inspect Logs on Build Failures
```bash
gh run view <run-id> --log-failed
```

### 3.4 Download Release Artifacts
Once the workflow run completes with status `completed` and conclusion `success`:
```bash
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

