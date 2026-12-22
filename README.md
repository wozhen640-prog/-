# RisuPocket

Native Android AI roleplay client built with Kotlin and Jetpack Compose.

## v0.3.0 development baseline
- Group mode A: every enabled member receives one independent generation request per player turn.
- Members are processed in configured order; later members receive earlier replies from the same round.
- DeepSeek-compatible chat completions endpoint.
- Multi-file import entry point for basic JSON, PNG character metadata and CHARX archives containing JSON.
- Basic literal-key lorebook activation.

## Build
Requires JDK 17 and Android SDK platform 35. The GitHub Actions workflow attempts to build a debug APK on pushes to main.

Expected output: `app/build/outputs/apk/debug/app-debug.apk`.

## Known limitations
This is an early development baseline and has not yet been build-verified. PNG zTXt compressed metadata is not implemented. Character-card format compatibility is partial. Advanced RisuAI lorebook features (regex, recursive scanning, insertion strategies and selective triggers), persistent storage, streaming output, retry/cancel, global lorebook UI and full group-member management are not implemented yet. The API key is kept in memory only; never commit secrets to this repository.
