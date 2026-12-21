# Threat Model — TapToPhone OpenSec MVP

Simplified **STRIDE** threat model mapped to **OWASP MASVS v2** and **PCI CPoC** principles for the educational Tap-to-Phone NFC Inspector MVP.

## Assets & Trust Boundaries

- **Assets:** Contactless card metadata in volatile memory, PAN / Track 2 bytes encountered during `READ RECORD`, session risk telemetry, user API keys (post-MVP).
- **Trust Boundaries:**
  1. **Untrusted RF Field → `:core-nfc` (`IsoDep`)**: Card responses may be malformed, truncated, or delayed by a relay proxy.
  2. **`:core-emv` → `:core-security` (`RedactionPipeline`)**: Raw APDU payloads enter the sanitizer and exit strictly as `RedactedSessionTrace`.
  3. **`:core-security` → `:core-ai` (`AiExplainerProvider`)**: Only redacted metadata and scrubbed hex may cross toward offline or future LLM explainers.

## STRIDE Analysis

| Threat | Category | Example in Tap-to-Phone | MVP Mitigation | Standard Ref |
|---|---|---|---|---|
| Sensitive card data leaked to LLM/UI | Information Disclosure | Sending raw `5A` PAN or `57` Track 2 APDU hex into an AI prompt or UI card | `RedactionPipeline` masks PAN to last-4 and scrubs sensitive tag bytes from **both** TLV values and raw hex; enforced by `RedactionPipelineTest` | OWASP MASVS-PRIVACY |
| Screenshots / screen recording of card trace | Information Disclosure | Background recorder or shoulder-surfing capturing the Inspector tab | `FLAG_SECURE` enabled in `MainActivity` and reflected in the OpenSec posture strip | OWASP MASVS-PLATFORM |
| Card trace persisted on disk or backup | Information Disclosure | App data extracted via ADB backup or local SQLite inspection | Volatile RAM-only state, **Clear RAM** action, `android:allowBackup="false"`, zero file/DB writes | OWASP MASVS-STORAGE |
| Malformed / fuzzing NFC tag crashes app | Denial of Service / Tampering | Truncated BER-TLV length field causing `ArrayIndexOutOfBoundsException` | `BerTlvParser` enforces strict bounds & nesting depth limits, returns `isMalformed = true`, raises `MALFORMED_TLV` high-risk finding | OWASP MASVS-CODE / EMV Book 3 |
| Contactless relay / proxy attack | Spoofing / Tampering | Attacker relays NFC frames between distant card and phone, adding latency | `SessionRiskEvaluator` flags elevated latency (`>= 150 ms`) and relay-like spikes (`>= 250 ms`); demonstrated via `RELAY_LATENCY` simulator scenario | EMV Contactless / Relay Mitigation |
| Running PoC on rooted/emulated/debuggable host | Elevation of Privilege / Tampering | Compromised OS hooking NFC APIs | Runtime `AndroidPostureChecker` flags debuggable builds & emulator heuristics visibly in the UI | PCI CPoC (Principle) |
| Unauthorized payment or CVM capture | Repudiation / Tampering | App attempting to generate cryptograms or capture PIN | `EmvCommands` only constructs read-only discovery commands (`SELECT PPSE`, `SELECT AID`, empty-PDOL `GPO`, `READ RECORD`) | PCI CPoC (Principle) |

## Out of Scope for MVP (Post-MVP Roadmap)

- Hardware attestation (Play Integrity API + server verification).
- Automated static security analysis & secret scanning in GitHub Actions.
- SBOM generation and reproducible signed release builds.
- Local SLM / BYO-LLM network integration behind explicit user opt-in.
