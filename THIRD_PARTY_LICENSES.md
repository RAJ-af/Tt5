# Project Itachi — Third-Party Licenses (`THIRD_PARTY_LICENSES.md`)

Key dependencies declared in `gradle/libs.versions.toml` and `app/build.gradle.kts`:

| Library / Asset | License | Purpose |
| --- | --- | --- |
| **AndroidX Core, Lifecycle, Activity Compose, Compose BOM, Material 3, Material Icons** | Apache License 2.0 | UI framework, edge-to-edge, state management |
| **AndroidX Room (`room-runtime`, `room-ktx`)** | Apache License 2.0 | Configured Android persistence dependency |
| **AndroidX WorkManager (`work-runtime-ktx`)** | Apache License 2.0 | Scheduled daily briefings & network-constrained offline sync |
| **Kotlin & Kotlinx Coroutines** | Apache License 2.0 | Language runtime and asynchronous flows |
| **Firebase BOM (`firebase-ai`, `firebase-firestore`, `firebase-auth`, `firebase-appcheck`)** | Apache License 2.0 | AI inference, cloud database, authentication, App Check |
| **Jetpack Credential Manager & Google ID (`credentials`, `googleid`)** | Apache License 2.0 | Native Google Sign-In flow |
| **Google Play Services Auth (`play-services-auth`)** | Google Android SDK / Play Services Terms | `AuthorizationClient` OAuth2 token requests |
| **OkHttp / Retrofit / Moshi** | Apache License 2.0 | Networking / JSON serialization libraries |
| **JUnit 4 / Robolectric / AndroidX Test** | EPL 1.0 / MIT / Apache 2.0 | Local JVM unit & test dependencies |
| **Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)** | SIL Open Font License 1.1 | Locally bundled UI typography (`app/src/main/res/font/`) |

All Optical Core graphics (`OpticalCore.kt`) and synthesized audio cues (`SoundEngine.kt`) are original procedural code authored in this project with no external trademarked bitmap or audio assets.
