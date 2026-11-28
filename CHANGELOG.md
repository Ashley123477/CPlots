# Changelog

CPlots for Minecraft **1.21.1**, NeoForge, Java 21. Requires CEconomy.

## 1.0.2 - first NeoForge 1.21.1 release

Ported from the Forge 1.20.1 release (1.0.1). Requires CEconomy 1.0.4 or newer.

### Plots, rent and saving

- Plots are saved with the world: protection, tenants and rent survive restarts and unloaded chunks.
- Rent keeps counting down in real time.
- Rent payments are refunded if anything goes wrong, so money is never lost.
- A plot can't be rented while its automatic reset is still pending.
- Plot resets keep paintings, item frames, mounts and equipment intact.
- Optional plot definitions from Google Sheets or a CSV link, reloaded with `/cplots plots reload`.

### Admin commands

- `/cplots plots maintenance pause|resume|status` freezes rent and resets.
- `/cplots plots rent get|add|addat` adjusts a plot's rent.
- `/cplots plots recover` restores a plot from its automatic pre-reset backup.

### CEconomy integration

- Tenants get access to CEconomy banks and trading posts while they rent a plot.
- Plot resets leave banks and trading posts alone.
- Anyone can trade at a trading post; configuring and breaking it is still protected.

### Protection

- Much stronger protection: fire spread, Endermen, hoppers, farmland trampling, harmful potions, pistons, buckets, explosions, mob griefing and every kind of projectile.
- Actions nobody owns are protected against too: redstone or dispenser TNT, dispensed arrows, potions and fire charges can't hurt players outside PvP zones or damage protected plots, and their explosions no longer knock protected players around.
- Dispensers can't put TNT, fire, spawn eggs, armor stands, boats, minecarts, shulker boxes or heads into protected plots.
- Create deployers can't reach into a plot from outside it.
- Pistons work inside their own plot.
- Water, lava and modded fluids stay inside residential and commercial plots (can be turned off in the config).
- Creative-mode players bypass plot rules without needing OP.

### PvP

- PvP only happens when both players stand in PvP zones.
- Pets count as their owner for PvP and protection rules.
- Optional warning or penalty for logging out in a PvP zone.

### Client

- Plot boundaries show with F3+B, with client settings under Mods > CPlots > Config.
- The Mine Generator fills large mines gradually without lag, and warns when its outer layer slot is empty.

### Compatibility

- Runs on dedicated servers.
- Optional support for FTB Teams, Corpse, TaCZ (guns respect plot rules) and Create.

### Upgrading a 1.20.1 world

Back up first, then copy `config/cplots/RegionTeams.json` and `PlayerData.json` into `<world>/data/cplots/` before the first launch.
