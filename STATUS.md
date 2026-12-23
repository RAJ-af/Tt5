# Project Itachi — Android Status Record

## Build Posture
- **Package ID:** `com.aistudio.itachi.vktrmx` (namespace `com.example`)
- **App Name:** `Itachi`
- **Distribution Profile:** Single APK build (no product flavors). Excludes `AccessibilityService` automation, SMS/Call Log, and broad storage permissions. Includes optional, user-consented `SYSTEM_ALERT_WINDOW` floating bubble overlay (`FloatingBubbleService`, foreground service `specialUse`) with prominent disclosure and immediate Stop control.
- **Additional Spending Limit:** INR 0 (enforced in `OwnerProfile.spendingLimitInr` and `TelemetryCalculator.isBudgetBlocked`; Firebase AI Logic uses App Check attestation with no hardcoded API keys).
- **Provisioned Firebase Project:** `gen-lang-client-0066199481` (Firestore DB `ai-studio-android-itachi-eda88d93-c4f6-4352-9ec4-20fe227f172b`).
- **Google Workspace OAuth Provisioned:** `gmail.readonly`, `gmail.compose`, `calendar.readonly`, `drive.readonly`, `youtube.readonly`.

## Implemented Components
- **CORTEX (`CortexAiEngine.kt` + `FastPathRouter`):** Deterministic zero-cost fast-path router plus Firebase AI Logic (`gemini-4-hydrogen` `ThinkingLevel.LOW` primary → `gemini-3.5-flash-lite` `ThinkingLevel.MINIMAL` fallback). Structured JSON outputs for all 13 adaptive card types, realistic daily schedule planner (`TIMELINE`), multimodal Photo Picker Vision Q&A (`analyzeImage`), video concept research, sponsor thread analysis (untrusted-data fenced), and manual decision import.
- **PREDICT (`PredictEngine.kt`):** Deterministic Risk Radar inspecting live Android `StatFs` storage (critical <3 GB, warning <8 GB), approval bottlenecks, explicit video blockers, overdue/unconfirmed sponsor deals, packaging checks, and urgent task overload with one-tap `Fix` task creation.
- **MEMORY & OPERATIONS (`ItachiRepository.kt` + `Models.kt`):** Per-user isolated Cloud Firestore (`ownerProfile`, `tasks`, `memories`, `videos`, `sponsors`, `messages`, `audits`, `pronunciations`, `workflows`, `offlineQueue`, `telemetrySamples`, `connectorStates`), Credential Manager Google Sign-In (`GetSignInWithGoogleOption`), task state machine with approval gates & correlation IDs, immutable audit & telemetry records, offline queue with enqueue/replay/delete, JSON export, and full data erasure.
- **NEXUS (`NexusWorkspaceClient.kt`):** Real Play Services `AuthorizationClient` OAuth2 flow + TLS `HttpURLConnection` REST readers for Gmail sponsor threads, Calendar upcoming events, Drive recent assets, and YouTube channel summary. Explicit HTTP error classification (`UNAUTHENTICATED`, `DENIED`, `QUOTA`, `TRANSIENT`, `UNAVAILABLE`) with zero mock fallback rows.
- **CONTROL (`ControlActionEngine.kt` + `ControlActionsPanel.kt`):** Intent/deep-link launcher (`Camera`, `YouTube Studio`, `Google Drive`, `Calendar`, `Gmail`, `Maps`, `Notes`, `Share to Editor`) plus step-by-step workflow runner with `GuardianBus` stop checks and completion verification.
- **GUARDIAN (`GuardianBus.kt` + `FloatingBubbleService.kt`):** Centralized emergency stop bus halting voice, bubble overlay, active workflow execution, and WorkManager jobs; live runtime permission snapshot (Mic, Notifications, Overlay); sensitive app category exclusions; prominent disclosure dialog before enabling `SYSTEM_ALERT_WINDOW`.
- **ROUTINE BRIEFINGS & OFFLINE SYNC (`BriefingScheduler.kt` + `NotificationHelper.kt`):** `WorkManager` scheduling for daily prep (`14:50`), mission brief (`15:00`), and focus check (`15:10`), `BootCompletedReceiver`, network-constrained `OfflineQueueSyncWorker`, and actionable notification channels (`CHANNEL_BRIEFINGS`, `CHANNEL_OVERLAY`, `CHANNEL_GUARDIAN`).
- **OPTICAL CORE (`OpticalCore.kt`):** Procedural Compose `Canvas` defaulting to `ORIGINAL` Aperture with optional `THEMED_SHARINGAN` toggle (3-tomoe → 3-bladed Mangekyo when reasoning/executing), respecting reduced motion.
- **8 MODES & 13 VISUAL CARDS (`ItachiModes.kt` + `AdaptiveVisualCards.kt`):** Switchable `MISSION`, `STUDIO`, `SPONSOR`, `FOCUS`, `DEV`, `RESEARCH`, `GUARDIAN`, `CALM` modes and structured renderers for `FACT`, `TIMELINE`, `SPONSOR`, `COMPARISON`, `RISK_ALERT`, `CHECKLIST`, `PORTRAIT`, `PRODUCT`, `CODE` (monospace + Copy), `MAP_ROUTE` (Open Maps Intent), `METRICS`, `PROGRESS`, and `MEDIA`.
- **TELEMETRY (`TelemetryTracker.kt` + `GuardianTelemetryCards.kt`):** Real `p50`/`p95` latency aggregation per pipeline stage with fallback/error counters and INR 0 budget guard indicator.
- **VOICE, SOUND & SURFACES (`VoiceEngine.kt`, `SoundEngine.kt`, `ItachiTileService.kt`, `ItachiWidgetProvider.kt`):** `SpeechRecognizer` + `TextToSpeech` fallback, pronunciation dictionary, Voice Audition Lab (EN/HI/Hinglish), synthesized procedural acoustic cues, Quick Settings tile, and Home-Screen Widget.

## Pending / Blocked / Requires Authorization
- **External Unconfigured Connectors:** `vidIQ` and `GitHub` remain honestly marked unavailable/unconfigured without dedicated credentials.
- **YouTube Analytics Scope:** Live channel metadata (`youtube.readonly`) is wired; CTR/retention metrics require separate YouTube Analytics API approval.
- **Gemini Live Native Audio:** Bidirectional native-audio streaming is not integrated; current build runs `SpeechRecognizer` + `TextToSpeech` fallback.
- **AccessibilityService Automation:** Excluded from the single Play-safe APK build.
- **Firestore Rules Emulator Test:** `node` is not installed on PATH in this cloud build container, so `firestore.test.js` cannot execute locally here.
- **Physical Device Verification:** Frame pacing, battery drain, cold start, microphone/TTS audio quality, live OAuth consent prompts, WorkManager timing, and floating bubble gesture ergonomics require physical Android device testing.
