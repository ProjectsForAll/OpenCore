+ Runs on Spigot 1.20.1 and Forge hybrids like Mohist.
  + Paper 26.x servers keep working with the same jars.
  + Some newer-version features are unavailable on older servers.
  + Long gradient scoreboard titles no longer error on Spigot.
+ Fixed an alias error when unloading OpenCore with PlugMan.
+ OpenCore-Libs is gone; OpenCore never needed it.
  + Delete OpenCore-Libs or OpenDonut-Libs from plugins.
+ /opencore reload shows a colored message with reload time.
+ Added /opencore admin permissions list to see every permission.
  + Needs opencore.commands.admin.permissions.default and .list.
+ Added /opencore admin permissions gui for LuckPerms groups and players.
  + Click a permission to set it true, false or unset.
  + Needs opencore.commands.admin.permissions.default and .gui.
+ Crate currencies have singular and plural names.
  + Set them under types.<TYPE>.display in crates.yml.
+ /god, /fly and /notarget now toggle offline players too.
+ /fly now toggles reliably and accepts true or false.
  + Toggles from whether you can fly right now.
  + Enabling lets you fly without launching you up.
  + Tells you when flight is already on or off.
+ /god toggles again instead of WorldGuard's /god.
  + Removed /ungod; /god turns it off.
+ All menu, item and prompt text is editable in messages.yml.
  + Find it under the new menus: section.
+ PlaceholderAPI placeholders work in every messages.yml message.
  + %opencore_...% placeholders work there too.
+ Currency messages share one format, like "You have 10 Shards."
  + Credits, Karma and Collection Points use their config colors.
  + Each currency has a color under colors: in config.yml.
+ Messages use the same colors and punctuation throughout.
+ Fixed /togglepvp showing a stray 8 after player names.
+ /help, /guide, /rules, /media and /store menus show placeholders.
  + Use %opencore_server_name_display% and PlaceholderAPI placeholders.
+ Database settings moved to their own database-config.yml.
  + Existing servers have them moved over automatically.
+ Feature switches moved to their own features.yml.
  + Sub-features nest under their feature, like rtp > nether.
  + Old switches in config.yml move over on startup.
+ Collection levels also pay XP and collection points.
+ Shift right-click to collect a category or collection's rewards.
  + Or use /collections collect <all|daily|category|collection>.
+ /coll now opens collections, like /col.
+ Added daily collection goals, new each midnight UTC.
  + Ten goals like mining cobblestone or walking.
+ Added /collectionshop to spend collection points.
  + Buy money, armor trims, sniffer eggs and XP bottles.
  + Armor trims cost 500, 1,000 or 2,000 points.
+ Collection settings moved to their own collections.yml.
  + Existing servers have them moved over automatically.
+ Clearer /togglepvp messages showing the PVP change.
+ Fixed teammates being unable to hurt each other in duels.
  + Set more worlds under teams.pvp-worlds in config.yml.
+ Players with PVP off are never combat-tagged.
  + Lands combat tags are removed for them too.
+ Added /donutdb migrate to switch between SQLite and MySQL.
  + Copies all data, then updates database-config.yml.
  + Switches over right away, no restart needed.
+ Added vote rewards through NuVotifier or azuvotifier.
  + Set rewards in the new voting.yml.
  + Give commands, items, EXP or any currency per vote.
  + COMMAND_PLAYER runs as the voter, COMMAND_CONSOLE from the console.
  + Set require-online: false to not wait for offline voters.
    + Console commands, like broadcasts, then run right away.
    + Other rewards are dropped if the voter is offline.
  + The console logs each vote, and says if rewards wait.
  + Offline players get their rewards when they next join.
+ Added vote parties, every 10 votes by default.
  + Reward everyone online, plus the last voter.
  + Set them under vote-party: in voting.yml.
  + See the progress with /voteparty.
  + Change the count with /votepartyadmin <set|add|remove> <count>.
    + The party itself starts on the next vote.
    + Needs opencore.commands.votepartyadmin.default, which operators have.
  + Existing voting.yml files need that section added.
