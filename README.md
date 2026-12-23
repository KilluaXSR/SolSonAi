# SolSon AI

SolSon AI is a local-first Android AI assistant project for running language models on-device. The Android project uses Kotlin, Jetpack Compose and a native inference module based on llama.cpp. The repository also contains a web project at the root; the native Android source is in `android/`.

## Android project

- Local model management and on-device LLM inference architecture
- Chat, local conversation storage and memory modules
- Media, settings, localization and optional web-search modules
- Modular Kotlin and native inference layers

The presence of a module does not guarantee that every feature is complete or supported on every device. Local inference requires compatible model files and sufficient available RAM. Optional web search requires a network connection; local inference is a separate workflow.

## Android requirements

- Android 10 (API 29) or later
- ARM64 (arm64-v8a)
- Model files supplied separately; check compatibility and memory requirements before loading
- Android SDK 35 and NDK 27.2.12479018 for the source project

## Source layout

- `android/app` — Android application
- `android/core-*` — shared model, UI, database, settings and localization modules
- `android/inference-api` and `android/inference-native` — inference interfaces and native implementation
- `android/feature-*` — chat, model management, memory, media, settings and web search

## Building

Open the `android` directory in Android Studio, install the required Android SDK and NDK, and sync Gradle. From the Android directory, the Gradle wrapper can be used to build the debug variant:

```sh
./gradlew :app:assembleDebug
```

Check the native inference module's build configuration and upstream dependency requirements before building. Debug builds are intended for testing.

## Project status

This is an experimental project. Model compatibility, memory usage and performance depend on the device and model. Media attachment support should not be taken as a guarantee of image or video understanding. Test on your own device and review the current source before relying on a feature.

## Privacy

The project aims to keep core inference and chat data on the device. Optional network features and any model downloads require connectivity. Review the implementation and settings for the behavior of each feature.

## Keywords

Android local AI assistant, offline LLM, on-device inference, llama.cpp, GGUF, Kotlin, Jetpack Compose, private AI chat.
