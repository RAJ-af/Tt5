# Project Itachi — Morning / Handoff Report (`MORNING_REPORT.md`)

> **Environment Note:** This project was built inside a cloud-based Android build environment (no local PC shutdown applies).

## Completed in This Cycle
- **Google Workspace OAuth Provisioned (`gen-lang-client-0066199481`):** Configured and wired real `AuthorizationClient` OAuth2 flow for Gmail (`gmail.readonly`, `gmail.compose`), Calendar (`calendar.readonly`), Drive (`drive.readonly`), and YouTube (`youtube.readonly`) with honest HTTP error classification (`401`/`403`/`429`/`5xx`).
- **WorkManager Briefings, Boot Reschedule & Offline Queue:** Added `BriefingScheduler.kt`, `NotificationHelper.kt` (3 channels + Stop action), `BootCompletedReceiver`, and `OfflineQueueSyncWorker` wired to Firestore `offlineQueue` (enqueue, replay, delete).
- **Optional User-Consented Floating Bubble Overlay:** Added `FloatingBubbleService.kt` (`SYSTEM_ALERT_WINDOW`, `specialUse` FGS, draggable bubble, non-blocking `FLAG_NOT_FOCUSABLE`, immediate Stop control) gated behind a prominent disclosure dialog in Control Center → Guardian.
- **CONTROL Action Launcher & Workflow Verifier:** Added `ControlActionEngine.kt` and `ControlActionsPanel.kt` with Intent launchers (`Camera`, `YouTube Studio`, `Drive`, `Calendar`, `Gmail`, `Maps`, `Notes`, `Share to Editor`) and live step-by-step workflow verification respecting `GuardianBus`.
- **GUARDIAN Safety Bus & Telemetry:** Added `GuardianBus.kt` emergency stop button across Mission Home, Control Center, and the floating bubble, plus `TelemetryTracker.kt` computing real `p50`/`p95` stage latencies and enforcing the INR 0 budget guard.
- **8 Modes & 13 Adaptive Visual Cards:** Completed `ItachiModes.kt` and expanded `AdaptiveVisualCards.kt` + `CortexAiEngine` schema to all 13 card types (`FACT`, `TIMELINE`, `SPONSOR`, `COMPARISON`, `RISK_ALERT`, `CHECKLIST`, `PORTRAIT`, `PRODUCT`, `CODE`, `MAP_ROUTE`, `METRICS`, `PROGRESS`, `MEDIA`).
- **Firestore Security Rules Deployed:** Added and deployed zero-trust rules for `offlineQueue`, `telemetrySamples` (immutable), and `connectorStates`.
- **All 12 Project Record Docs & Expanded Unit Tests:** Updated/created all Section 26 documents and expanded `ItachiCoreUnitTest.kt` to 8 pure JVM tests.

## Recommended First Steps on Your Physical Phone
1. Install the APK, sign in with Google, and confirm onboarding & `ORIGINAL` Aperture default load cleanly (toggle `THEMED_SHARINGAN` in Control Center if desired).
2. Open **Control Center → Guardian**: grant Notifications to test `WorkManager` briefing alerts, and optionally accept the disclosure dialog to test the draggable Floating Bubble + Stop button.
3. Open **Control Center → Nexus**: authorize Google Workspace OAuth scopes and tap Sync to confirm real Gmail, Calendar, Drive, and YouTube reads.
4. Exercise **Mission Home** mode chips, Photo Picker Vision Q&A, Intent launchers, and **Emergency Stop**, then verify `Latency Telemetry` shows live `p50`/`p95` values.

## Known Items Requiring Future Work
See `KNOWN_ISSUES.md` and `TEST_REPORT.md` for details (`vidIQ`/`GitHub` unconfigured, Gemini Live native audio deferred, `AccessibilityService` excluded from Play-safe APK, `node` absent for `firestore.test.js`).
