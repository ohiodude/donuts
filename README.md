# Donut Client (Fabric 1.21.11)

Modules: **StorageFinder** (chests, trapped chests, ender chests, barrels, shulkers, droppers, dispensers, hoppers) and **SpawnerFinder** (monster + trial spawners).
Open the GUI with **Right Shift** (rebindable under Controls > Misc). Settings save automatically to `config/donut.json`.

## Build the jar

Option A, locally (JDK 21 + Gradle 9.2+ installed):

    gradle build

The jar is `build/libs/donut-1.0.0.jar` (ignore the `-sources` jar).

Option B, no local setup: push this folder to a GitHub repo. The workflow in `.github/workflows/build.yml`
builds on every push; download `donut-jar` from the run's Artifacts.

## Install
Drop the jar into your `mods` folder with Fabric Loader >= 0.18 and Fabric API for 1.21.11.
The build remaps to Intermediary, so it loads in any Fabric 1.21.11 launcher/client setup.

## Customization (per finder module)
Render mode (Outline / Fill / Outline + Fill / Corners), outline opacity, fill opacity, outline width,
corner length, box size offset, exact block shape; color mode (Per type / Single / Rainbow / Distance gradient)
with a full H/S/B picker per color; through-walls, range, fade with distance, pulse + speed, scan interval;
per-target toggles. Appearance tab: accent color, panel opacity, corner roundness, background dim.
