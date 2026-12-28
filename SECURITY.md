# Security

This page says what MCBI BlockGPT sends and stores, and names the code that shows it, so you can
check it yourself. The [README](README.md#what-the-mod-sends) lists every detail the mod sends.

## What the mod does

| Statement | Where the code shows it | Test |
| --- | --- | --- |
| Requests go only to `https://mcbi.ai`. A developer can send them to their own computer instead with the Java option `-Dmcbi.address`. Any other address there is ignored. | [Site.java](src/main/java/ai/mcbi/net/Site.java) | [SiteTest.java](src/test/java/ai/mcbi/net/SiteTest.java) |
| All web requests come from two classes. Neither follows a redirect to another address. | [ModApi.java](src/main/java/ai/mcbi/account/ModApi.java), [OracleClient.java](src/main/java/ai/mcbi/ask/OracleClient.java) | None |
| A question sends the text you typed, your Minecraft version, the kind of dimension you are in, your position, the biome, the item in your main hand, how many of each item you carry, and what your ender chest held when you last opened it. When you are signed in, it also sends your sign-in and a random id for your computer. | [OracleClient.java](src/main/java/ai/mcbi/ask/OracleClient.java), [WorldDetails.java](src/main/java/ai/mcbi/share/WorldDetails.java), [PlayerDetails.java](src/client/java/ai/mcbi/share/PlayerDetails.java), [TokenHeaders.java](src/main/java/ai/mcbi/net/TokenHeaders.java) | [OracleClientTest.java](src/test/java/ai/mcbi/ask/OracleClientTest.java), [WorldDetailsTest.java](src/test/java/ai/mcbi/share/WorldDetailsTest.java), [EnderChestGameTest.java](src/gametest/java/ai/mcbi/gametest/EnderChestGameTest.java) |
| Of each item in your ender chest, only its id, count, enchantments, potion and what a shulker box or bundle holds are sent. Custom names are left out. | [SentItems.java](src/main/java/ai/mcbi/journal/SentItems.java), [SentItem.java](src/main/java/ai/mcbi/journal/SentItem.java) | [SentItemsTest.java](src/test/java/ai/mcbi/journal/SentItemsTest.java) |
| When the game starts, the mod asks mcbi.ai whether the world features need an account. When you are signed in, a second request checks your sign-in and carries it with the random id. | [AccountLink.java](src/client/java/ai/mcbi/account/AccountLink.java), [AccountClient.java](src/main/java/ai/mcbi/account/AccountClient.java) | [AccountRequestsTest.java](src/test/java/ai/mcbi/account/AccountRequestsTest.java) |
| Signing in sends your operating system and the random id. Signing out asks mcbi.ai to delete the sign-in it gave the mod. | [AccountLink.java](src/client/java/ai/mcbi/account/AccountLink.java), [AccountClient.java](src/main/java/ai/mcbi/account/AccountClient.java) | [AccountRequestsTest.java](src/test/java/ai/mcbi/account/AccountRequestsTest.java), [UnlinkingTest.java](src/test/java/ai/mcbi/account/UnlinkingTest.java) |
| Every request names the mod, its version and your Minecraft version. | [UserAgent.java](src/main/java/ai/mcbi/net/UserAgent.java), [Site.java](src/main/java/ai/mcbi/net/Site.java) | [UserAgentTest.java](src/test/java/ai/mcbi/net/UserAgentTest.java) |
| Apart from your ender chest, which every question sends, world history is sent only while you are signed in with "Sync history with mcbi.ai" on. | [WorldHistory.java](src/main/java/ai/mcbi/sync/WorldHistory.java), [SyncClient.java](src/main/java/ai/mcbi/sync/SyncClient.java) | [WorldHistoryTest.java](src/test/java/ai/mcbi/sync/WorldHistoryTest.java), [WorldSyncTest.java](src/test/java/ai/mcbi/sync/WorldSyncTest.java), [BackupGameTest.java](src/gametest/java/ai/mcbi/gametest/BackupGameTest.java) |
| That sync includes what is in your ender chest. What is in your other containers is not part of it, nor are the containers themselves. | [JournalFile.java](src/main/java/ai/mcbi/journal/JournalFile.java), [PendingLines.java](src/main/java/ai/mcbi/sync/PendingLines.java) | [WorldSyncTest.java](src/test/java/ai/mcbi/sync/WorldSyncTest.java), [BackupGameTest.java](src/gametest/java/ai/mcbi/gametest/BackupGameTest.java) |
| Naming your favorite places, which needs the same switch, happens while you play and when you list them, at most once a day for each world. It sends how many containers each place has and the counts of the 20 most common items in them. It never sends what is in your ender chest. | [PlaceNaming.java](src/client/java/ai/mcbi/places/PlaceNaming.java), [PlaceDetails.java](src/main/java/ai/mcbi/places/PlaceDetails.java) | [PlaceDetailsTest.java](src/test/java/ai/mcbi/places/PlaceDetailsTest.java), [PlaceNamesGameTest.java](src/gametest/java/ai/mcbi/gametest/PlaceNamesGameTest.java) |
| Your sign-in is stored as plain text in `.mcbi/accounts/` in your home folder, outside the game folder, in one file for each game folder. On Mac and Linux only your computer account can open it. On Windows it has the same access rules as your home folder. | [AccountFile.java](src/main/java/ai/mcbi/account/AccountFile.java), [StartupAccount.java](src/main/java/ai/mcbi/account/StartupAccount.java) | [AccountFileTest.java](src/test/java/ai/mcbi/account/AccountFileTest.java), [StartupAccountTest.java](src/test/java/ai/mcbi/account/StartupAccountTest.java), [SignInGameTest.java](src/gametest/java/ai/mcbi/gametest/SignInGameTest.java) |
| `mcbi/computer.json` in your game folder holds the random id for your computer, the path of the game folder, and the save folder of each single-player world you opened. The paths are never sent. They tell the mod when a game folder or a world was copied, and a copied game folder gets its own id. | [WorldIds.java](src/main/java/ai/mcbi/journal/WorldIds.java) | [WorldIdsTest.java](src/test/java/ai/mcbi/journal/WorldIdsTest.java), [StartupAccountTest.java](src/test/java/ai/mcbi/account/StartupAccountTest.java) |
| The mod never sees a Discord or Google password. You sign in on mcbi.ai in your browser and approve a code there, and mcbi.ai then gives the mod a token. | [AccountLink.java](src/client/java/ai/mcbi/account/AccountLink.java), [AccountClient.java](src/main/java/ai/mcbi/account/AccountClient.java) | [SignInGameTest.java](src/gametest/java/ai/mcbi/gametest/SignInGameTest.java) |
| The mod never writes the token or your questions to the log. Minecraft itself logs the chat it shows, which includes answers, and keeps the commands you type in `command_history.txt`. | [Credentials.java](src/main/java/ai/mcbi/account/Credentials.java), [ModApi.java](src/main/java/ai/mcbi/account/ModApi.java), [OracleClient.java](src/main/java/ai/mcbi/ask/OracleClient.java), [ExceptionText.java](src/main/java/ai/mcbi/net/ExceptionText.java) | [ExceptionTextTest.java](src/test/java/ai/mcbi/net/ExceptionTextTest.java), [AccountJsonTest.java](src/test/java/ai/mcbi/account/AccountJsonTest.java), [SignInGameTest.java](src/gametest/java/ai/mcbi/gametest/SignInGameTest.java) |
| Answers about your own world are made on your computer. Your question goes to mcbi.ai, which answers with the name of a lookup and what to look for. The mod does that lookup in your world history and shows the result in chat. It sends nothing back, except the details of favorite places that need a name, as described above. | [OracleJson.java](src/main/java/ai/mcbi/ask/OracleJson.java), [WorldAnswers.java](src/client/java/ai/mcbi/answers/WorldAnswers.java), [DeathLine.java](src/client/java/ai/mcbi/answers/DeathLine.java) | [WorldActionsGameTest.java](src/gametest/java/ai/mcbi/gametest/WorldActionsGameTest.java) |
| World history holds whether a villager whose trades you opened is still where it was last seen, and where it went. That is synced too. | [VillagerFollower.java](src/client/java/ai/mcbi/journal/VillagerFollower.java), [JournalFile.java](src/main/java/ai/mcbi/journal/JournalFile.java) | [VillagerTradesGameTest.java](src/gametest/java/ai/mcbi/gametest/VillagerTradesGameTest.java), [WorldSyncTest.java](src/test/java/ai/mcbi/sync/WorldSyncTest.java) |
| In single-player, the items your deaths left on the ground are followed in a file with the world history: their kind, place and age. It is never sent, and goes once the items are picked up or gone. | [DroppedItems.java](src/client/java/ai/mcbi/answers/DroppedItems.java), [DroppedItemsFile.java](src/main/java/ai/mcbi/answers/DroppedItemsFile.java) | [DroppedItemsFileTest.java](src/test/java/ai/mcbi/answers/DroppedItemsFileTest.java), [LastDeathGameTest.java](src/gametest/java/ai/mcbi/gametest/LastDeathGameTest.java) |
| World history holds which nether portals you starred. That is synced too. | [SettingsScreen.java](src/client/java/ai/mcbi/settings/SettingsScreen.java), [JournalFile.java](src/main/java/ai/mcbi/journal/JournalFile.java) | [SampleWorldTabsGameTest.java](src/gametest/java/ai/mcbi/gametest/SampleWorldTabsGameTest.java), [WorldSyncTest.java](src/test/java/ai/mcbi/sync/WorldSyncTest.java) |
| Small pictures of the nether portals you hold still in front of are saved with the world history on your computer, and never sent: not in the sync, and not with a question. "Remove picture" deletes the file. | [PortalPictures.java](src/client/java/ai/mcbi/pictures/PortalPictures.java), [PictureSaver.java](src/client/java/ai/mcbi/pictures/PictureSaver.java), [PictureFolder.java](src/main/java/ai/mcbi/pictures/PictureFolder.java) | [PortalPicturesGameTest.java](src/gametest/java/ai/mcbi/gametest/PortalPicturesGameTest.java) |
| On a server, with "Show on servers" on, the mod reads the blocks the server already sent your game, to estimate which structures they are from. It asks the server for nothing and sends the estimates nowhere. They are not saved. The setting is off until you turn it on, and a server can turn it off for its players. | [ServerEstimates.java](src/client/java/ai/mcbi/estimates/ServerEstimates.java), [StructureEstimator.java](src/main/java/ai/mcbi/estimates/StructureEstimator.java) | [ServerGameTest.java](src/gametest/java/ai/mcbi/gametest/ServerGameTest.java) |
| The jar contains no other libraries. Fabric API and Mod Menu are mods you install yourself. | [build.gradle](build.gradle) | None |
| The mod downloads and runs no code, and starts no other program. What mcbi.ai sends is read as text and data. The only actions an answer can ask for are lookups in your world history, opening the mod's own screen, and signing in or out. | The whole repository. The actions are in [OracleJson.java](src/main/java/ai/mcbi/ask/OracleJson.java) | None |

## What someone with your sign-in file could do

- They could ask BlockGPT questions as you, unlink the mod, and add to, download or delete a stored
  world if they know its ID. A server world's ID is the server's address, with a number
  after it, such as `#2`, once you start a new history there.
- They could not sign in to mcbi.ai, Discord or Google as you.
- To stop them, press Unlink on your mcbi.ai account page.

## What this repository can't prove

- What mcbi.ai does with what it receives. Its [privacy page](https://mcbi.ai/privacy) says what it
  keeps.
- What other mods do. Any mod you install can read the files your computer account can read, the
  sign-in file included.
- What a changed launcher or changed Java launch options do. Either can change how the mod runs.

## Check your download

From the first release after 0.2.0, GitHub signs a record of the workflow and commit that built each
jar. 0.2.0 and older jars have no record, so this check fails for them.

Install the [GitHub CLI](https://cli.github.com) and sign in to it with `gh auth login`. Then run
this in the folder with the jar. Replace `<version>` with the mod's version in both places, and
`26.4` with the end of your file's name:

```sh
gh attestation verify mcbi-<version>+26.4.jar \
  --repo lelandweeks/Minecraft-MCBI-BlockGPT-Mod \
  --signer-workflow lelandweeks/Minecraft-MCBI-BlockGPT-Mod/.github/workflows/release.yml \
  --source-ref refs/tags/v<version>
```

- `Verification succeeded!` means that this repository's release workflow built this exact file from
  the code at that version's tag. It does not say what the code does.
- `no attestations found`, or an HTTP 404 error, means that GitHub has no record for this file. It
  is 0.2.0 or older, was changed, or was built somewhere else.
- Any other error means that the check did not pass. Do not take it as a pass.

## Check the code with an AI

Use the tag that matches your version, since the `develop` branch holds code that is not released
yet. Replace `<version>` in this prompt:

```text
Review the Minecraft mod at
https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod/tree/v<version>

Read the source code. Do not rely on the README or SECURITY.md: check their
statements against the code and list any that are wrong.

Tell me:
1. Every address the mod can send data to, and what can change it.
2. Everything it sends, and when.
3. Every file it reads or writes outside its own folders.
4. How it stores my sign-in, and what someone with that file could do.
5. Whether it downloads code, starts other programs, or hides what it does.
6. What you could not check.

Name the file and line for each answer.
```

## Report a security problem

Use "Report a vulnerability" on the repository's
[Security tab](https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod/security), not a public
issue.
