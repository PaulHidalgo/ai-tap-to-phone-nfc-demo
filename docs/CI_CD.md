# CI/CD & Firebase Deployment Guide

This project wires **GitHub Actions** directly to our [Mobile Gitflow](GITFLOW.md) strategy while preserving OpenSec guarantees (never committing `google-services.json`, keystores, or service account credentials to this public repository).

---

## Workflows

| Workflow | File | Trigger | Purpose |
|---|---|---|---|
| **CI — Test & Build** | `.github/workflows/ci.yml` | PRs to `develop`/`main`, pushes to `develop`, `main`, `release/**`, `hotfix/**` | OpenSec guard (blocks tracked secrets/config files), runs unit tests, builds & uploads `app-debug.apk` (14-day artifact). |
| **CD — Internal Distribution** | `.github/workflows/distribute-develop.yml` | Push to `develop` (or manual dispatch) | Runs tests, builds `app-debug.apk` (30-day artifact), and distributes to **Firebase App Distribution** when service account secret is configured. |
| **CD — Release Tag** | `.github/workflows/release.yml` | Tags `v*` (or manual dispatch) | Runs tests, builds signed **APK + AAB** (if keystore secrets exist; otherwise PoC debug APK), creates **GitHub Release**, and optionally pushes to Firebase App Distribution. |

---

## OpenSec / OSS-Friendly Firebase Wiring

`app/build.gradle.kts` applies `com.google.gms.google-services` **only if `app/google-services.json` exists**:

- **CI / Local with Firebase:** `app/google-services.json` is decoded from `GOOGLE_SERVICES_JSON_BASE64` (and removed in an `if: always()` cleanup step).
- **Clean OSS clones / Fork PRs:** Gradle builds cleanly with zero credentials required.

---

## Required GitHub Secrets & Variables

Configure under **Settings → Secrets and variables → Actions**:

### Secrets (encrypted)
| Name | Required for | Notes |
|---|---|---|
| `GOOGLE_SERVICES_JSON_BASE64` | CI / Firebase plugin wiring | Base64-encoded contents of `google-services.json` (never commit the raw file). |
| `FIREBASE_SERVICE_CREDENTIALS_JSON` | Automatic Firebase App Distribution uploads | Google Cloud Service Account JSON with role **Firebase App Distribution Admin** (`google-services.json` alone cannot upload builds). |
| `KEYSTORE_BASE64` | Signed release APK/AAB | Optional until ready for Google Play. |
| `KEYSTORE_PASSWORD` | Signed release APK/AAB | Optional. |
| `KEY_ALIAS` | Signed release APK/AAB | Optional. |
| `KEY_PASSWORD` | Signed release APK/AAB | Optional. |

### Variables (non-secret)
| Name | Example / Default | Notes |
|---|---|---|
| `FIREBASE_APP_ID` | `1:<project_number>:android:<app_hash>` | Found in Firebase Console → Project Settings → Your Apps. |
| `FIREBASE_TESTERS_GROUP` | `internal-testers` (default) | Tester group alias created in Firebase App Distribution. |

---

## Security Checklist for Firebase

- Restrict the Android API key in **Google Cloud Console → APIs & Services → Credentials** to package `com.paulhidalgo.taptophone` + your debug/release SHA-1 signing certificate fingerprints.
- Keep `google-services.json` strictly ignored by `.gitignore`.
- Before adding runtime Firebase SDKs (e.g., Analytics/Crashlytics), review privacy implications against [SECURITY.md](../SECURITY.md).
