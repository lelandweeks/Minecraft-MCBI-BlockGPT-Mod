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
3. Watch the release workflow in the Actions tab. Its first job builds every version. Its second
   job publishes those jars: it attaches them to the release, uploads them to Modrinth and lists
   which versions uploaded.
4. If the publish job fails, use "Re-run failed jobs" within 30 days. It publishes the same jars
   and skips what is already done. Do not re-run all jobs, which builds new jars.
5. Paste [docs/modrinth.md](docs/modrinth.md) into the description on Modrinth if it changed.
6. Download one jar from Modrinth and run the command in
   [SECURITY.md](SECURITY.md#check-your-download).

## File formats

[docs/journal-format.md](docs/journal-format.md) describes the files the mod writes: world
history, the settings and the ids.
