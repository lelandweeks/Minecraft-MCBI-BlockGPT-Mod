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

When the game starts, the mod asks `https://mcbi.ai/api/mod/settings` whether mcbi.ai requires an
MCBI account for the world features. That request carries nothing but the `User-Agent`. Apart from
that and signing in, the mod sends nothing until you type `/mcbi`. Then it sends the question you
typed to `https://mcbi.ai/api/oracle` and nothing else: no account, no player name, no world or game
data, no telemetry. The one exception is [sharing world details](#sharing-world-details), which is
off until you turn it on. The request names the mod and its version in its `User-Agent`. The mod
closes the connection once the first paragraph has arrived, or once BlockGPT asks for an answer from
your journal.

Signing in links the mod to an MCBI account and sends nothing from the game.

mcbi.ai keeps the questions it is asked, with their answers, for 90 days. Without sharing, a
question holds nothing about who asked it. Answers are written by AI and can be wrong.

## World journal

The mod keeps a journal of each world you play in, saved on your computer: for a single-player
world in `mcbi/journal/` inside its save folder, and for a server or Realm in `mcbi/journal/`
inside your game folder. It records:

- every chunk loaded around you and the biomes in it
- structures that reach those chunks, in single-player only
- where and when you die, and in single-player what killed you
- where you leave and arrive when you go through a nether portal
- how long you spend in each chunk, not counting time paused in single-player
- what is inside each container you open, including shulker boxes inside it, and your ender chest

Nothing in the journal leaves your computer unless you turn on
[sharing world details](#sharing-world-details). Type `/mcbi journal` to see what it holds for the
world you are in and where its folder is. The file format is in
[docs/journal-format.md](docs/journal-format.md).

To turn the journal off, open the settings with `/mcbi settings`, set "Remember your worlds" to
Off and press Done. The journal closes at once, and turning it back on starts recording in the
world you are in, including the chunks already loaded around you.

## World answers

These answer from the journal of the world you are in, in chat. They read only what the journal
recorded, so they know only chunks loaded while the mod was installed.

- `/mcbi structures` lists the kinds of structure found in your dimension, nearest first: how many
  of each, and where the nearest one is and how far. The position and distance are the ones the
  game's `/locate` command shows: the corner of the chunk the structure starts in (for buried
  treasure, 9 blocks in from it on x and z, as `/locate` does), and the distance along the ground
  to it, rounded down. When you are in it, above it or below it, the answer says so. End Cities
  with a ship are listed as "End City with Ship", apart from other End Cities. An End City
  recorded by an earlier version of the mod counts as an End City until you next load a chunk it
  reaches, when the mod records whether it has a ship. Structures are recorded only in
  single-player worlds.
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

Sharing is off until you turn it on. While you are signed in, set "Share with BlockGPT" to On in the
settings and press Done. With it off, or while you are signed out, the mod sends nothing about your
world. The setting is kept when you sign out, so sharing starts again when you or anyone else signs
in.

With sharing on, each question you ask carries your account token and:

- your game version
- the type of dimension and, once the world around you has loaded, the biome you are in, by id
- the id of the item in your main hand, if there is one
- your inventory, hotbar, armor and offhand: how many of each item id you carry

When you list your favorite places, with `/mcbi places` or by asking BlockGPT, the mod can also ask
`https://mcbi.ai/api/mod/places/names` to name them. It does so when a listed place has no name
yet, at most once in 24 hours for each world. The names show the next time you list them. That
request carries your account token and, for each listed place:

- its dimension's id, and how many seconds you spent there. Some servers use a world's name as its
  dimension id.
- how many recorded containers of each block id stand there
- the 20 item ids there are most of in those containers, with how many
- the ids of its biomes
- the kinds of structure that reach it, such as `village`

Neither request holds coordinates, the server's address, or any names, enchantments or other data on
your items. Your player name is never sent, unless a server has put it in a dimension's id. If
mcbi.ai no longer accepts the token, the mod signs you out. A question is then asked once more
without the token and the details.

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
./gradlew build       # formatting check, tests and the jar in build/libs
./gradlew runClient   # the game with the mod
./gradlew spotlessApply
```

To test against a local copy of mcbi.ai, start the game with
`-Dmcbi.address=http://localhost:3000`. The mod signs in over `http` only when that address is
`localhost`, `127.0.0.1` or `[::1]`, and says so in the log at startup. Any other address needs
`https` for signing in.

## License

MIT
