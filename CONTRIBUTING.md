# Contributing

## Building from source

You need Java 25. Use the Gradle wrapper:

```sh
./gradlew build             # formatting check, tests and a jar for every version
./gradlew -Pline=26.4 build # the same for one version
./gradlew :26.4:runClient   # the game with the mod, for one version
./gradlew spotlessApply
```

Each jar is in `versions/<version>/build/libs`.

## Releasing

1. Merge `develop` into `main` with `mod_version` in `gradle.properties` set to the new version.
2. Publish a GitHub release from `main` tagged `v` and that version, such as `v0.2.0`, with the
   changelog as its notes. Mark it pre-release to publish to Modrinth's Beta channel.
3. Watch the release workflow in the Actions tab. It builds every version, attaches the jars to
   the release and uploads them to Modrinth, and lists which versions uploaded.
4. After it finishes, download one jar from Modrinth and run the command in
   [SECURITY.md](SECURITY.md#check-your-download).

## File formats

[docs/journal-format.md](docs/journal-format.md) describes the files the mod writes: world
memory, the settings and the ids.
