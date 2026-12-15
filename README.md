# MCBI BlockGPT

A Fabric mod for Minecraft: Java Edition 26.4 that answers Minecraft questions in chat. The answers
come from BlockGPT on [mcbi.ai](https://mcbi.ai).

![Asking BlockGPT a question in Minecraft chat](docs/screenshot.png)

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.4.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.4 in your `mods` folder.
3. Put the MCBI BlockGPT jar in your `mods` folder.
4. Start Minecraft with the Fabric profile.

<!-- Replace with the Modrinth project page once it exists. -->
[Download from Modrinth](https://modrinth.com/mod/mcbi-blockgpt)

The mod works in single-player and on any server. The server does not need it.

## Commands

| Command | What it does |
| --- | --- |
| `/mcbi <question>` | Asks BlockGPT. Chat shows the first paragraph of the answer and a link to the rest. |
| `/mcbi structures` | Lists the structures found in your dimension, nearest first. On a server, only those you found with `/locate structure`. |
| `/mcbi death` | Shows where and how long ago you last died, and in single-player what killed you. |
| `/mcbi places` | Lists up to five places where you spend the most time. |
| `/mcbi journal` | Shows what the journal holds for this world and where its folder is. |
| `/mcbi settings` | Opens the settings. |

Type a command word alone and in lowercase. Anything else after `/mcbi` is a question.

You can ask one question at a time, up to an hourly and a daily limit. You need no account or API
key. Answers are written by AI and can be wrong.

## What the mod sends

When you ask a question, the mod sends it to `https://mcbi.ai/api/oracle` with the mod's name and
version. It sends nothing else: no player name, no world or game data, no telemetry. mcbi.ai keeps
questions and their answers for 90 days, and nothing about who asked.

The other commands answer from the journal, which stays on your computer. For each world it records:

- the chunks loaded around you, their biomes and the time you spend in each
- structures you find with `/locate structure`, and in single-player those in loaded chunks and on
  explorer maps you carry
- your deaths and nether portal trips
- what is in your ender chest and the containers you open

It is kept in `mcbi/journal/`, in the save folder of a single-player world, or in the game folder
for servers and Realms. Its files are described in
[docs/journal-format.md](docs/journal-format.md).

## Settings

Type `/mcbi settings`, or press Configure in [Mod Menu](https://modrinth.com/mod/modmenu) if you
have it. Done saves to `config/mcbi.json`.

| Setting | What it does |
| --- | --- |
| Remember your worlds | Turns the journal on or off. |
| Show the stack | Shows or hides the structure stack, a list of the structures in your chunk. Single-player only. |
| Corner | The corner of the screen the stack is in. |
| Keys | Opens Key Binds, where you can set a key for the stack and one for the settings. |

## Building from source

You need Java 25.

```sh
./gradlew build       # formatting check, tests and the jar in build/libs
./gradlew runClient   # the game with the mod
./gradlew spotlessApply
```

To use a local copy of mcbi.ai, start the game with `-Dmcbi.address=http://localhost:3000`.

## License

MIT
