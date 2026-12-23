# Project Itachi — Architecture (`ARCHITECTURE.md`)

## Layering Overview (MVVM + Repository)
```
UI (Jetpack Compose / Material 3)
  ├── ItachiApp.kt (Auth gate, Onboarding, Adaptive NavigationBar / NavigationRail, ActivityResult launchers)
  ├── screens/
  │     ├── AuthScreen.kt, OnboardingScreen.kt
  │     ├── MissionHomeScreen.kt
  │     ├── CreatorStudioScreen.kt
  │     ├── MemoryTasksScreen.kt
  │     └── ControlCenterScreen.kt
  └── components/
        ├── OpticalCore.kt, BriefingStartupOverlay.kt
        ├── AdaptiveVisualCards.kt (13 structured card renderers)
        ├── ControlActionsPanel.kt
        └── GuardianTelemetryCards.kt

State Management
  └── MainViewModel.kt (StateFlow<DataState<T>> per collection, transient UI state, Guardian stop wiring)

Domain & Core Engines (Pure Kotlin / Android SDK)
  ├── FastPathRouter.kt, DisciplineEvaluator.kt, PredictEngine.kt
  ├── TelemetryTracker.kt, GuardianBus.kt, ItachiModes.kt
  ├── ControlActionEngine.kt
  └── VoiceEngine.kt, SoundEngine.kt

Data & Integrations
  ├── Models.kt (OwnerProfile, ItachiTask, MemoryNote, CreatorVideo, SponsorDeal, OfflineActionItem, TelemetrySample, ConnectorState, etc.)
  ├── ItachiRepository.kt (Firestore snapshot listeners, CRUD, audit logs, JSON export, account data erasure)
  ├── CortexAiEngine.kt (Firebase AI Logic + App Check + structured JSON schema)
  └── NexusWorkspaceClient.kt (AuthorizationClient + TLS HttpURLConnection REST)

Background & System Surfaces
  ├── service/NotificationHelper.kt
  ├── service/BriefingScheduler.kt (RoutineBriefingWorker, OfflineQueueSyncWorker, BootCompletedReceiver)
  ├── service/FloatingBubbleService.kt (SYSTEM_ALERT_WINDOW + specialUse FGS)
  ├── ItachiTileService.kt (Quick Settings Tile)
  └── ItachiWidgetProvider.kt (Home-Screen Widget)
```

## Firestore Data Layout (Per-User Isolated)
All user records live under `/users/{uid}/...` in database `ai-studio-android-itachi-eda88d93-c4f6-4352-9ec4-20fe227f172b`:
- `ownerProfile/default`
- `tasks/{id}`
- `memories/{id}`
- `videos/{id}`
- `sponsors/{id}`
- `messages/{id}`
- `audits/{id}` (append-only)
- `pronunciations/{id}`
- `workflows/{id}`
- `offlineQueue/{id}`
- `telemetrySamples/{id}` (immutable: `allow update: if false`)
- `connectorStates/{id}`

## Error & Resilience Flow
- **AI Failover:** `gemini-4-hydrogen` (`ThinkingLevel.LOW`) → `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) on timeout/transient error; telemetry recorded per attempt.
- **Emergency Stop:** `GuardianBus.triggerEmergencyStop()` increments `stopEpoch`, sets `emergencyHalted = true`, stops `VoiceEngine`, stops `FloatingBubbleService`, cancels active workflow execution between steps, and short-circuits `WorkManager` workers.
- **Offline Queue:** Pending actions are persisted in `offlineQueue` and scheduled with `NetworkType.CONNECTED` via `OfflineQueueSyncWorker` for owner-reviewed replay.