+ Added /vote, a menu that sends the voting link.
  + Set the link under link: in voting.yml.
  + Edit the menu in guis/votegui.yml.
  + It replaces any vote alias in aliases.yml.
  + Needs opencore.commands.vote.default, which everyone has.
+ Added vote placeholders for PlaceholderAPI and OpenCore text.
  + %opencore_voteparty_count_current% and %opencore_voteparty_count_needed% show party progress.
  + %opencore_voteparty_player_last_username% shows the latest voter.
  + %opencore_voteparty_player_ago_<n>_username% shows earlier voters; 1 is the latest.
  + %opencore_voteparty_service_last% shows the latest voting site.
  + %opencore_voting_link% shows the link set in voting.yml.
  + Use %current% and %needed% in voting.yml rewards too.
  + Change player votes with /voteadmin <player> <set|add|remove> <count>.
    + Erase them all with /voteadmin <player> wipe.
    + Rewards and the vote party count stay the same.
    + Needs opencore.commands.voteadmin.default, which operators have.
  + Vote history starts with votes received after updating.
+ Added /pling to play an alert sound for a player.
  + Usage: /pling (player) (volume) (pitch).
  + Sound, category, volume and pitch set in config.yml.
  + Needs opencore.commands.pling.default; .others for other players.
+ Survival features stay out of OpenDungeons dungeons.
  + Works with OpenDungeons, the renamed DungeonQuest.
  + Players spectating a run are covered too.
  + God mode, no-target, flying and double jump are off.
  + Teleports and TPA into or out of dungeons are refused.
  + Dungeon deaths and kit items never reach /back or backups.
+ Permissions are now opencore.*, old donut* permissions still work.
  + For example, donuthomes.5 is now opencore.homes.5.
  + Wildcards like donutsmpcore.* keep working too.
  + Old negated permissions still block, e.g. -donutrtp.use.
+ /enchant, /repair and /rename are no longer open to everyone.
  + Grant opencore.commands.<command>.default to allow one.
+ Permissions renamed to opencore.commands.<command>.<sub> and opencore.<feature>.<sub>.
  + Old opencore.* names still work, e.g. opencore.rtp.use.
  + Each command has its own node, e.g. opencore.commands.anvil.default.
  + /opencore admin permissions list shows every node.
+ MythicMobs kills no longer count toward vanilla slayer tracks.
+ Slayer tracks can be set up for MythicMobs mobs.
  + Add them under slayer.mythic-mobs.tracks in config.yml.
+ Added /slayer collect to claim slayer rewards at once.
  + Use /slayer collect <category> or /slayer collect all.
+ Default colors use &#RRGGBB, readable through PlaceholderAPI.
  + Existing configs with #RRGGBB keep working.
+ Credit shop ranks can have a time limit.
  + Set it in /creditseditor, e.g. 1m for one month.
  + Default is none, so ranks stay permanent.
+ /creditseditor accepts rank group names like vip+.
+ Credit shop packages can be marked owned by a permission.
  + Owners see it as owned and cannot rebuy it.
+ /gift can gift credit shop packages too.
  + Gift counts show in %opencore_gifts_packages%.
  + New ranks start at the lowest unused tier.
+ Players get one buy order slot by default.
  + opencore.orders.limit.<n> sets a player's slot count.
  + Orders hold their slot until items are collected.
+ /rtp now spends an RTP charge each use.
  + Everyone gets one charge, refilling after 10 minutes.
  + Change the refill time with rtp.charges.refresh.
  + opencore.rtp.charges.max.<n> gives more charges.
+ /rtp can return you to your last location.
  + Asks when you have been in that world before.
  + Returning uses no RTP charge or cooldown.
  + Choose Continue to RTP for a random spot.
