# Antimatter Frontier

An example mod for SolarSim Civ that uses the modding systems added in snapshot2. It needs game `0.8.8c8.7-snapshot2` or later, which is a testing build.

## What it adds

| | |
|---|---|
| **Content** | Antimatter, the Antimatter Drives and Positron Synthesis technologies, the Antimatter Cruiser, the Containment Ring building, the Crystalline species, an event and a rule |
| **Art and sound** | A cruiser with a turning 3D containment ring and a plasma core, six icons, a new jump sound, and music for the galaxy map |
| **Overrides** | Eight suggested balance changes. Nothing changes until you approve them under **Mod overrides** in the Empire panel |
| **Antimatter Lab** | A screen with sliders, sounds and effects, in English, German, Spanish and French. Open it from the **Antimatter** tab, a planet's button, or F9 |

The violet theme, the lab button on the map and the field lines on the galaxy map are off until you turn them on in the lab.

The lab needs Java, so it is on Android and desktop only. Everything else is data, and is written to work on all eight platforms.

## Building

The build downloads SDK `0.1.2-0.8.8c8.7-snapshot2` from the SolarSim Maven repository:

    gradlew.bat test buildMod

The mod is written to `build/libs`.

## The art is computed

`tools/generate_assets.py` makes every picture, model, sound, track and the font from formulas. To change one, edit its numbers and run the script again. It needs Python with numpy and Pillow, and ffmpeg.
