# SellGUI with PixelProfiler live pricing

This is a local SellGUI fork for the supplied PixelProfiler source, not an official SellGUI release.
PixelProfiler source and configuration were not modified.

Upstream: https://github.com/NguyenSonhoa/SellGUI
Branch: `v3.1`, commit `17e3dceb5cf7f27bbdd71c7ecfc47500e7383a95`.
The downloaded source declares version 3.1.8. This build is `3.1.8-pixelprofiler.1`.

## Why a modified jar

The upstream source has a price-provider API but no PixelProfiler provider. Its GUI,
placeholder and packet-lore paths can use stored item prices before that provider,
and autosell does not notify the provider of completed sales. Configuration alone
cannot reliably supply PixelProfiler prices and feed its demand statistics.

## Install

1. Stop the server and back up any existing `plugins/SellGUI` directory and jar.
2. Replace the existing SellGUI jar with `SellGUI-3.1.8-pixelprofiler.1.jar`.
   Do not install two SellGUI jars. This replaces SellGUI, not PixelProfiler.
3. Keep the supplied/current compatible PixelProfiler installed with its shop and sales
   modules enabled. Install Vault, a Vault economy provider, and NBTAPI. Install
   PacketEvents for worth lore. MMOItems/MythicLib are needed for MMOItems templates.
   Use Java 21 and a compatible Paper server; compilation targets the upstream
   Paper 1.21.11 API. Other server versions have not been verified.
4. A fresh SellGUI folder gets the included configuration automatically. If preserving
   an existing folder, merge these values into `plugins/SellGUI/config.yml`:

   ```yaml
   prices:
     calculation-method: pixelprofiler
     nbt-pricing: false
   general:
     add-worth-lore: true
     check-updates: false
   performance:
     cache-prices: false
     async-calculations: false
   use-essentials-price: false
   use-shopguiplus-price: false
   ```

   Merge keys into existing sections rather than appending duplicate YAML sections.
5. Start the server. Look for `PixelProfiler live pricing and sale reporting connected.`
   A hook error disables pricing instead of falling back to another price source.
   Restart after changing plugin jars; do not use a plugin hot-loader.

## Commands and menus

- `/sellgui` — mixed-item sell GUI.
- `/sellgui fishing` — the included fish menu.
- `/sellall`, then `/sellall confirm` — sell eligible storage-inventory items.
- `/autosell` — optional automatic selling; each player enables global and per-item toggles.
- `/sellgui reload` — reload SellGUI layout/configuration.
- `%sellgui_pricehand%` and `%sellgui_pricehandfull%` — available with PlaceholderAPI.

Use `/sellgui:sellgui` and `/sellgui:sellall` if another plugin owns the short command.
Permissions are the upstream `sellgui.use`, `sellgui.sellall`, `sellgui.autosell`, and
`sellgui.menu.<name>` nodes. Menu permissions and allowed/denied filters are retained.
Add menus under `plugins/SellGUI/gui/sell_menus/` using the included examples.
GUI layouts are SellGUI layouts; PixelProfiler's DeluxeMenus-style shop layouts are
not imported. PixelProfiler supplies item identity, eligibility, and sell prices.

The included fishing menu has `exclusive: false`, so fish can also be sold in the
default menu and `/sellall`. Existing menu files are preserved: change an old
`exclusive: true` if you want the same behavior.

## Price and sale behavior

All quotes call PixelProfiler's loaded `PriceBook.sellPrice(ItemKey)`:

1. Explicit `prices.yml` override.
2. Live dynamic market price.
3. PixelProfiler shop base sell price.
4. No valid price means no sale.

Your supplied `prices.yml` contains overrides for many items, including diamond.
Those overrides win even though `dynamic_pricing.yml` enables the market. This build
deliberately follows PixelProfiler's actual implementation. Removing an override is
a separate server pricing decision; this integration does not edit it.

Market ticks are read live, without a SellGUI price cache. Reload PixelProfiler after
editing its files, using its own reload commands. Worth packets and open GUI totals
refresh every five seconds. Final confirmation always recalculates current prices;
preview totals are estimates, not a locked quote. PacketEvents is required for lore.

The adapter calls PixelProfiler's own `ShopManager.sellable` and `ItemKey.from`,
preserving plain-vanilla checks and its modified-MMOItems restriction. It does not
sell renamed/enchanted/custom items as ordinary materials. Filled shulker boxes and
their contents are not sold wholesale; remove items and sell the eligible stacks.
Sell-all/autosell leave armor and offhand slots untouched.

Vault pays money once. After payment succeeds, the adapter records each sold item's
actual quantity and revenue in PixelProfiler SalesManager, invalidates its leaderboard
cache, replenishes any player-supplied shop stock, and writes a sourced trade-log entry.
This supplies demand data to the existing market engine. Failed payments restore items
and produce no sales records. No second payout is made by PixelProfiler.

The money economy must be the same Vault economy that PixelProfiler uses for money.
Gem/internal-currency payouts are not implemented by this SellGUI integration.

SellGUI bonuses, multipliers, evaluation prices, NBT worth and local price files do not
override PixelProfiler prices in this mode. Price setter/evaluation commands explain
that prices must be edited in PixelProfiler. Autosell settings list live-priced vanilla
items and eligible custom items currently held by the player; held MMOItems can then
be toggled for later automatic sales.

## Compatibility and verification

The adapter uses reflection so no PixelProfiler jar is embedded or rebuilt. The supplied
PixelProfiler has no public getters for its shop/sales/trade-log managers and its
sellability check is package-private. Consequently this build depends on those named
fields/methods remaining compatible. Incompatible or disabled PixelProfiler instances
return no sell price and log an error. A restart is required after fixing a failed hook.

Automated tests cover live quote changes, invalid/restricted prices, disabled modules,
exact sale reporting, stock updates, failed/throwing economy restoration, slot exclusions,
and prevention of asynchronous inventory transactions. They use mocks of the external
APIs; they do not replace an actual Paper-server integration test.

Before using it for players, test on a staging server:

1. Compare a plain item against `/pisellhand`/PixelProfiler's shown price and sell 1 and 64.
2. Test `/sellall confirm`, both GUI menus, and autosell with the same item.
3. Check the exact Vault balance increase, `/salestop`, trade log, and stocked shop count.
4. Change/reload a price and test again with a GUI already open. Check worth lore refresh.
5. Test an unpriced, renamed and modified MMOItem; they must stay with the player.
6. Test a failed economy deposit and verify items are returned without a recorded sale.

No live server was available in this workspace; this build has not been validated in game.

## Build

With JDK 21 and Maven 3.9+:

```text
mvn clean verify
```

Output: `target/SellGUI-3.1.8-pixelprofiler.1.jar`.
Test fixtures under `src/test` are never shipped in the runtime jar.
Upstream optional-plugin transitive dependencies are excluded where their full dependency
trees are unnecessary to compile SellGUI. The bundled ShopGUI+ API is still used only
for compilation, as in upstream. `libs/packetevents-spigot-2.11.2.jar` is the official
PacketEvents GitHub release, also used only for compilation (not shaded into SellGUI).
It avoids a stalled CodeMC API artifact download. Obtain the same file from
https://github.com/retrooper/packetevents/releases/tag/v2.11.2 if replacing the build inputs.
See `pom.xml` for the complete dependency list.
