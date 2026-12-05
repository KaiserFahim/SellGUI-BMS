package me.aov.sellgui.hooks;

import me.aov.sellgui.SellGUIMain;
import me.aov.sellgui.api.SoldItem;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

/** Adapter for the supplied PixelProfiler source. Never copies or writes its price files. */
public final class PixelProfilerHook {
    private final SellGUIMain main;
    private Plugin profiler;
    private Method from, parse, canonical, price, sellable, record, invalidate, restock, log;
    private Field shop, sales, tradeLog;
    private boolean ready;
    private long lastWarning;

    public PixelProfilerHook(SellGUIMain main) {
        this.main = main;
        try {
            profiler = Bukkit.getPluginManager().getPlugin("PixelProfiler");
            if (profiler == null || !profiler.isEnabled()) throw new IllegalStateException("PixelProfiler is not enabled");
            ClassLoader loader = profiler.getClass().getClassLoader();
            Class<?> key = loader.loadClass("org.illustro.pixelprofile.items.ItemKey");
            Class<?> book = loader.loadClass("org.illustro.pixelprofile.pricing.PriceBook");
            Class<?> manager = loader.loadClass("org.illustro.pixelprofile.shop.ShopManager");
            from = key.getMethod("from", ItemStack.class);
            parse = key.getMethod("parse", String.class);
            canonical = key.getMethod("canonical");
            price = book.getMethod("sellPrice", key);
            sellable = manager.getDeclaredMethod("sellable", ItemStack.class);
            sellable.setAccessible(true);
            restock = manager.getMethod("restockOnSale", key, int.class);
            shop = field("shopManager");
            sales = field("salesManager");
            tradeLog = field("tradeLogManager");
            Class<?> salesClass = loader.loadClass("org.illustro.pixelprofile.sales.SalesManager");
            record = salesClass.getMethod("record", String.class, UUID.class, String.class, long.class, double.class);
            invalidate = salesClass.getMethod("invalidateTop", String.class);
            log = loader.loadClass("org.illustro.pixelprofile.tradelog.TradeLogManager")
                    .getMethod("logSourced", UUID.class, String.class, String.class, double.class, String.class);
            if (shop.get(profiler) == null || sales.get(profiler) == null)
                throw new IllegalStateException("PixelProfiler shop and sales modules must be enabled");
            ready = true;
            main.getLogger().info("PixelProfiler live pricing and sale reporting connected.");
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn(e);
        }
    }

    private Field field(String name) throws ReflectiveOperationException {
        Field field = profiler.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    public static boolean active(SellGUIMain main) {
        return "pixelprofiler".equalsIgnoreCase(main.getConfig().getString("prices.calculation-method"));
    }

    public double price(ItemStack item) {
        double processedPrice = ProcessedGoodsBridge.price(item);
        if (processedPrice > 0) return processedPrice;
        if (!ready || profiler == null || !profiler.isEnabled() || item == null || item.getType().isAir()) return 0;
        try {
            if (shop.get(profiler) == null || sales.get(profiler) == null) return 0;
            if (!(boolean) sellable.invoke(null, item)) return 0;
            Object key = from.invoke(null, item);
            double value = key == null ? 0 : (double) price.invoke(null, key);
            return Double.isFinite(value) && value > 0 ? value : 0;
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn(e);
            return 0;
        }
    }

    public double price(String identifier) {
        if (!ready || !profiler.isEnabled() || identifier == null) return 0;
        String name = identifier.startsWith("VANILLA:") ? identifier.substring(8) : identifier;
        if (name.startsWith("MMOITEMS:")) name = "mi:" + name.substring(9).replace('.', ':');
        try {
            Object key = parse.invoke(null, name);
            double value = key == null ? 0 : (double) price.invoke(null, key);
            return Double.isFinite(value) && value > 0 ? value : 0;
        } catch (ReflectiveOperationException | RuntimeException e) { warn(e); return 0; }
    }

    public void sold(Player player, List<SoldItem> items, double total) {
        if (!ready || !profiler.isEnabled()) return;
        if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Sales must be reported on the server thread");
        try {
            Object salesManager = sales.get(profiler);
            Object shopManager = shop.get(profiler);
            List<String> details = new ArrayList<>();
            for (SoldItem item : items) {
                Object key = from.invoke(null, item.getItemStack());
                if (key == null) continue;
                String name = (String) canonical.invoke(key);
                if (salesManager != null) {
                    record.invoke(salesManager, name, player.getUniqueId(), player.getName(), (long) item.getAmount(), item.getTotalPrice());
                    invalidate.invoke(salesManager, name);
                }
                if (shopManager != null) restock.invoke(shopManager, key, item.getAmount());
                details.add(item.getAmount() + "x " + name);
            }
            Object logger = tradeLog.get(profiler);
            if (logger != null) log.invoke(logger, player.getUniqueId(), player.getName(), "sellgui", total, "sold " + String.join(", ", details));
        } catch (ReflectiveOperationException | RuntimeException e) { warn(e); }
    }

    private void warn(Exception e) {
        long now = System.currentTimeMillis();
        if (now - lastWarning < 30000) return;
        lastWarning = now;
        main.getLogger().log(java.util.logging.Level.SEVERE,
                "PixelProfiler integration failed; unavailable prices are NOT replaced with other prices. Check the compatible PixelProfiler build.", e);
    }
}
