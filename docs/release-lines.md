# Release lines

The mod builds one jar for each Minecraft release line it supports. A line is a release number's
first two parts: 26.4 covers 26.4 and 26.4.1. Each line is a Gradle project in `versions/<line>/`,
and `settings.gradle` includes every folder there.

## What a line folder holds

- `gradle.properties`: the line's Minecraft, Fabric Loader, Fabric API and Mod Menu versions and its
  Java version. `obfuscated=true` marks 1.21.11, which builds with Mojang's official mappings and is
  remapped on build.
- `src/`: the line's copy of the classes in `ai.mcbi.port`, which hold every call whose form
  differs between lines.
  - `GameCalls` (main): chunk positions, the game's data pack, structure starts.
  - `ClientGameCalls` (client): chat, the overlay message, screens, toasts, key registration and the
    HUD.
  - `GuiDrawing` and `ListEntry` (client): the line's graphics type behind the shared `Drawing`
    interface.
  - `TestRegistries` (test): the game's registries for unit tests.

Everything else is shared, in `src/`, and every line compiles it. Shared code is Java 21, since
1.21.11 runs on Java 21, and calls `ai.mcbi.port` where the game's API differs. When a call differs
on one line, add a method to `ai.mcbi.port` in every line folder.

The root `gradle.properties` sets `minecraft_version` to the newest line. The version watcher reads
it.

## Running one line

```sh
./gradlew -Pline=26.4 build
./gradlew :26.4:runClient
```

`-Pline` includes only that line's project, so Gradle downloads only its Minecraft.

## Adding a line

Copy the newest line's folder to `versions/<line>/`, set its versions in `gradle.properties`, and
set `minecraft_version` in the root `gradle.properties` to the new line. Build it and fix what fails
in that line's `ai.mcbi.port` classes.
