# MCBI BlockGPT

Free answers in chat about Minecraft and about your own world. Remembers the structures you find,
where you die and where you spend your time. No API key needed.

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
the full answer on mcbi.ai. With your [MCBI account](#mcbi-account) linked, the whole answer shows
up in chat, and the link comes with it only when mcbi.ai has pictures or tables to show.

Some questions to try:

- `/mcbi how do I find ancient debris`
- `/mcbi what does the mending enchantment do`
- `/mcbi how do I make a piston door`
- `/mcbi which blocks can endermen pick up`

`/bi` is a short form of `/mcbi`.

You can ask one question at a time. If you ask again before the answer arrives, the mod tells you to
wait.

## What the mod sends

The mod sends requests only to mcbi.ai. Each one names the mod, its version and your
Minecraft version in its `User-Agent`. There is no telemetry.

When the game starts, the mod asks `https://mcbi.ai/api/mod/settings` whether its world features
need a linked MCBI account. With an account linked, it also checks that the link still works.

Every question you ask with `/mcbi` goes to `https://mcbi.ai/api/oracle`, with or without an
account, and carries:

- the question you typed
- your game version
- the type of dimension you are in, and your position in it as block x, y and z
- the biome you are in
- the id of the item in your main hand
- how many of each item id you carry, armor and offhand included
- your account token and a random id for your computer, when your account is linked

mcbi.ai uses these details for that answer and does not keep them. It keeps the questions it is
asked, with their answers, for 90 days. With your account linked, the answer is saved to your account
and opens only for you. Without, anyone with its link can open it. Answers are written by AI and can be wrong.

Without a linked account, the mod closes the connection once the first paragraph has arrived. It
also does so once BlockGPT asks for an answer from your world memory.

With "Back up your worlds to mcbi.ai" on, the mod also sends your
[world memory](#back-up-your-worlds-to-mcbiai). It is off until you turn it on.

Your containers and what is in them are never stored on mcbi.ai. Naming your favorite places sends
each place's container counts and most common items, for that request only. See
[world memory](#back-up-your-worlds-to-mcbiai). The mod never sends what is in your ender chest,
your player name, or your items' custom names and enchantments.

## World memory

The mod keeps a memory of each world you play in, saved on your computer: for a single-player
world in `mcbi/journal/` inside its save folder, and for a server or Realm in `mcbi/journal/`
inside your game folder. It records:

- every chunk loaded around you and the biomes in it
- structures that reach those chunks, in single-player only, and structures you find with
  `/locate structure` or on explorer maps you carry, on servers too
- where and when you die, and what killed you. On a server, that is the last hit the server told the
  game about.
- where you leave and arrive when you go through a nether portal
- how long you spend in each chunk, not counting time paused in single-player
- where you go: your position each time you are 8 blocks from the last one recorded, change dimension
  or teleport
- the world's name and game version, and in single-player its seed
- when you start and stop playing, and how long the game was paused
- the trades of each villager whose trade screen you open: who it is, where it stands and what it
  offers. Not wandering traders.
- which containers you place, and their kind, and which you put an item into
- what is inside each container you open, including the shulker boxes and bundles in it, and your
  ender chest. On a server, a Realm or a world open to LAN, only containers you placed or put an item
  into, never one you only look into.

Nothing in world memory leaves your computer unless you turn on
[Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai). Type `/mcbi memory` to see what it
holds for the world you are in and where its folder is. The file format is in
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
  there, how many of your containers stand there, and how far away they are when you are in the same
  dimension. Containers in world memory count, and those you placed even before you open them.
  On a server or Realm, only those you placed or put an item into count. A chunk counts once you
  have spent 10 minutes in it, and chunks that touch form one place. Time is counted only since the
  version of the mod that added this command. With
  [Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai) on, a place can also show a name
  and a kind that BlockGPT suggested, such as "Main base (base)".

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

Signing in links the mod to your MCBI account. You then see whole answers in chat, and can turn on
"Back up your worlds to mcbi.ai". BlockGPT questions and world memory never need one.
mcbi.ai can require a linked account for world answers and the structure stack. The mod asks when
the game starts and uses the last answer when it cannot reach mcbi.ai.

- `/mcbi signin` shows a code and a link. Approve the code on mcbi.ai to sign in. Linking sends your
  operating system (Windows, macOS or Linux) and a random id for your computer. The id goes with
  every later request that carries your sign-in, so your account page can tell your linked mods apart.
- `/mcbi signout` signs you out, unlinks the mod on mcbi.ai and turns "Back up your worlds to
  mcbi.ai" off. Worlds already stored on mcbi.ai stay until you delete them.

The settings have a button for both. The mod keeps your sign-in in `config/mcbi-account.json` and
sends it only to mcbi.ai. Do not share that file: anyone who has it is signed in as you.

## Back up your worlds to mcbi.ai

With your account linked, this switch in the settings keeps your world memory on mcbi.ai. It follows
you to any computer, and you can ask BlockGPT about your world on mcbi.ai. The mod sends your account
token and, for each world you play in:

- the world's name, its game version, whether it is single-player, a server or a Realm, and in
  single-player its seed
- an id for the world: a random one kept in the save folder, the server's address, or the Realm's id
- a random id for your computer
- each chunk loaded around you, with its biomes, and the time you spent in it
- your position over time, one point each time you are 8 blocks from the last, change dimension or
  teleport
- the structures found, your deaths and your trips through nether portals
- the names BlockGPT gave your favorite places
- when you start and stop playing, and how long the game was paused
- the villager trades you opened, with who each villager is and where it stands

It sends what is new at most once a minute, and once when you leave the world. What does not arrive
is sent again later. The containers world memory holds, which of them are yours, what is in them and
your ender chest are never stored on mcbi.ai.
Each computer sends only what it recorded itself, so history from a computer you never link stays in
the save it is in.

When you open a world, the mod downloads what your other computers recorded there and adds it to the
world memory on this computer. `/mcbi structures`, `/mcbi death` and `/mcbi places` then answer from
all of them.

When you list your favorite places, at most once a day for each world, the mod also asks BlockGPT to
name them. It sends each place's dimension type, the time you spent there, how many containers of
each kind stand there, the 20 most common items in them with their counts, its biomes and its kinds
of structure. On a server or Realm, only containers you placed or put an item into count. For a
container you placed and have not opened, only its kind is sent. mcbi.ai does not keep these.

Turning the switch off, or signing out, stops all of this at once. What is already on mcbi.ai stays
until you delete it. "Delete this world from mcbi.ai" in the settings deletes the world you are in,
from every computer that sent it. This computer sends nothing more about that world until you press
"Sync again", and neither does another one that had sent some. A computer that had not sent any yet
still can.

## Settings

Type `/mcbi settings`, or press the key you set for "Open the MCBI BlockGPT settings" in Key Binds,
to open the settings screen. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, its
Configure button opens it too; the mod works without Mod Menu. The screen holds every setting the
mod has:

- Your world: "Remember your worlds" turns world memory on or off. While your account is linked,
  [Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai) is below it, and inside a world
  so is whether the world is synced, with "Delete this world from mcbi.ai". Inside a world, while
  world memory is on, the screen also shows how many structures, deaths and portal trips it holds for
  it.
- Structure stack: "Show the stack" and "Corner".
- Controls: "Keys" opens the game's Key Binds screen.
- Account: "MCBI account" signs you in or out at once, without Done.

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

Not for BlockGPT questions or world memory, and no API key ever. See [MCBI account](#mcbi-account).

### I copied a world to another computer and now play both. Why do they show as one world on mcbi.ai?

The mod treats a world it sees on two computers as the same world played in two places, so their
data is combined. To keep a copy separate, open it on the same computer as the original first. The
mod then gives the copy its own entry. To remove mixed data, use "Delete this world" on mcbi.ai.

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

Each jar is in `versions/<version>/build/libs`.

## Releasing

1. Merge `develop` into `main` with `mod_version` in `gradle.properties` set to the new version.
2. Publish a GitHub release from `main` tagged `v` and that version, such as `v0.2.0`, with the
   changelog as its notes. Mark it pre-release to publish to Modrinth's Beta channel.
3. Watch the release workflow in the Actions tab. It builds every version, attaches the jars to
   the release and uploads them to Modrinth, and lists which versions uploaded.

## License

MIT
