# Bloxy

A Minecraft-style sandbox for Android, written in Kotlin. Peaceful mode only.

## Features (v0.1)

- Procedurally generated side-view world with grass, dirt, stone, sand, snow, water, trees, and ores
- Custom procedural block textures (no image assets needed; edit `Textures.kt` to restyle)
- Breaking and placing blocks with a 9-slot hotbar
- Farming: craft a Wooden Hoe, till grass or dirt into farmland, plant wheat seeds, wait for it to ripen, harvest
- Passive animals: cow, pig, sheep, chicken (wander, hop ledges, drop meat and materials)
- Tools with tiers: wooden and stone pickaxes, axes, and shovels; stone and iron ore need a pickaxe (survival)
- Furnace smelting: iron ingots, glass, brick, and cooked meat
- Food: eat raw or cooked meat from the hotbar by tapping the selected slot
- Crafting table, chest, furnace, and torches; recipes need a nearby crafting table or furnace
- Title screen with New World and Load; pause menu with Resume, Save, and Load
- Touch controls: left/right/jump buttons, tap to break or place, tap a cow to attack

## Build

The GitHub Actions workflow `.github/workflows/build.yml` builds both a debug and a release APK
and uploads them as artifacts on every push, pull request, or manual run.

To build locally you need JDK 17, the Android SDK (platform 34), and Gradle 8.9+:

    gradle :app:assembleDebug

The APK lands in `app/build/outputs/apk/debug/`.

## Notes

- The release build is signed with the debug key so it can be sideloaded. Add a real keystore before publishing.
- Saves: three manual slots plus one autosave. Autosave runs every 90 seconds and when the app is paused. Save files live in the app's private storage (`saves/*.bloxy`).
- Open the Menu button (top-left, in game) to save, load, or start a new world.
