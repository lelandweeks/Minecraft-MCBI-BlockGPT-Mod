# MCBI BlockGPT

Free answers to Minecraft questions, right in chat. No API key or account needed.

![Asking BlockGPT a question in Minecraft chat](docs/screenshot.png)

<!-- Replace with the Modrinth project page once it exists. -->
[Download from Modrinth](https://modrinth.com/mod/mcbi-blockgpt)

A Fabric mod for Minecraft: Java Edition 1.21.11 and 26.1 to 26.4. Every feature works on every
one of them. The answers come from BlockGPT on [mcbi.ai](https://mcbi.ai).

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for your Minecraft version.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for that version in your `mods` folder.
3. Put the MCBI BlockGPT jar for your version in your `mods` folder. Its name ends in the version's
   first two numbers: `mcbi-0.2.0+26.4.jar` is for 26.4 and 26.4.1, `mcbi-0.2.0+1.21.11.jar` for
   1.21.11. 1.21.11 needs Java 21 or newer, the 26 versions Java 25.
4. Start Minecraft with the Fabric profile.

## Ask a question

Type `/mcbi` and your question. The first paragraph of the answer shows up in chat, with a link to
the full answer on mcbi.ai.

Some questions to try:

- `/mcbi how do I find ancient debris`
- `/mcbi what does the mending enchantment do`
- `/mcbi how do I make a piston door`
- `/mcbi which blocks can endermen pick up`

`/bi` is a short form of `/mcbi`.

You can ask one question at a time. If you ask again before the answer arrives, the mod tells you to
wait.

## What the mod sends

When the game starts, the mod asks `https://mcbi.ai/api/mod/settings` whether mcbi.ai requires an
MCBI account for the world features. That request carries nothing but the `User-Agent`. Apart from
that and signing in, the mod sends nothing until you type `/mcbi`. Then it sends the question you
typed to `https://mcbi.ai/api/oracle` and nothing else: no account, no player name, no world or game
data, no telemetry. The one exception is [sharing world details](#sharing-world-details), which is
off until you turn it on. The request names the mod and its version in its `User-Agent`. The mod
closes the connection once the first paragraph has arrived, or once BlockGPT asks for an answer from
your world memory.

Signing in links the mod to an MCBI account and sends nothing from the game.

mcbi.ai keeps the questions it is asked, with their answers, for 90 days. Without sharing, a
question holds nothing about who asked it. Answers are written by AI and can be wrong.

## World memory

The mod keeps a memory of each world you play in, saved on your computer: for a single-player
world in `mcbi/journal/` inside its save folder, and for a server or Realm in `mcbi/journal/`
inside your game folder. It records:

- every chunk loaded around you and the biomes in it
- structures that reach those chunks, in single-player only, and structures you find with
  `/locate structure` or on explorer maps you carry, on servers too
- where and when you die, and in single-player what killed you
- where you leave and arrive when you go through a nether portal
- how long you spend in each chunk, not counting time paused in single-player
- what is inside each container you open, including shulker boxes inside it, and your ender chest

Nothing in world memory leaves your computer unless you turn on
[sharing world details](#sharing-world-details). Type `/mcbi memory` to see what it holds for the
world you are in and where its folder is. The file format is in
[docs/journal-format.md](docs/journal-format.md).

To turn world memory off, open the settings with `/mcbi settings`, set "Remember your worlds" to
Off and press Done. Recording stops at once, and turning it back on starts recording in the
world you are in, including the chunks already loaded around you.

## World answers

These answer from the memory of the world you are in, in chat. They read only what world memory
recorded, so they know only chunks loaded while the mod was installed.

- `/mcbi structures` lists the kinds of structure found in your dimension, nearest first: how many
  of each, and where the nearest one is and how far. The position and distance are the ones the
  game's `/locate` command shows: the corner of the chunk the structure starts in (for buried
  treasure, 9 blocks in from it on x and z, as `/locate` does), and the distance along the ground
  to it, rounded down. When you are in it, above it or below it, the answer says so. End Cities
  with a ship are listed as "End City with Ship", apart from other End Cities. An End City
  recorded by an earlier version of the mod counts as an End City until you next load a chunk it
  reaches, when the mod records whether it has a ship. On a server, only structures you found with
  `/locate structure` or on explorer maps you carry are listed.
- `/mcbi death` shows where and how long ago you last died, and in single-player what killed you.
- `/mcbi places` lists up to five places where you spend the most time, with the time you spent
  there, how many recorded containers stand there, and how far away they are when you are in the
  same dimension. A chunk counts once you have spent 10 minutes in it, and chunks that touch form
  one place. Time is counted only since the version of the mod that added this command. With
  [sharing](#sharing-world-details) on, a place can also show a name and a kind that BlockGPT
  suggested, such as "Main base (base)".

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

## MCBI account

mcbi.ai can require an MCBI account for world answers and the structure stack. BlockGPT questions
and the journal never need one.

- `/mcbi signin` shows a code and a link. Approve the code on mcbi.ai to sign in.
- `/mcbi signout` signs you out and unlinks the mod on mcbi.ai.

The settings have a button for both. The mod keeps your sign-in in `config/mcbi-account.json` and
sends it only to mcbi.ai. Do not share that file: anyone who has it is signed in as you.

## Sharing world details

"Share with BlockGPT" in the settings lets BlockGPT use details of your world. It is off until you
turn it on, works only while you are signed in, and turns off when you sign out. With it on, the mod
sends your account token and:

- with each question: your game version, dimension type and biome, the id of the item in your main
  hand, and how many of each item id you carry, armor and offhand included
- when you list your favorite places, at most once a day for each world, so BlockGPT can name them:
  each place's dimension type, the time you spent there, how many containers of each kind stand
  there, the 20 most common items in them with their counts, its biomes and its kinds of structure

It never sends coordinates, a world's name, the server's address, or your items' custom names and
enchantments.

With sharing on, mcbi.ai saves your question and its answer to your account. It does not keep your
inventory or the other details.

## Settings

Type `/mcbi settings`, or press the key you set for "Open the MCBI BlockGPT settings" in Key Binds,
to open the settings screen. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, its
Configure button opens it too; the mod works without Mod Menu. The screen holds every setting the
mod has:

- Your world: "Remember your worlds" turns world memory on or off. Inside a world, while
  world memory is on, the screen also shows how many structures, deaths and portal trips it holds for
  it.
- Structure stack: "Show the stack" and "Corner".
- Controls: "Keys" opens the game's Key Binds screen.
- Account, shown only while mcbi.ai requires an account or you are signed in: "MCBI account"
  signs you in or out at once, without Done. While you are signed in, "Share with BlockGPT" below
  it turns [sharing world details](#sharing-world-details) on or off.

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

Not for BlockGPT questions or the journal, and no API key ever. See [MCBI account](#mcbi-account).

### Does it work on servers?

Yes. The mod runs on your computer only, so it works in single-player and on any server, and the
server does not need it installed.

## Building from source

You need Java 25. Use the Gradle wrapper:

```sh
./gradlew build             # formatting check, tests and a jar for every version
./gradlew -Pline=26.4 build # the same for one version
./gradlew :26.4:runClient   # the game with the mod, for one version
./gradlew spotlessApply
```

Each jar is in `versions/<version>/build/libs`. To test against a local copy of mcbi.ai, start the
game with `-Dmcbi.address=http://localhost:3000`. The mod signs in over `http` only when that address is
`localhost`, `127.0.0.1` or `[::1]`, and says so in the log at startup. Any other address needs
`https` for signing in.

## Releasing

1. Merge `develop` into `main` with `mod_version` in `gradle.properties` set to the new version.
2. Publish a GitHub release from `main` tagged `v` and that version, such as `v0.2.0`, with the
   changelog as its notes. Mark it pre-release to publish to Modrinth's Beta channel.
3. Watch the release workflow in the Actions tab. It builds every version, attaches the jars to
   the release and uploads them to Modrinth, and lists which versions uploaded.

## License

MIT
