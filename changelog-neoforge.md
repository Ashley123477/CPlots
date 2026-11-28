# CPlots changelog (CurseForge "What's new")
# `./gradlew publishMods` uploads the body of the "## <version>" section matching mod_version.

## 1.0.2
First NeoForge 1.21.1 release. Requires CEconomy 1.0.4 or newer.

- Ported to NeoForge 1.21.1.
- Plots are now saved with the world: protection, tenants and rent survive restarts and unloaded chunks, and rent keeps counting down in real time.
- New admin commands: `/cplots plots maintenance pause|resume|status` to freeze rent and resets, `/cplots plots rent get|add|addat` to adjust rent, and `/cplots plots recover` to restore a plot from its automatic pre-reset backup.
- Tenants inherit CEconomy bank and trading post access while they rent a plot; plot resets leave banks and trading posts alone.
- Rent payments are refunded if anything goes wrong, so money is never lost.
- Optional plot definitions from Google Sheets or a CSV link, with `/cplots plots reload`.
- Plot boundaries show with F3+B, with client settings under Mods > CPlots > Config.
- Water, lava and modded fluids stay inside residential and commercial plots (can be turned off in the config).
- Trading posts can be used by anyone; configuring and breaking them is still protected.
- Creative-mode players bypass plot rules without needing OP.
- Much stronger protection: fire spread, Endermen, hoppers, farmland trampling, harmful potions, pistons, buckets, explosions, mob griefing, and every kind of projectile.
- Actions nobody owns are now protected against too: redstone or dispenser TNT, dispensed arrows, potions and fire charges can't hurt players outside PvP zones or damage protected plots, and their explosions no longer knock protected players around.
- Dispensers can no longer put TNT, fire, spawn eggs, armor stands, boats, minecarts, shulker boxes or heads into protected plots.
- Pets count as their owner for PvP and protection rules.
- Create deployers can't reach into a plot from outside it, and pistons now work inside their own plot.
- PvP only happens where both players stand in PvP zones; optional warning or penalty for logging out in a PvP zone.
- A plot can't be rented while its automatic reset is still pending.
- Mine Generator fills large mines gradually without lag, and warns when its outer layer slot is empty.
- Plot resets keep paintings, item frames, mounts and equipment intact.
- Optional support for FTB Teams, Corpse, TaCZ (guns respect plot rules) and Create.

Upgrading a 1.20.1 world: back up first, and copy `config/cplots/RegionTeams.json` and `PlayerData.json` into `<world>/data/cplots/` before the first launch.

## 1.0.1
Updated to support Create 6+
