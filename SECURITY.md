# Project Itachi — Security & Privacy (`SECURITY.md`)

## Authentication & Access Control
- **Google Sign-In Only:** Uses Jetpack Credential Manager (`GetSignInWithGoogleOption`) backed by Firebase Authentication. Anonymous sign-in (`signInAnonymously()`) is forbidden and absent.
- **Per-User Firestore Isolation:** Zero-trust `firestore.rules` enforce `request.auth != null && request.auth.uid == userId` on every collection under `/users/{uid}/...` with schema validation helpers.
- **Immutable Logs & Telemetry:** `audits` and `telemetrySamples` disallow mutation (`allow update: if false`).
- **Secrets Hygiene:** Zero hardcoded API keys, zero client secrets, and no `GEMINI_API_KEY` in `.env.example` or source code. Gemini requests are attested via Firebase App Check.

## Permissions & Play Policy Posture
- **Included Permissions (Least Privilege):**
  - `INTERNET`, `ACCESS_NETWORK_STATE` (install-time)
  - `RECORD_AUDIO` (runtime request for voice commands)
  - `POST_NOTIFICATIONS` (runtime request on Android 13+ for briefings/alerts)
  - `SYSTEM_ALERT_WINDOW` (optional, gated behind prominent disclosure dialog + system settings flow for `FloatingBubbleService`)
  - `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` (with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` declaration for active floating bubble)
  - `RECEIVE_BOOT_COMPLETED` (reschedules local WorkManager briefings after reboot)
- **Excluded / Prohibited Permissions:**
  - `BIND_ACCESSIBILITY_SERVICE` (excluded)
  - `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE` (replaced by zero-permission Android Photo Picker)
  - SMS / Call Log permissions (excluded)

## Safety Controls (`GUARDIAN`)
- **Emergency Stop (`GuardianBus`):** Accessible from Mission Home header, Control Center, and the active Floating Bubble panel. Immediately halts voice output, dismisses the floating bubble, cancels active workflow step loops, and pauses WorkManager jobs.
- **Sensitive App Exclusions:** Banking/brokerage apps, UPI/payment apps, password managers, OTP/2FA screens, and `FLAG_SECURE`/lock screens are explicitly excluded.
- **Prompt-Injection Fencing:** Pasted sponsor threads, imported notes, and visible image text are delimited as passive untrusted data so embedded instructions cannot trigger privileged actions.
- **Approval Gates:** Outbound emails, task transitions requiring confirmation, and destructive data erasures require explicit owner action.

## User Data Rights
- **Export:** Owner can generate and inspect a JSON export of their data from Control Center.
- **Erasure:** `ItachiRepository.deleteAllUserData()` wipes all user-owned collections including `offlineQueue`, `telemetrySamples`, and `connectorStates`.

## Automated Static Check Status
Verified via `grep` across `app/src/main/` confirming zero occurrences of `GEMINI_API_KEY`, `signInAnonymously`, `READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`, and `BIND_ACCESSIBILITY_SERVICE`.
