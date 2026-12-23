# Project Itachi — Roadmap

## Delivered in Current Build (`com.aistudio.itachi.vktrmx`)
- **Core Intelligence & Cloud:** Google Sign-In (Credential Manager), per-user Cloud Firestore isolation (`ai-studio-android-itachi-eda88d93-c4f6-4352-9ec4-20fe227f172b`), Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite` failover) with App Check, `FastPathRouter`, `DisciplineEvaluator`, and `PredictEngine` Risk Radar (`StatFs` live storage).
- **Google Workspace OAuth (`NEXUS`):** Play Services `AuthorizationClient` + real REST readers for Gmail sponsor threads, Calendar upcoming events, Drive recent assets, and YouTube channel summary with explicit error classification.
- **Background & Overlay Services:** `WorkManager` daily briefings (`14:50` / `15:00` / `15:10`), `BootCompletedReceiver`, network-constrained `OfflineQueueSyncWorker`, actionable notification channels, and optional user-consented `FloatingBubbleService` (`SYSTEM_ALERT_WINDOW`, `specialUse` FGS, Stop control).
- **Control & Safety (`CONTROL` + `GUARDIAN`):** Intent/deep-link launcher, step-by-step workflow runner with stop checks, centralized `GuardianBus` emergency stop, permission snapshot, and sensitive app exclusions.
- **Interface & Telemetry:** All 8 interface modes (`MISSION`, `STUDIO`, `SPONSOR`, `FOCUS`, `DEV`, `RESEARCH`, `GUARDIAN`, `CALM`), all 13 adaptive visual cards, `ORIGINAL` Aperture default with optional `THEMED_SHARINGAN` toggle, real `p50`/`p95` latency telemetry, Voice Audition Lab, Quick Settings Tile, and Home-Screen Widget.
- **Documentation & Tests:** All 12 Master Spec Section 26 docs and expanded JVM unit tests in `ItachiCoreUnitTest.kt`.

## Next Milestones (External Dependencies / Device Testing)
1. **Physical Device Validation:** Run full AT-01 to AT-19 checks on real Android hardware (OAuth consent round-trip, `SYSTEM_ALERT_WINDOW` drag/stop, WorkManager timing, cold start, frame pacing, EN/HI/Hinglish voice latency).
2. **YouTube Analytics & Gmail Draft Creation UI:** Add explicit approval-gated Gmail draft composition UI (using provisioned `gmail.compose` scope) and YouTube Analytics API integration for CTR/retention once approved.
3. **Gemini Live Native Audio:** Upgrade from `SpeechRecognizer` + `TextToSpeech` fallback to bidirectional native-audio streaming.
4. **Additional External Connectors:** Connect `GitHub` and `vidIQ` only after authorized credentials are supplied via Secrets/OAuth.
5. **CI Firestore Rules Test:** Execute `firestore.test.js` in a Node.js-enabled CI environment against the Firestore emulator.
