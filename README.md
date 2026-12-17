# Motorcycle Breakdown

## Overview

Motorcycle Breakdown is an educational mixed-reality experience for PICO headsets. In the user's own
room, a motorcycle explodes into 25 parts grouped into five systems; the user brings each part up
close to read what it does and what it is made of, answers a short quiz, and puts the part back in
the bike. The whole bike can also be turned, resized and shown exploded or assembled. The interface
is available in English and Chinese.

Motorcycle Breakdown is made to be published on **PICO VibeLab**.

### Features

- **25 parts in five systems:** body, frame and suspension, engine and drive, wheels and brakes,
  controls and lights. A progress counter shows how many parts have been explored.
- **Pick a part** from the parts panel or by tapping it on the bike. It floats up close and spins
  while the info panel shows what it does, what it is made of, a fact about it and a two-option quiz.
- **Hands-on parts:** grab the part to move it, scale it with both controllers, and send it back by
  dropping it on its gold outline in the bike.
- **The whole bike:** show it exploded or assembled, turn it by holding and sweeping sideways, and
  scale it with both controllers.
- **Controllers only, everything on the trigger:** a tap selects, holding grabs and moves, holding
  with both controllers scales.
- **Virtual backdrop:** an optional studio-style surrounding that hides the room; the metal parts
  then reflect it.
- **Step-by-step instructions** that open on their own the first time, and again from the settings.
- **Settings:** language (English or Chinese, following the device until one is picked), music,
  sound effects, backdrop and instructions.
- **Quit** stays in view below the parts panel, and asks for a second tap before closing the app.
- **An ending** once every part has been explored, with a way to start over.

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
| Android Gradle Plugin | 8.13.2 |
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

- JDK 17 or newer, to run the Android Gradle Plugin 8.13 (the code itself targets Java 11)
- Android SDK with API level 35
- A PICO headset running PICO OS 6, or the PICO emulator
- Recommended: the PICO CLI (`npm install -g @picoxr/pico-cli`), to run the PICO emulator and install
  the app on a headset or emulator

Create a `local.properties` file in the project root that points to your Android SDK:

```properties
sdk.dir=/path/to/Android/sdk
```

The PICO Spatial SDK needs no separate installation: Gradle downloads it from the public
Volcengine Maven repository declared in `settings.gradle.kts`.

## Build

For testing, a debug build:

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`, signed with the debug key, ready
to install on a headset or the emulator.

For release:

```bash
./gradlew assembleRelease
```

This produces an unsigned APK, `app/build/outputs/apk/release/app-release-unsigned.apk`. The project
has no release signing configuration: PICO signs the APK when the app is published.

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
