# What the mod sends and saves

Every detail the mod sends to mcbi.ai, and everything it saves on your computer.
[SECURITY.md](../SECURITY.md) names the code that shows it.

## What the mod sends

The mod only sends data to mcbi.ai. There is no telemetry. Every request includes your mod and
Minecraft versions.

When you ask a question, signed in or not, the mod sends:

- the question you typed
- your Minecraft version
- the dimension you are in, and your position in it as block x, y and z
- the biome you are in
- the item in your main hand
- how many of each item you carry, armor and offhand included
- what your ender chest held in this world when you last opened it, and when that was: each item with
  its count, enchantments and potion, and what the shulker boxes and bundles in it held. While
  "World history" is Paused, only that there is none.
- when you are signed in, your sign-in and a random id for your computer

mcbi.ai uses these details for that answer and does not keep them. It keeps questions and answers for
90 days. If you are signed in, your answers are saved to your account and only you can open them. If
not, anyone with the link can open them. Answers are written by AI and can be wrong.

Signing in sends your operating system (Windows, macOS or Linux) and the random id for your
computer. After that, every request with your sign-in includes the id, so your account page on
mcbi.ai can tell your computers apart.

While you are signed in with "Sync history with mcbi.ai" on, the mod also sends your
[world history](#sync-history-with-mcbiai). It is on once you sign in, unless you turn it off
when you approve the sign-in or in the settings.

That includes your ender chest. What is in other containers is not stored on mcbi.ai. To name your
favorite places, the mod sends how many containers each place has and the most common items in them.
mcbi.ai does not keep those. The mod never sends your player name, your items' custom names, or the
enchantments on items you carry or keep in other containers.

## World history

The mod saves a history of each world you play in on your computer. For single-player, it is in
`mcbi/journal/` in the world's save folder. For a server or Realm, it is in `mcbi/journal/` in your
game folder. It saves:

- every chunk loaded around you and the biomes in it
- structures that reach those chunks or that your explorer maps show, in single-player only, and
  structures you find with `/locate structure`, on servers too
- where and when you die, and what killed you. On a server, that is the last hit the server told the
  game about.
- where you leave and arrive when you go through a nether portal, and which portals you starred
- a small picture of each nether portal you hold still in front of. It shows only the world, without
  your hand, chat or the rest of the interface.
- how long you spend in each chunk, not counting time paused in single-player
- where you go: your position each time you are 8 blocks from the last one, change
  dimension or teleport
- the world's name and Minecraft version, and in single-player its seed
- when you start and stop playing, and how long the game was paused
- the trades of each villager whose trade screen you open: who it is, where it stands and what it
  offers. Not wandering traders.
- whether such a villager is still where it was last seen, and where it went
- which containers you place, and their kind, and which you put an item into
- what is inside each container you open, including the shulker boxes and bundles in it, and your
  ender chest. On a server, a Realm or a world open to LAN, only containers you placed or put an
  item into, never one you only look into.

Portal pictures never leave your computer. Your ender chest is sent when you ask a question. The rest
stays on your computer too, unless you are signed in with
[Sync history with mcbi.ai](#sync-history-with-mcbiai) on. Type `/mcbi history` to see how much is
saved for the world you are in, and where.

To pause world history, type `/mcbi settings`, set "World history" to Paused and press Done. You keep
everything already saved, and nothing new is added until you turn it back on.

## Sync history with mcbi.ai

Get your world history on any computer you sign in on, and ask BlockGPT about your world on mcbi.ai.
Syncing is on once you sign in, unless you turn it off when you approve the sign-in or in the
settings. The mod sends your history, never your world files. With your sign-in, it sends for each
world you play in:

- the world's name, its Minecraft version, whether it is single-player, a server or a Realm, and in
  single-player its seed
- an id for the world: a random one kept in the save folder, or the server's address or the Realm's id,
  with a number after it once you start a new history
- a random id for your computer
- each chunk loaded around you, with its biomes, and the time you spent in it
- your position over time, one point each time you are 8 blocks from the last, change dimension or
  teleport
- the structures found, your deaths, your trips through nether portals and the portals you
  starred
- the names BlockGPT gave your favorite places
- when you start and stop playing, and how long the game was paused
- the villager trades you opened, with who each villager is and where it stands, and whether it is
  still where it was last seen, and where it went
- what your ender chest held when you opened it, and when that was: each item with its count,
  enchantments and potion, and what the shulker boxes and bundles in it held. Custom names are left
  out.

The first sync sends everything already saved for the world, even from before you signed in. After
that, it sends what is new at most once a minute and when you leave the world. Your other containers,
what is in them and your portal pictures are not stored on mcbi.ai.

What is synced can change without notice. The current list is at https://mcbi.ai/privacy.

When you open a world, the mod downloads what you did there on your other computers and adds it to the
history on this one.

BlockGPT also names your favorite places, at most once a day for each world. The mod checks for places
without a name when you open a world, every 10 minutes while you play, and when you list your favorite
places. To name them, it sends each place's dimension, the time you spent
there, how many containers of each kind stand there, the 20 most common items in them with their
counts, its biomes and its kinds of structure. On a server or Realm, only containers you placed or
put an item into count. For a container you placed and have not opened, only its kind is sent.
mcbi.ai does not keep these.

To stop syncing, turn it off in the settings or sign out. What is already on mcbi.ai stays until you
delete it. "Delete this history from mcbi.ai" in the settings deletes the history of the
world you are in from mcbi.ai, for every computer. Your Minecraft world stays. "Sync again" starts
sending it again.
