# Project Itachi — Project Specification (`PROJECT_SPEC.md`)

## Product Summary
Project Itachi is a native Android personal intelligence workspace (Kotlin, Jetpack Compose, Material 3) built for a tech creator, YouTuber, and developer. It unifies fast command routing, predictive risk radar, creator video pipeline management, sponsorship tracking, durable memory with superseding corrections, real Google Workspace read/draft connectors, Android Intent controls, scheduled routine briefings, an optional draggable floating bubble overlay, and centralized Guardian emergency-stop safety.

## Core Modules (Master Specification v3.0)
| Module | Implementation | Purpose |
| --- | --- | --- |
| **CORTEX** | `CortexAiEngine.kt`, `FastPathRouter` | Zero-cost fast-path commands + `Firebase.ai` structured JSON (`gemini-4-hydrogen` → `gemini-3.5-flash-lite`) |
| **PREDICT** | `PredictEngine.kt` | Live `StatFs` storage + approval/blocker/invoice/overload Risk Radar |
| **MEMORY** | `ItachiRepository.kt`, `Models.kt` | Per-user Firestore persistence, superseding corrections, offline queue, JSON export/erasure |
| **STUDIO** | `CreatorStudioScreen.kt` | 11-stage YouTube video pipeline, sponsor ledger (expected/invoiced/promised/paid), concept research |
| **NEXUS** | `NexusWorkspaceClient.kt` | Real `AuthorizationClient` OAuth2 REST reads (Gmail, Calendar, Drive, YouTube) |
| **CONTROL** | `ControlActionEngine.kt`, `ControlActionsPanel.kt` | Safe Android Intent launcher + step-by-step workflow runner with stop checks |
| **GUARDIAN** | `GuardianBus.kt`, `FloatingBubbleService.kt` | Emergency stop bus, permission snapshot, overlay disclosure, sensitive app exclusions |
| **BRIEFINGS** | `BriefingScheduler.kt`, `NotificationHelper.kt` | `WorkManager` daily routines (`14:50`, `15:00`, `15:10`), boot reschedule, offline sync worker |
| **OPTICAL** | `OpticalCore.kt`, `ItachiModes.kt` | `ORIGINAL` Aperture default + `THEMED_SHARINGAN` toggle; 8 interface modes |
| **VOICE / SOUND** | `VoiceEngine.kt`, `SoundEngine.kt` | `SpeechRecognizer` + `TextToSpeech`, pronunciation dictionary, EN/HI/Hinglish audition lab, procedural cues |
| **TELEMETRY** | `TelemetryTracker.kt`, `GuardianTelemetryCards.kt` | Exact `p50`/`p95` stage latency metrics, fallback/error counters, INR 0 budget guard |

## Primary User Flows
1. Sign in with Google via Credential Manager → complete onboarding (`OwnerProfile`) → startup readiness overlay.
2. Execute voice/text commands or switch across the 8 interface modes inside **Mission Home**.
3. Inspect Risk Radar alerts, run Daily Schedule Planner, inspect images via Photo Picker Vision Q&A, or trigger Intent launchers.
4. Manage videos, sponsor deals, and untrusted-fenced email analysis in **Creator Studio**.
5. Manage tasks (with approval gates), memories, versioned workflows (with live step verification), offline queue, and audit logs in **Memory & Tasks**.
6. Configure Optical Core theme, Discipline mode, Voice Audition Lab, WorkManager briefings, optional Floating Bubble overlay, Google Workspace OAuth sync, Latency Telemetry, JSON export, and full data erasure in **Control Center**.

## Non-Goals / Explicit Exclusions
- No `AccessibilityService` automation or screen scraping.
- No SMS, Call Log, or broad media/storage permissions.
- No hardcoded API keys or client secrets.
- No fabricated metrics, simulated inbox data, or fake benchmark results.
