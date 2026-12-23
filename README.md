# SolSon AI

> **Version notice:** The Android source code in this repository corresponds to **SolSon AI 1.0.0**. It is an earlier codebase and does **not** represent the current application release.

## Current application: SolSon AI 1.2.0

SolSon AI has since progressed through two version increments, from **1.0.0** to **1.2.0**. The current application is newer and more advanced than the code preserved in this repository, with further development beyond this original implementation.

**For the current application and its corresponding source, start here:**

- **[SolSon AI 1.2.0 — current project repository](https://github.com/KilluaXSR/SolSon_1.2.0)**

Use this repository when you specifically need to inspect the earlier **1.0.0** implementation or its project history. Do not use it as the source of truth for the architecture, feature set, or implementation status of version 1.2.0.

---

## About the original 1.0.0 codebase

SolSon AI is a local-first Android AI assistant project designed around running language models on-device. This earlier Android project uses Kotlin, Jetpack Compose and a native inference module based on llama.cpp. The repository also contains a web project at the root; the native Android source is in `android/`.

### Android project

- Local model management and on-device LLM inference architecture
- Chat, local conversation storage and memory modules
- Media, settings, localization and optional web-search modules
- Modular Kotlin and native inference layers

The presence of a module does not guarantee that every feature is complete or supported on every device. Local inference requires compatible model files and sufficient available RAM. Optional web search requires a network connection; local inference is a separate workflow.

## Android requirements for this source

- Android 10 (API 29) or later
- ARM64 (arm64-v8a)
- Model files supplied separately; check compatibility and memory requirements before loading
- Android SDK 35 and NDK 27.2.12479018 for this source project

## Source layout

- `android/app` — Android application
- `android/core-*` — shared model, UI, database, settings and localization modules
- `android/inference-api` and `android/inference-native` — inference interfaces and native implementation
- `android/feature-*` — chat, model management, memory, media, settings and web search

## Building this 1.0.0 source

Open the `android` directory in Android Studio, install the required Android SDK and NDK, and sync Gradle. From the Android directory, the Gradle wrapper can be used to build the debug variant:

```sh
./gradlew :app:assembleDebug
```

Check the native inference module's build configuration and upstream dependency requirements before building. Debug builds are intended for testing.

## Version and status clarification

- **This repository:** historical Android source for SolSon AI **1.0.0**.
- **Current application:** SolSon AI **1.2.0**, maintained in the [current project repository](https://github.com/KilluaXSR/SolSon_1.2.0).
- The 1.2.0 application has moved beyond this earlier codebase. Features, architecture and compatibility must be checked against the 1.2.0 repository rather than inferred from this 1.0.0 source.

## Privacy direction

The project aims to keep core inference and chat data on the device. Optional network features and model downloads require connectivity. Review the implementation and settings for the behavior of each feature.

## Keywords

Android local AI assistant, offline LLM, on-device inference, llama.cpp, GGUF, Kotlin, Jetpack Compose, private AI chat.
