# Project Itachi — Integrations (`INTEGRATIONS.md`)

## Provisioned & Active Integrations
| Integration | Auth / Transport | Scopes / Config | Status |
| --- | --- | --- | --- |
| **Firebase AI Logic (`Firebase.ai`)** | Firebase App Check attestation (no API key) | Primary `gemini-4-hydrogen` (`LOW`), fallback `gemini-3.5-flash-lite` (`MINIMAL`) | Implemented |
| **Firebase Auth (Google Sign-In)** | Jetpack Credential Manager (`GetSignInWithGoogleOption`) | Project `gen-lang-client-0066199481` (no anonymous auth) | Implemented |
| **Cloud Firestore** | Authenticated per-user rules | DB `ai-studio-android-itachi-eda88d93-c4f6-4352-9ec4-20fe227f172b`, deployed `firestore.rules` | Implemented & rules deployed |
| **Gmail (`NEXUS`)** | Play Services `AuthorizationClient` + TLS REST | `gmail.readonly`, `gmail.compose` (send always approval-gated) | Implemented (read/sync); live device OAuth pending |
| **Google Calendar (`NEXUS`)** | Play Services `AuthorizationClient` + TLS REST | `calendar.readonly` | Implemented; live device OAuth pending |
| **Google Drive (`NEXUS`)** | Play Services `AuthorizationClient` + TLS REST | `drive.readonly` | Implemented; live device OAuth pending |
| **YouTube Data API (`NEXUS`)** | Play Services `AuthorizationClient` + TLS REST | `youtube.readonly` (channel metadata/stats only) | Implemented; live device OAuth pending |
| **Android Intents (`CONTROL`)** | Package `<queries>` + standard `Intent` | Camera, YouTube Studio, Drive, Calendar, Gmail, Maps, Notes, Share | Implemented |
| **Android Photo Picker** | `ActivityResultContracts.PickVisualMedia` | Zero-permission image selection for multimodal Vision Q&A | Implemented |
| **WorkManager** | `RoutineBriefingWorker`, `OfflineQueueSyncWorker` | Daily schedule slots + `NetworkType.CONNECTED` sync + `BootCompletedReceiver` | Implemented |
| **Voice & Sound** | `SpeechRecognizer`, `TextToSpeech`, procedural audio | Runtime `RECORD_AUDIO`, fallback voice engine | Implemented |

## Error Classification (`NexusWorkspaceClient.classifyHttpError`)
All Workspace REST calls classify failures honestly with zero mock fallback data:
- `401` → `UNAUTHENTICATED` (re-authorize in Control Center)
- `403` → `DENIED` (check OAuth consent scope / API enablement)
- `429` → `QUOTA` (rate limit / protect INR 0 budget)
- `500/502/503/504` → `TRANSIENT` (safe to retry)
- Other codes → `UNAVAILABLE`

## Unconfigured / Deferred Integrations
- **vidIQ:** No authorized credentials or MCP endpoint configured (marked unavailable).
- **GitHub:** No OAuth token or API credentials configured (marked unconfigured).
- **YouTube Analytics API (CTR / Retention):** Requires additional scope approval beyond `youtube.readonly`.
- **Gemini Live Native Audio:** Bidirectional audio streaming not yet wired; using `SpeechRecognizer` + `TextToSpeech` fallback.
