# Security Policy (OpenSec)

## Scope & Intent

`ai-tap-to-phone-nfc-demo` is an **educational proof of concept** demonstrating NFC/EMV inspection concepts, a **Redaction-First AI boundary**, and mobile security posture checks inspired by **OWASP MASVS v2** and **PCI CPoC** principles.

This project is **not** a production SoftPOS kernel, does **not** process payments, does **not** capture PIN/CVM data, and holds **no** EMV or PCI certification.

## Non-Negotiable Data Handling Rules

1. **Zero Persistence (`MASVS-STORAGE`):** APDU commands, responses, and parsed TLV structures exist solely in volatile memory during the session and are cleared via the in-app **Clear RAM** control or when the process terminates.
2. **Android Backup Disabled:** `android:allowBackup="false"` prevents OS cloud backups of app state.
3. **Zero Sensitive Logging:** Raw card data, PAN, Track 1/2, or unredacted APDU responses must never be written to `Logcat`, crash reporters, or files.
4. **Redaction-First AI Boundary (`MASVS-PRIVACY`):** `:core-ai` depends only on `RedactedSessionTrace` from `:core-security`. Raw `EmvSessionResult` instances cannot be passed to any `AiExplainerProvider`.
5. **Screen Capture Protection (`MASVS-PLATFORM`):** `MainActivity` enables `WindowManager.LayoutParams.FLAG_SECURE` by default to prevent screenshots and screen recording of traces.
6. **Zero Hardcoded Secrets:** The MVP ships with `OfflineRuleExplainer` (zero network egress, zero API keys). Any future LLM adapter must use user-supplied credentials or local inference endpoints.

## Known Non-Production Limitations

- No hardware-backed attestation (e.g., Play Integrity / StrongBox key attestation).
- No TEE / white-box cryptography or encrypted PIN entry.
- No acquiring backend or EMV L2/L3 kernel certification.
- Live NFC reads are strictly read-only metadata queries (`SELECT PPSE`, `SELECT AID`, empty-PDOL `GPO`, optional single `READ RECORD`).

## Reporting a Vulnerability

If you spot a bug in the BER-TLV parser, redaction pipeline, or Android manifest hardening, please open a GitHub issue (without posting real card data or sensitive APDU dumps) or contact the maintainer directly.
