+ Runs on Spigot 1.20.1 and Forge hybrids like Mohist.
  + Paper 26.x servers keep working with the same jars.
  + Some newer-version features are unavailable on older servers.
  + Long gradient scoreboard titles no longer error on Spigot.
+ Fixed an alias error when unloading OpenDonut with PlugMan.
+ Crate currencies have singular and plural names.
  + Set them under types.<TYPE>.display in crates.yml.
+ /god, /fly and /notarget now toggle offline players too.
+ Works alongside OpenDuels without interfering with duels.
  + Duel hits no longer combat-tag players.
  + God mode, /togglepvp, teams and explosion toggles allow duel damage.
  + Duel respawns stay in the arena, without spawn or RTP.
  + Staff /fly and double jump stay off during duels.
  + Auto gg never speaks for dueling players.
  + /back never sends players into a duel arena.
  + Duels earn no bounties, karma, progression or stats.
  + Teleports and TPA requests refuse dueling players.
+ All menu, item and prompt text is editable in messages.yml.
  + Find it under the new menus: section.
+ Database settings moved to their own database-config.yml.
  + Existing servers have them moved over automatically.
+ Collection levels also pay XP and collection points.
+ Shift right-click to collect a category or collection's rewards.
  + Or use /collections collect <all|daily|category|collection>.
+ Added daily collection goals, new each midnight UTC.
  + Ten goals like mining cobblestone or walking.
+ Added /collectionshop to spend collection points.
  + Buy money, armor trims, sniffer eggs and XP bottles.
  + Armor trims cost 500, 1,000 or 2,000 points.
+ Collection settings moved to their own collections.yml.
  + Existing servers have them moved over automatically.
+ Clearer /togglepvp messages showing the PVP change.
+ Added /donutdb migrate to switch between SQLite and MySQL.
  + Copies all data, then updates database-config.yml.
  + Switches over right away, no restart needed.
