# MCBI BlockGPT

Free answers to Minecraft questions, right in chat. No API key or account needed.

![Asking BlockGPT a question in Minecraft chat](docs/screenshot.png)

<!-- Replace with the Modrinth project page once it exists. -->
[Download from Modrinth](https://modrinth.com/mod/mcbi-blockgpt)

A Fabric mod for Minecraft: Java Edition 26.4. The answers come from BlockGPT on
[mcbi.ai](https://mcbi.ai).

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.4.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.4 in your `mods` folder.
3. Put the MCBI BlockGPT jar in your `mods` folder.
4. Start Minecraft with the Fabric profile.

## Ask a question

Type `/mcbi` and your question. The first paragraph of the answer shows up in chat, with a link to
the full answer on mcbi.ai.

Some questions to try:

- `/mcbi how do I find ancient debris`
- `/mcbi what does the mending enchantment do`
- `/mcbi how do I make a piston door`
- `/mcbi which blocks can endermen pick up`

You can ask one question at a time. If you ask again before the answer arrives, the mod tells you to
wait.

## What the mod sends

The mod sends nothing until you type `/mcbi`. Then it sends the question you typed to
`https://mcbi.ai/api/oracle` and nothing else: no account, no player name, no world or game data,
no telemetry. The request names the mod and its version in its `User-Agent`. The mod closes the
connection once the first paragraph has arrived, or once BlockGPT asks for an answer from your
journal.

mcbi.ai keeps the questions it is asked, with their answers, for 90 days, and nothing about who
asked them. Answers are written by AI and can be wrong.

## World journal

The mod keeps a journal of each world you play in, saved on your computer: for a single-player
world in `mcbi/journal/` inside its save folder, and for a server or Realm in `mcbi/journal/`
inside your game folder. It records:

- every chunk loaded around you and the biomes in it
- structures that reach those chunks, in single-player only
- the structure and position in the game's answer when you type `/locate structure`
- in single-player, the structure and position an explorer map you carry points to
- where and when you die, and in single-player what killed you
- where you leave and arrive when you go through a nether portal
- how long you spend in each chunk, not counting time paused in single-player
- what is inside each container you open, including shulker boxes inside it, and your ender chest

Nothing in the journal leaves your computer. Type `/mcbi journal` to see what it holds for the
world you are in and where its folder is. The file format is in
[docs/journal-format.md](docs/journal-format.md).

To turn the journal off, open the settings with `/mcbi settings`, set "Remember your worlds" to
Off and press Done. The journal closes at once, and turning it back on starts recording in the
world you are in, including the chunks already loaded around you.

## World answers

These answer from the journal of the world you are in, in chat. They read only what the journal
recorded while the mod was installed.

- `/mcbi structures` lists the kinds of structure found in your dimension, nearest first: how many
  of each, and where the nearest one is and how far. The position and distance are the ones the
  game's `/locate` command shows: the corner of the chunk the structure starts in (for buried
  treasure, 9 blocks in from it on x and z, as `/locate` does), and the distance along the ground
  to it, rounded down. When you are in it, above it or below it, the answer says so. End Cities
  with a ship are listed as "End City with Ship", apart from other End Cities. An End City
  recorded by an earlier version of the mod counts as an End City until you next load a chunk it
  reaches, when the mod records whether it has a ship. A structure known from `/locate` or a map
  has "from /locate" or "from a map" at the end of its line, and is left out once the journal has
  seen it. On a server the game does not send the mod any structures, so the list there holds only
  the ones `/locate` named when you typed it. `/locate` does not say whether an End City has a
  ship, so there every one is listed as an End City.
- `/mcbi death` shows where and how long ago you last died, and in single-player what killed you.
- `/mcbi places` lists up to five places where you spend the most time, with the time you spent
  there, how many recorded containers stand there, and how far away they are when you are in the
  same dimension. A chunk counts once you have spent 10 minutes in it, and chunks that touch form
  one place. Time is counted only since the version of the mod that added this command.

Type the word alone. With more words after it, or with capital letters, it is a question for
BlockGPT.

The mod can also run these answers, and find the nearest structure of one kind, when BlockGPT
asks for one instead of writing text. mcbi.ai does not ask yet. If BlockGPT asks for an answer
this version does not know, the mod tells you to update it.

## Structure stack

In single-player, the structure stack lists every structure with a piece in the chunk you are
standing in: the item icon mcbi.ai's seed map uses for it, then its name. It sits in the corner of
the screen chosen in the settings, the lower left until you choose another. An End City with a
ship shows as "End City with Ship" wherever you stand in it. In a lower corner, the list moves up
while chat is open.

To show or hide the stack, or move it to another corner, open the settings with `/mcbi settings`.
To turn it on or off with a key, set one for "Show or hide the structure stack" in Options,
Controls, Key Binds. The mod sets no key for it.

The structure stack reads the structures from the world running on your computer, never from the
seed. On a server there is no such world, so it shows nothing there. It sends nothing to mcbi.ai or
anywhere else.

## Settings

Type `/mcbi settings`, or press the key you set for "Open the MCBI BlockGPT settings" in Key Binds,
to open the settings screen. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, its
Configure button opens it too; the mod works without Mod Menu. The screen holds every setting the
mod has:

- Your world: "Remember your worlds" turns the journal on or off. Inside a world, while the
  journal is on, the screen also shows how many structures, deaths and portal trips it holds for
  it.
- Structure stack: "Show the stack" and "Corner".
- Controls: "Keys" opens the game's Key Binds screen.

Done saves your changes to `config/mcbi.json` and applies them at once. If the file cannot be
written, a notice in the top right corner of the screen says so, and the changes last until the
game closes. Cancel and Escape change nothing. You can also edit `config/mcbi.json` by hand; the mod reads it when the game starts, or
when you open the settings and press Done. The format is in
[docs/journal-format.md](docs/journal-format.md).

## FAQ

### Is it free?

Yes. There is a limit on how many questions you can ask in an hour, and BlockGPT has a daily limit.
When you reach one, the mod says so in chat.

### Do I need an account?

No. You do not need an mcbi.ai account or an API key.

### Does it work on servers?

Yes. The mod runs on your computer only, so it works in single-player and on any server, and the
server does not need it installed.

## Building from source

You need Java 25. Use the Gradle wrapper:

```sh
./gradlew build       # formatting check, tests and the jar in build/libs
./gradlew runClient   # the game with the mod
./gradlew spotlessApply
```

To test against a local copy of mcbi.ai, start the game with
`-Dmcbi.address=http://localhost:3000`.

## License

MIT
