# Gitflow Strategy (Mobile & Store Releases)

This repository follows a **Mobile-adapted Gitflow** designed for clear milestone tracking, reproducible Android builds, and predictable **Google Play / GitHub Release** deliverables.

---

## Branching Model

```mermaid
flowchart LR
    main["main (Production / Tags vX.Y.Z)"]
    dev["develop (Integration)"]
    feat["feat/* (New features)"]
    sec["sec/* / docs/* (OpenSec & docs)"]
    rel["release/X.Y.Z (QA & Store RC)"]
    hot["hotfix/X.Y.Z (Urgent fix)"]

    dev --> feat
    feat -->|"PR + Tests"| dev
    dev --> sec
    sec -->|"PR"| dev
    dev --> rel
    rel -->|"PR + Tag vX.Y.Z"| main
    rel -->|"Back-merge"| dev
    main --> hot
    hot -->|"PR + Tag vX.Y.Z+1"| main
    hot -->|"Back-merge"| dev
```

| Branch | Created from | Merges into | Purpose / Deliverable |
|---|---|---|---|
| `main` | — | — | **Stable, releasable code only.** Every merge corresponds to a SemVer tag (`v0.1.0`, `v0.2.0`, `v1.0.0`). |
| `develop` | `main` | `release/*` | **Daily integration branch** reflecting the upcoming release (suitable for *Internal Testing*). |
| `feat/<scope>-<name>` | `develop` | `develop` (PR) | Single feature or milestone (e.g., `feat/ai-gemini-adapter`, `feat/ci-apk-artifacts`). |
| `fix/<description>` | `develop` | `develop` (PR) | Regular bug fixes discovered during development. |
| `sec/<description>` | `develop` | `develop` (PR) | OpenSec hardening (attestation, static security checks, SBOM, threat model). |
| `docs/<description>` | `develop` | `develop` (PR) | Documentation, architecture diagrams, or release guides. |
| `release/<X.Y.Z>` | `develop` | `main` **and** `develop` | Freezes scope, bumps `versionName`/`versionCode`, validates on physical NFC device, generates `.aab`/`.apk`. |
| `hotfix/<X.Y.Z>` | `main` | `main` **and** `develop` | Critical fix on top of a released production version. |

> **Golden rule:** Never push directly to `main` or `develop`. Every change enters through a Pull Request with passing tests.

---

## Versioning & Google Play Track Mapping

Always keep **Git tag**, `versionName`, and `versionCode` in sync inside `app/build.gradle.kts`.

| Track / Deliverable | Branch / Tag | Example |
|---|---|---|
| Local Dev / Internal Testing | `develop` | `0.2.0-dev` |
| Closed / Open Testing (RC) | `release/0.2.0` + tag `v0.2.0-rc.1` | `0.2.0-rc.1` (`versionCode = 2`) |
| Production + GitHub Release | `main` + tag `v0.2.0` | `0.2.0` (`versionCode = 2`) |

### SemVer Guidelines
- **`0.x.y`**: Proof of concept, MVP, and iterative early demos (e.g., `0.1.0` MVP core).
- **`1.0.0`**: First stable release ready for formal publication.
- **`versionCode`**: Strictly increasing integer (`1`, `2`, `3`…) incremented **only** inside `release/*` or `hotfix/*`.

---

## Conventional Commits

Use Conventional Commits so changelogs and store release notes stay easy to generate:

- `feat(<scope>): ...` — New feature
- `fix(<scope>): ...` — Bug fix
- `sec(<scope>): ...` — Security/OpenSec hardening
- `test(<scope>): ...` — Unit or integration tests
- `docs: ...` — Documentation updates
- `chore(release): bump version to X.Y.Z (code N)` — Release version bump

---

## Release Checklist (`release/X.Y.Z`)

1. Branch `release/X.Y.Z` from `develop`.
2. Bump `versionName` and increment `versionCode` in `app/build.gradle.kts`.
3. Verify `./gradlew test :app:assembleDebug` passes cleanly (and signed release `.aab` once keystore signing is configured).
4. Validate NFC reading and simulator scenarios on a physical Android device with NFC.
5. Update release notes / `CHANGELOG.md` and confirm OpenSec checks (`FLAG_SECURE`, zero persistence, no secrets, no real card logs).
6. Open PR `release/X.Y.Z` → `main`.
7. After merge, tag `main` with `vX.Y.Z` and publish the GitHub Release / upload artifact to Google Play.
8. Back-merge `main` (or `release/X.Y.Z`) into `develop` so version bumps and release fixes stay synchronized.