+ Bore tools now break a full 3x3x3 around the block.
  + They break any block type, not just stone or dirt.
  + Blocks the tool can't harvest still drop their items.
  + Veinmining on a bore follows veins through the bored area.
+ Added the Woodchopper Axe to the tool crate.
  + Fells the whole tree in one break.
  + Each charge fells one tree, up to 256.
+ Added /charges to recharge bore and woodchopper tools.
  + Click a tool from your inventory, or recharge all.
  + 1 shard buys 10 charges, rounded up per tool.
+ Bore and woodchopper tools no longer turn plain when empty.
  + At 0 charges they break single blocks until recharged.
  + Fixed empty bores destroying blocks without dropping them.
+ /healplate now charges only for missing charges.
  + 1 shard buys 10 charges, rounded up per piece.
  + Set prices with charges-per-shard in config.yml.
+ Extra blocks from bore, veinmining and woodchopper cost nothing.
  + No extra tool durability, hunger or saturation used.
  + Their drops land on the block you broke.
+ Veinmining and replanting now spend one use per break.
  + A whole vein or crop field costs one use.
  + Veinmining grants 512 uses per level.
  + Older veinmining tools are capped to the new limit.
+ Worn-off veinmining or replanting keeps the tool's other enchants.
+ Auto GG no longer fires in dungeon and duel worlds.
  + Deaths there get no auto GG.
  + Players there are never picked to say it.
+ Type [item] in chat to show your held item.
  + Hover it to see enchantments, lore and durability.
  + On by default in Essentials, off in Simple and Lobby.
  + Turn it on or off with chat.item.enabled in config.yml.
+ Saying a player's name or nickname in chat pings them.
  + They hear a flute note.
  + The name shows in green italics.
  + Turn sound notifications off in /settings to mute it.
  + Change the look and sound under chat.ping in config.yml.
+ Added %opencore_tag_<tag-id>% to show any tag's display.
+ Added /transferpet <player> to give away your pets.
  + Look at the pet, then run it.
  + Admins can add -force to transfer anyone's pet.
  + The new owner can be offline.
+ Removed /withertoggle and /explosiontoggle for now.
  + Wither and explosion rules remain in /serversettings.
+ Click an item in a /recipes recipe to view its recipe.
  + Items with several recipes let you pick one.
+ Added /lastonline to see who logged off most recently.
  + Players online now come first, by longest session.
  + Offline players follow in a paged menu, newest first.
  + /lastonline -chat prints the top 10 in chat.
+ Fixed player names missing from menus with PlaceholderAPI installed.
+ Fixed blank item names in menus, like the RTP menus.
  + Affected menu files missing sections added by updates.
+ Added /compact to turn your items into blocks.
  + Works on ingots, nuggets, gems, wheat, coal and more.
  + Renamed or special items are left alone.
  + /condense does the same.
+ Added /uncompact to turn held blocks back into items.
  + /uncondense does the same.
+ Both are operator-only until you grant their permissions.
  + opencore.commands.compact.default
  + opencore.commands.uncompact.default
+ /i now lists and gives modded items on Youer and Mohist.
  + Use names like create:brass_ingot, or just type brass.
  + The item list refreshes itself in the background.
+ Added /give <player> <item> (amount), with the same item list.
  + Replaces Minecraft's /give; selectors and item data still work.
  + Needs opencore.commands.give.default.
+ Make your own menus in the new custom-guis folder.
  + Start one with /customgui create <gui>.
  + Apply edits with /customgui reload.
    + The console lists any mistakes in your files.
  + Open one for anyone with /customgui open <gui> (player).
  + Give each menu its own commands and permission.
  + Buttons run commands, charge money or open other menus.
    + They use the same lines as aliases.yml.
  + Show items only to players meeting a permission or condition.
  + Needs opencore.commands.customgui.default, which operators have.
+ OpenCore placeholders work in aliases without PlaceholderAPI.
