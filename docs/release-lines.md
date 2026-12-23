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
  - `GameCalls` (main): chunk positions, a world's seed, the game's data pack, structure starts.
  - `ClientGameCalls` (client): chat, the overlay message, screens, toasts, key registration, the HUD
    and what the window is drawn into.
  - `GuiDrawing` and `ListEntry` (client): the line's graphics type behind the shared `Drawing`
    interface.
  - `ScreenTexture` (client): an image the mod draws on its screen.
  - `TabBar` and `TabPage` (client): the game's tab bar and one tab of it.
  - `NarratedTitle` and `ChatMessagesAccessor` (gametest, in `ai.mcbi.gametest`): how the game tests
    read a button and chat.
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
./gradlew :26.4:runClientGameTest
```

`-Pline` includes only that line's project, so Gradle downloads only its Minecraft.

`runClientGameTest` starts the game and runs every test in `src/gametest/`. Each test makes a new
world, types commands into chat and checks the text the player sees, against a stub of mcbi.ai on
this computer. One test starts a dedicated server, which accepts the Minecraft EULA through
`build.gradle`. A new test goes into `src/gametest/resources/fabric.mod.json`. The screenshots are in
`versions/<line>/build/run/clientGameTest/screenshots/`.

The build workflow runs the game tests on every line for each pull request, and keeps the
screenshots and logs with its run. Its `gametest-result` check passes only when every line passes.
It also builds every line on Windows, with its unit tests, and runs the sign-in game test there on
26.4.

## Adding a line

Copy the newest line's folder to `versions/<line>/`, set its versions in `gradle.properties`, and
set `minecraft_version` in the root `gradle.properties` to the new line. Build it, run its game tests,
and fix what fails in that line's `ai.mcbi.port` classes.

## The version check

`.github/workflows/version-check.yml` runs when a `minecraft-version` repository dispatch arrives,
with a payload of `{ version, kind, released_at, fabric: { loader_version, fabric_api_version } }`.
`.github/scripts/version_check.py` decides what to do, and its tests are in the same folder.

- A version on a supported line builds and tests that line against the payload's Minecraft, Loader
  and Fabric API versions, then runs its game tests.
- A version on a newer line does the same with the newest line's code.
- A failure opens the issue "Breaks on <version>", or comments on the open one when the result is
  new. It names the game test that failed. The game stops there, so the tests after it do not run.
- A snapshot, pre-release or release candidate compiles against the line's pinned Mod Menu. A
  release compiles against the newest Mod Menu build Modrinth lists for it. "No Mod Menu build for
  <version>" opens when a release has no build, or when the Mod Menu version fails to compile. A
  build stopped by Mod Menu alone is not a break.
- A full release on a new line opens the draft pull request "Add <line>" into `develop`, with the
  new line's folder copied from the newest line.

Each hour the workflow reads `https://mcbi.ai/api/minecraft-versions` and marks each "Add <line>"
draft ready for review once the `versions` list holds a full release on its line.

Repository dispatches run the workflow from the default branch. Pull requests opened with
GITHUB_TOKEN start no other workflows, so the build check runs on "Add <line>" only when the
repository has a `VERSION_CHECK_TOKEN` secret that can open pull requests.
