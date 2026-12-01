# TierTags (Fabric, Minecraft 26.2)

Shows player tiers from **MCTiers**, **PvPTiers**, **SubTiers**, **MCPVP**, **PvPHQ** and **GoatTierList**.

## Features
- **Nametags:** the player's best tiers around their name, plus their region:
  `HT1 [sword] Name LT2 [mace] EU`
  Same gamemode is only shown once. Active tiers come before retired ones; retired tiers show as `RHT1`/`RLT2`.
  MCPVP and PvPHQ also have mid tiers (`MT1`), ranked between HT and LT.
- **Tab list:** the same tags next to every name in the player list.
- **Server nametags:** servers that draw their own nametags with text displays get the tags too.
- **Cracked / offline-mode servers:** players are looked up by name, so GoatTierList always works
  and the other lists work if the name belongs to a real account.
- **Nicks (only you see them):** show a player under another name, e.g. Zyphory as ItzRealMe.
  Their nametag, tab list entry, scoreboard lines, chat messages and server nametags all show the nick,
  with the nick's tiers and the nick's skin. Commands and chat you send with the nick go out with the real name,
  so `/duel ItzRealMe` duels Zyphory and `/msg ItzRealMe` messages him.
  `/tnick <player> <nick>`, `/tunnick <player>`, `/tclearnicks` (or `/tiertags nick|unnick|nicks|clearnicks`), or the Nicks settings page.
- **Icon styles:** MCTiers, PvPTiers or Classic gamemode icons.
- **Water color:** General → Water. "Texture only" removes the biome's blue tint, so a red water
  resource pack shows bright red in every biome; "Custom" tints all water with a color you pick.
- **`/tiers <player>`:** profile screen with a tab per tierlist. Hover a ranking for details.
- **Settings:** in **Mod Menu** (TierTags → config button) or with **`/tiertags`**.

## Settings
| Page | Options |
|---|---|
| General | Enabled, Nametags, Tab list, Server nametags, Cracked lookup, Refresh all tiers, Water color |
| Sources | Turn MCTiers / PvPTiers / SubTiers / MCPVP / PvPHQ / GoatTierList on or off |
| Display | 1 or 2 tags, one fixed gamemode or the best, icons, region (off/left/right), brackets, bold, retired tiers, source letter (M/P/S/MP/HQ/G), tierlist logo, icon style (MCTiers / PvPTiers / Classic) |
| Nicks | Nicks on/off, swap names in chat, send real names in commands, nick skins, add/remove nicks |
| Tier colors | Every tier (HT/MT/LT 1-5, tier 6), retired and brackets. Click one to open the color picker: RGB sliders, hex code, 16 presets, random and default |
| Regions | Same color picker for every region (NA, EU, SA, AS, AU, OC, ME, AF) |

A live preview at the bottom of the screen shows how a nametag will look. Settings are saved to
`config/tiertags.json`.

## Install
Requires Fabric Loader 0.19.3+, **Fabric API**, and Java 25. **Mod Menu** is optional (20.x for 26.2).
The 1.21.11 version is on the `nicks-and-icon-styles` branch.
Drop the jar and Fabric API into `.minecraft/mods`.

## Build
Push to GitHub: the included workflow builds it and publishes the jar on the **Releases** page.
Or locally with JDK 25: `./gradlew build` (jar in `build/libs/`).

## APIs used
- `https://mctiers.net/api/v2/profile/<uuid>`
- `https://pvptiers.com/api/profile/<uuid without dashes>`
- `https://subtiers.net/api/v2/profile/<uuid>`
- `https://www.mcpvp.com/tiers/data` (whole leaderboard, matched by UUID, refreshed every 10 minutes)
- `https://pvphq.com/api/v1/players/<uuid>`
- `https://goattierlist.zenvex.cloud/api/tiers` (whole list, matched by name, refreshed every 5 minutes)
- `https://api.mojang.com/users/profiles/minecraft/<name>` (name to UUID)

Results are cached for 15 minutes; failed requests retry after 1 minute.

## Credits
Tierlist logos are the sites' own icons, used to show where a tier comes from.
The PvPTiers and Classic gamemode icons (`textures/icons_pvptiers`, `textures/icons_classic`) are from
[PvPTiers/Tiers](https://github.com/PvPTiers/Tiers), licensed under GPL-3.0 (see NOTICE).
Gamemode icons are from [TierTagger](https://github.com/mctiers-dev/TierTagger)
(MPL-2.0, (c) MCTiers). Not affiliated with any of the tierlists.
