# Antimatter Frontier

An example mod for SolarSim Civ that uses the modding systems added in snapshot2 and snapshot3. It needs game `0.8.8c8.7-snapshot3` or later, which is a testing build.

## Two versions

| | Antimatter Frontier | Antimatter Frontier Shared |
|---|---|---|
| **Mod id** | `antimatter_frontier` | `antimatter_frontier_shared` |
| **Runs on** | Android, desktop and dedicated servers | Those, and iPhone, iPad, Apple TV, Xbox, PS Vita and Wii |
| **Content, art and sound** | Yes | Yes |
| **Game modes** | Yes | Yes |
| **Reactors, antimatter drives and warheads** | Yes | No |
| **Antimatter Lab** | Yes | No |

Antimatter Frontier is the main version. Use the shared one to play with people on consoles or Apple devices: everyone in a game needs the host's mods, and Java mods don't run there.

Turn on one of them, not both. Each has its own content, so a galaxy made with one doesn't carry over to the other. That includes galaxies from 0.2.1 on consoles and Apple devices: keep 0.2.1 for those.

## In both versions

| | |
|---|---|
| **Content** | Antimatter, the Antimatter Drives and Positron Synthesis technologies, the Antimatter Cruiser, the Containment Ring and Annihilation Plant buildings, the Crystalline species, an event and a rule |
| **First Light** | A game mode: learn to make antimatter and store 300 of it within 900 days |
| **Crystal Age** | A game mode: lead the Crystalline through a galaxy with few living worlds. Choosing it also turns on this mod's balance changes |
| **Art and sound** | A cruiser with a turning 3D containment ring and a plasma core, six icons, a new jump sound, and music for the galaxy map |
| **Overrides** | Eight suggested balance changes. Nothing changes until you approve them under **Mod overrides** in the Empire panel |

## Only in the main version

- **Reactors.** Run your Containment Rings on standby, steady or in overdrive, from the lab or with `/antimatter overdrive`. Overdrive doubles their output, but burns volatiles and heats them up. Above 50% heat they can breach. A breach costs antimatter, a ring and lives, and its wave pushes ships away for 20 days.
- **Storage.** You can hold 40 antimatter, and 60 more for each ring level. What doesn't fit leaks away and heats the rings.
- **Raids.** A star with a Containment Ring drives off pirate raids, for 3 antimatter each.
- **Three replaced calculations**, off until you approve them under **Mod overrides**: faster starship jumps, antimatter warheads, and neighbors who distrust you the more antimatter you hold.
- **Antimatter Lab.** The reactor controls, with sliders, sounds and effects, in English, German, Spanish and French. Open it from the **Antimatter** tab, a planet's button, or F9. The violet theme, the lab button on the map and the field lines are off until you turn them on there.

In co-op, everyone can run the reactors. The mod has no effect on the simulation in Versus.

## Building

The build downloads SDK `0.1.2-0.8.8c8.7-snapshot3` from the SolarSim Maven repository:

    gradlew.bat test buildMod

The mods are written to `full/build/libs` and `shared/build/libs`.

| Folder | |
|---|---|
| `common/` | The data, art and sound of both versions. The shared version gets a copy with its own mod id |
| `full/` | The Java of the main version, and what only the lab uses |
| `shared/` | The build of the shared version |

## The art is computed

`tools/generate_assets.py` makes every picture, model, sound, track and the font from formulas. To change one, edit its numbers and run the script again. It needs Python with numpy and Pillow, and ffmpeg.
