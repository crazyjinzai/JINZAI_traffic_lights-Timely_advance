# JINZAI Traffic Lights: Timely Advance

English | [简体中文](README.md)

A traffic light add-on mod for **Minecraft 1.20.1 · Fabric**, and an add-on for
**JINZAI Traffic Lights**. It adds a set of custom traffic indicators, traffic light
controllers that switch by phase, pedestrian crossing buttons, countdown displays,
flashing yellow and more.

> The code in this project was generated with AI assistance. All art assets were hand-drawn
> by CrazyJINZAI.

## Requirements

| Item | Version |
| --- | --- |
| Minecraft | 1.20.1 |
| Mod loader | Fabric Loader 0.16.x |
| Java | 17 or newer |
| Dependencies | Fabric API, JINZAI Traffic Lights |

## Installation

1. Download the latest `JINZAI_timely_advance-Fabric-1.20.1-*.jar` from the Releases page;
2. Put this mod together with its dependencies (Fabric API and JINZAI Traffic Lights) into
   your game's `mods` folder;
3. Launch the game.

## Gameplay

- **Custom indicator lights**: disc, left-turn, straight, right-turn, U-turn, pedestrian,
  bike lane, bus lane, four-lamp, five-lamp, dual-combination, countdown, message and many
  other patterns, in horizontal and vertical forms; they support red, yellow and green
  lights as well as flashing red, flashing green and flashing yellow.
- **Traffic light controller**: configure 2 / 3 / 4 phases and enter the green and yellow
  durations for each phase, or choose the pedestrian crossing mode. The controller also has
  switches for the built-in countdown, flashing during the last 5 seconds of red, turning on
  a yellow light during the last 5 seconds of red, no flashing during the last 5 seconds of
  green, flashing yellow mode and more.
- **Traffic light debug stick**: right-click a controller to start binding, then right-click
  an indicator light or a pedestrian button to finish binding.
- **Traffic light wrench**: in decoration mode it changes an indicator's pattern, form and
  countdown; in phase mode it sets which phase the indicator belongs to.
- **Pedestrian button**: use it after binding it to a controller.
- **Flashing yellow mode**: choose "Flashing Yellow" in the phase options of the controller's
  main screen and every lamp flashes yellow; the green and yellow duration fields are locked,
  and they become editable again once you switch back to another phase.

## Building from source

You need JDK 17 and Gradle 8.x (this repository does not include a Gradle Wrapper):

```bash
gradle build
```

After the build finishes, the mod jar is in `build/libs/`.

## Project layout

- `src/main/java` — mod source code
- `src/main/resources` — models, textures, language files, recipes and other resources
- `tools/` — helper scripts for generating resources and building packages

## Assets and copyright

All block models, model textures and item textures in this mod (the model and texture files
under `src/main/resources/assets/jinzai_timely_advance/`) were drawn from scratch by the
author CrazyJINZAI, and no ready-made assets from other mods or asset sites were used.
Like the code, these assets are released with this repository under the MIT License; you may
use them to study, modify and redistribute them, as long as the copyright notice is kept.

## AI-assistance notice

The code in this project was generated with AI assistance. All art assets were hand-drawn by
CrazyJINZAI.

## License

This mod is open source under the [MIT License](LICENSE).
Third-party components such as Fabric API, Minecraft and the Fabric loader follow their own
licenses.
