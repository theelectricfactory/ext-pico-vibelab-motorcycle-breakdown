# Motorcycle Breakdown

## Overview

Motorcycle Breakdown is an educational mixed-reality experience for PICO headsets. In the user's own
room, a motorcycle explodes into 25 parts grouped into five systems; the user brings each part up
close to read what it does and what it is made of, answers a short quiz, and puts the part back in
the bike. The whole bike can also be turned, resized and shown exploded or assembled. The interface
is available in English and Chinese.

## Tech Stack

### Platform

- **PICO OS 6**
- **App type:** full-space Stage app (`StageStyle.Mixed`): virtual content over the passthrough
  view of the user's room, with an optional virtual backdrop that hides the room.
- **UI:** 2D panels as SpatialUI attachment panels placed in the 3D scene (parts list and settings,
  part information and quiz, instructions, completion), plus 3D models, ECS entities and audio.

### Language and SDK

- **Kotlin** 2.0.0
- **Jetpack Compose**, through PICO SpatialUI (Compose compiler plugin for Kotlin 2.0.0)
- **PICO Spatial SDK** 6.2.8 (BOM `com.pico.spatial:bom:6.2.8`), modules:
  - `com.pico.spatial.core:core`: ECS entities, components and systems, glTF model loading,
    textures and materials, image-based and point lights, and colliders.
  - `com.pico.spatial.ui:platform`: launch activity, Stage navigation, controller haptics and
    physical length conversion between dp and meters.
  - `com.pico.spatial.ui:foundation`: app entry point and default Stage, `SpatialView` and its attachment panels,
    spatial tap, drag and scale gestures, hover effects and controller haptic feedback.
  - `com.pico.spatial.ui:design`: `PicoTheme`, text and icon components.

### Build

| | |
|---|---|
| Gradle | 8.13 (wrapper included) |
| Android Gradle Plugin | 8.11.2 |
| Java | 11 (source and target compatibility) |
| compileSdk / minSdk / targetSdk | 35 / 35 / 35 |
| ABI | `arm64-v8a` |

### Content creation tools

- ElevenLabs
- Tripo AI
- Figma Make
- Weavy
- Blender
- OpenAI

## AI Model

Claude Opus 5.5 (Anthropic)

## Requirements and Setup

- PICO Spatial SDK 6.2 installed
- JDK 17 or newer, to run the Android Gradle Plugin 8.x (the code itself targets Java 11)
- Android SDK with API level 35
- A PICO headset running PICO OS 6, or the PICO emulator
- Recommended: the PICO CLI (`npm install -g @picoxr/pico-cli`), to run the PICO emulator and install
  the app on a headset or emulator

Create a `local.properties` file in the project root that points to your Android SDK:

```properties
sdk.dir=/path/to/Android/sdk
```

## Build

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. A release build needs its own
signing configuration.

## Project Structure

```
app/src/main/
├── AndroidManifest.xml     Stage declaration (id and Mixed style)
├── assets/                 the motorcycle and title models, the backdrop's reflection map,
│                           the music loop and the parts' copy in English and Chinese
├── java/…/vibelab/
│   ├── platform/           application and launch activity
│   ├── theme/              PicoTheme setup and fonts
│   └── content/            the Stage: panels, 3D scene, gestures, ECS systems and audio
└── res/                    icons, fonts, sound effects, strings, launcher icon and themes
```
