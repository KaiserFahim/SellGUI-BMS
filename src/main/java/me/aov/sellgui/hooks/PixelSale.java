package me.aov.sellgui.hooks;

import me.aov.sellgui.SellGUIMain;
import me.aov.sellgui.api.SoldItem;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.ToDoubleFunction;

/** A single quote is used for payout, removal and reporting. Runs only on the server thread. */
public final class PixelSale {
    private static final Set<UUID> SELLING = new HashSet<>();
    private PixelSale() {}

    public static List<SoldItem> sell(SellGUIMain main, Player player, Inventory inventory,
                                     BiPredicate<Integer, ItemStack> allowed, ToDoubleFunction<ItemStack> quote) {
        if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Inventory sales require the server thread");
        if (!SELLING.add(player.getUniqueId())) return List.of();
        try {
            Map<Integer, ItemStack> originals = new LinkedHashMap<>();
            List<SoldItem> lines = new ArrayList<>();
            int size = inventory instanceof PlayerInventory ? inventory.getStorageContents().length : inventory.getSize();
            double total = 0;
            for (int slot = 0; slot < size; slot++) {
                ItemStack item = inventory.getItem(slot);
                if (item == null || item.getType().isAir() || !allowed.test(slot, item)) continue;
                double unit = quote.applyAsDouble(item);
                double value = unit * item.getAmount();
                if (!Double.isFinite(value) || unit <= 0 || value <= 0) continue;
                originals.put(slot, item.clone());
                lines.add(new SoldItem(item, item.getAmount(), unit, value));
                total += value;
            }
            if (lines.isEmpty() || !Double.isFinite(total)) return List.of();
            // Reserve the exact stacks before calling the economy provider (which can fire events).
            originals.keySet().forEach(slot -> inventory.setItem(slot, null));
            boolean paid = false;
            try {
                var response = main.getEcon().depositPlayer(player, total);
                paid = response != null && response.transactionSuccess();
            } finally {
                if (!paid) {
                    originals.forEach((slot, item) -> {
                        if (inventory.getItem(slot) == null || inventory.getItem(slot).getType().isAir()) inventory.setItem(slot, item);
                        else player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
                    });
                }
            }
            if (!paid) {
                player.sendMessage("§cPayment failed. Your items were returned.");
                return List.of();
            }
            main.getPixelProfilerHook().sold(player, lines, total);
            return List.copyOf(lines);
        } finally { SELLING.remove(player.getUniqueId()); }
    }

    public static double total(List<SoldItem> lines) {
        return lines.stream().mapToDouble(SoldItem::getTotalPrice).sum();
    }
}
