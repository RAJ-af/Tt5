# Project Itachi — Known Issues & Environment Limitations (`KNOWN_ISSUES.md`)

1. **No Emulator / Physical Device in Cloud Build Container:** UI interactions, gesture ergonomics for `FloatingBubbleService`, microphone/TTS audio quality, cold-start duration, frame pacing, and battery usage could not be measured here and require testing on a physical Android device.
2. **Firestore Rules Local Emulator Skipped:** `node` is not installed on PATH in this environment, so automated execution of `firestore.test.js` requires a Node-enabled CI runner or local workstation.
3. **Live Workspace OAuth Consent Requires Signed Device Session:** Scopes (`gmail.readonly`, `gmail.compose`, `calendar.readonly`, `drive.readonly`, `youtube.readonly`) are provisioned on GCP project `gen-lang-client-0066199481`, but real user consent prompts and REST responses must be confirmed on device after signing in.
4. **Gmail Draft Send/Compose UI & YouTube Analytics:** Provisioned `gmail.compose` is ready for future approval-gated draft creation UI; `youtube.readonly` retrieves channel metadata and statistics only (CTR/retention require YouTube Analytics API).
5. **Gemini Live Native Audio Pending:** Current voice loop uses Android `SpeechRecognizer` + `TextToSpeech` fallback rather than bidirectional native-audio streaming.
6. **Unconfigured External Connectors:** `vidIQ` and `GitHub` have no provisioned credentials and remain honestly marked unavailable/unconfigured.
7. **Accessibility Automation Excluded:** Single APK without product flavors omits `AccessibilityService` screen-reading/automation for Play compliance and privacy safety.
8. **Deprecated Clipboard API Notice (Non-Blocking):** `CODE` card copy button may surface a Compose deprecation note if using `LocalClipboardManager`; harmless for current compile target and easily migrated to `LocalClipboard` in a future cleanup.
