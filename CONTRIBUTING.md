# Contributing Guide

Thank you for contributing to `ai-tap-to-phone-nfc-demo`!

## Workflow (Gitflow)

1. Read our branching and release rules in [docs/GITFLOW.md](docs/GITFLOW.md).
2. Branch off **`develop`** using the appropriate prefix (`feat/`, `fix/`, `sec/`, `docs/`).
3. Keep changes focused and commit using **Conventional Commits** (e.g., `feat(core-ai): ...`, `sec(app): ...`).
4. Run unit tests and a debug build before opening a Pull Request:

```bash
./gradlew test :app:assembleDebug
```

5. Open a Pull Request targeting **`develop`** (only `release/*` and `hotfix/*` target `main`).

## OpenSec & Privacy Invariants

All PRs **must** preserve these non-negotiable guarantees from [SECURITY.md](SECURITY.md):

- **Never commit real card data**, PANs, Track 1/2 dumps, keystores, or API keys. Use synthetic test data in `SimulatedCardTransport` and unit tests.
- **Redaction-First AI boundary:** `:core-ai` may only accept `RedactedSessionTrace` from `:core-security`. Raw `EmvSessionResult` instances must never cross into AI providers or external endpoints.
- **Read-only scope:** Do not add payment authorization, PIN/CVM capture, or cryptogram generation flows to this educational PoC.
- **Zero persistence & zero sensitive logging:** Never write APDU traces or card metadata to disk, `SharedPreferences`, databases, or `Logcat`.

## Pull Request Checklist

- [ ] Targets `develop` (or `main` for `release/*` / `hotfix/*`).
- [ ] Uses Conventional Commits and clear PR description.
- [ ] `./gradlew test :app:assembleDebug` passes.
- [ ] No sensitive data, secrets, or hardcoded environment paths introduced.
- [ ] Bilingual UI strings updated in both `values/strings.xml` and `values-es/strings.xml` (if UI text changed).
