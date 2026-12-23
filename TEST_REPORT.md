# Project Itachi — Test Report & Acceptance Matrix (`TEST_REPORT.md`)

## Automated Verification Environment
- **Cloud Build Environment:** Linux container without Android Emulator or `adb`.
- **`node` Runtime:** Not installed on PATH (`firestore.test.js` cannot execute locally in this container).
- **Build & Unit Test Commands:** Executed via `compile_applet` and `./gradlew :app:testDebugUnitTest` (see final verified totals below).

## Unit Test Suite (`app/src/test/java/com/example/ItachiCoreUnitTest.kt`)
Covers pure JVM logic without mocking device sensors or cloud APIs:
1. `fastPathRouter_classifiesPresenceCoreTaskAndSummary`
2. `fastPathRouter_detectsDeepReasoningPrompts`
3. `disciplineEvaluator_respectsProtectionAndOverrides`
4. `predictEngine_detectsCriticalAndWarningRisksInPriorityOrder`
5. `telemetryCalculator_computesPercentilesStageSummariesAndBudgetGuard`
6. `guardianBus_emergencyStopIncrementsEpochAndClearsCleanly`
7. `nexusWorkspaceClient_classifiesHttpErrorKindsHonesty`
8. `briefingScheduler_minutesUntilStaysWithinDailyRange`

## Master Specification Acceptance Matrix (AT-01 through AT-19)
Status legend:
- **Verified (Unit/Build):** Compiled and verified by JVM unit test or static rule deployment.
- **Implemented (Device Pending):** Code fully wired; runtime UI/sensor/OAuth/timing check requires physical Android hardware.
- **Requires Auth / Excluded:** Needs unprovisioned third-party credentials or intentionally excluded from single Play-safe APK.

| ID | Acceptance Criterion | Implementation | Status |
| --- | --- | --- | --- |
| **AT-01** | Google Sign-In gate & per-user Firestore isolation | Credential Manager + `ItachiRepository` + deployed `firestore.rules` | Implemented (Device Pending; `node` absent for `firestore.test.js`) |
| **AT-02** | Onboarding saves `OwnerProfile` & INR 0 cap | `OnboardingScreen.kt` + `MainViewModel.completeOnboarding` | Implemented (Device Pending) |
| **AT-03** | Zero-cost deterministic fast-path command routing | `FastPathRouter` | Verified (Unit/Build) |
| **AT-04** | Primary/fallback Gemini AI failover (`hydrogen` → `flash-lite`) | `CortexAiEngine.kt` with App Check | Implemented (Device Pending) |
| **AT-05** | Adaptive visual cards (all 13 card types) | `AdaptiveVisualCards.kt` + JSON schema enum | Implemented (Device Pending) |
| **AT-06** | Optical Core default (`ORIGINAL`) & `THEMED_SHARINGAN` toggle | `OpticalCore.kt` procedural Compose `Canvas` | Implemented (Device Pending) |
| **AT-07** | 8 switchable interface modes | `ItachiModes.kt` + `MissionHomeScreen.kt` | Implemented (Device Pending) |
| **AT-08** | PREDICT Risk Radar & live `StatFs` storage alerts | `PredictEngine.kt` | Verified (Unit/Build) |
| **AT-09** | Zero-permission Photo Picker multimodal Vision Q&A | `PickVisualMedia` + `CortexAiEngine.analyzeImage` | Implemented (Device Pending) |
| **AT-10** | Discipline guardrails (quiet, recording, break, research, unsaved) | `DisciplineEvaluator` | Verified (Unit/Build) |
| **AT-11** | Creator video pipeline (11 stages) & sponsor ledger separation | `CreatorStudioScreen.kt` + `Models.kt` | Implemented (Device Pending) |
| **AT-12** | Untrusted-data fencing for pasted sponsor threads/notes | `CortexAiEngine.kt` | Implemented (Device Pending) |
| **AT-13** | Voice EN/HI/Hinglish audition lab & pronunciation dictionary | `VoiceEngine.kt` + `ControlCenterScreen.kt` | Implemented (Device Pending) |
| **AT-14** | Google Workspace OAuth (`Gmail`, `Calendar`, `Drive`, `YouTube`) | `NexusWorkspaceClient.kt` + `AuthorizationClient` | Verified error taxonomy (Unit/Build); live OAuth consent Device Pending |
| **AT-15** | `CONTROL` Intent launcher & step-verified workflow runner | `ControlActionEngine.kt` + `ControlActionsPanel.kt` | Implemented (Device Pending) |
| **AT-16** | `GUARDIAN` emergency stop across voice, bubble, workflows, workers | `GuardianBus.kt` | Verified (Unit/Build); cross-surface stop Device Pending |
| **AT-17** | Optional user-consented floating bubble overlay (`SYSTEM_ALERT_WINDOW`) | `FloatingBubbleService.kt` + disclosure dialog | Implemented (Device Pending) |
| **AT-18** | `WorkManager` routine briefings, boot receiver & offline queue | `BriefingScheduler.kt` + `NotificationHelper.kt` | Verified schedule math (Unit/Build); OS delivery Device Pending |
| **AT-19** | Latency telemetry (`p50`/`p95`), INR 0 guard, export & erasure | `TelemetryTracker.kt` + `ItachiRepository.deleteAllUserData` | Verified math (Unit/Build); live Firestore round-trip Device Pending |
| **AT-EX** | `AccessibilityService` automation / `vidIQ` / `GitHub` / Gemini Live | Intentionally excluded or uncredentialed | Requires Auth / Excluded |
