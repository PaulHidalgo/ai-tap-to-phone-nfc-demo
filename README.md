# ai-tap-to-phone-nfc-demo

An open-source, security-by-design Android proof of concept showcasing **Tap to Phone (NFC/EMV) inspection**, a **Redaction-First AI explanation pipeline**, and runtime posture checks mapped to open standards (**OWASP MASVS v2** and **PCI CPoC** principles).

> **Disclaimer:** Educational proof of concept only. Performs **read-only** contactless inspection (`SELECT PPSE` → `SELECT AID` → `GPO` / sample record metadata) with zero payment processing, zero PIN/CVM capture, zero card data persistence, and no EMV/PCI certification.

---

## Key Capabilities

- **Tap & Pay Console (`:app`)**: Dark-first Fintech Security Console (with Light mode toggle), bilingual UI (**EN / ES**), simulated checkout amounts, pulsing NFC radar, and runtime OpenSec posture badges (`NFC`, `FLAG_SECURE`, `RAM Only`).
- **Read-Only Live NFC + 5-Scenario Simulator (`:core-nfc`)**:
  - `IsoDepTransport`: safe Android `NfcAdapter.enableReaderMode` wrapper.
  - `SimulatedCardTransport`: deterministic scenarios using synthetic test data — *Visa Contactless*, *Mastercard PayPass*, *Relay Latency Anomaly (420 ms)*, *Truncated / Malformed TLV*, and *Unsupported Card (`SW 6A82`)*.
- **Pure Kotlin EMV & BER-TLV Engine (`:core-emv`)**: Recursive BER-TLV parser that safely rejects truncated/malformed payloads without crashing, APDU builders, `SW1/SW2` catalog, and AID scheme lookup.
- **Redaction-First Security Boundary (`:core-security`)**: Masks PAN (`5A`) to last 4 digits only, strips Track 1/2 (`56`/`57`), cardholder name (`5F20`), expiry (`5F24`), and cryptograms (`9F26`) from **both decoded TLV items and raw APDU response hex** before leaving memory.
- **Pluggable Explainable AI (`:core-ai`)**:
  - `OfflineRuleExplainer`: works 100% offline with zero API keys (bilingual ES/EN explanations).
  - `ByoLlmProviderStub`: shows the sanitized prompt boundary ready for wiring Gemini, OpenAI, or local Ollama strictly *after* redaction.

---

## Multi-Module Architecture

```mermaid
flowchart TD
    app[":app (Compose M3 + Runtime Checks + Wiring)"]
    nfc[":core-nfc (IsoDep Reader + Mock Transport)"]
    emv[":core-emv (Pure Kotlin: APDU + BER-TLV)"]
    sec[":core-security (Pure Kotlin: Redaction + MASVS/CPoC)"]
    ai[":core-ai (Pure Kotlin: Explainer + Redacted Input)"]

    app --> nfc
    app --> emv
    app --> sec
    app --> ai
    nfc --> emv
    ai --> sec
    sec --> emv
```

| Module | Type | Responsibility |
|---|---|---|
| `:core-emv` | Pure Kotlin JVM | APDU builders, BER-TLV parser, EMV tag catalog, `CardScheme` |
| `:core-security` | Pure Kotlin JVM | `RedactionPipeline`, `SessionRiskEvaluator`, OWASP MASVS / PCI CPoC control mapping |
| `:core-ai` | Pure Kotlin JVM | `AiExplainerProvider`, offline bilingual explainer, BYO-LLM prompt preview stub |
| `:core-nfc` | Android Library | `NfcTransport`, `EmvSessionRunner`, `IsoDepTransport`, `SimulatedCardTransport` |
| `:app` | Android App | Jetpack Compose M3 UI, `FLAG_SECURE`, emulator/debuggable/NFC posture checks |

---

## Build & Verify

Requirements: JDK 17+ (tested on OpenJDK 21), Android SDK 35 (`ANDROID_HOME` configured).

```bash
# Run unit tests across all modules
./gradlew test

# Build debug APK
./gradlew :app:assembleDebug
```

Generated APK: `app/build/outputs/apk/debug/app-debug.apk`.

---

## OpenSec & Workflow Documentation

- [Security Policy & Data Handling](SECURITY.md)
- [Threat Model (STRIDE + MASVS / PCI CPoC Mapping)](docs/THREAT_MODEL.md)
- [Gitflow Strategy (Branches & Store Releases)](docs/GITFLOW.md)
- [CI/CD & Firebase Deployment Guide](docs/CI_CD.md)
- [Contributing Guide](CONTRIBUTING.md)

## License

MIT License — see [LICENSE](LICENSE).
