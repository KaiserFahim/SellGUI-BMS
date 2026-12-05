package me.aov.sellgui.hooks;
import me.aov.sellgui.SellGUIMain;
import me.aov.sellgui.api.SoldItem;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.illustro.pixelprofile.pricing.PriceBook;
import org.illustro.pixelprofile.shop.ShopManager;
import org.illustro.pixelprofile.sales.SalesManager;
import org.illustro.pixelprofile.tradelog.TradeLogManager;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import java.util.*;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PixelProfilerHookTest {
    public static class ProcessedPlugin extends JavaPlugin {
        public double unitPrice(ItemStack stack) { return 0; }
    }
    static class Profiler extends JavaPlugin {
        private ShopManager shopManager;
        private SalesManager salesManager;
        private TradeLogManager tradeLogManager;
    }
    MockedStatic<Bukkit> bukkit;
    Profiler profiler;
    PixelProfilerHook hook;
    ItemStack item;
    @BeforeEach void setup() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
        PluginManager pm = mock(PluginManager.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pm);
        profiler = mock(Profiler.class);
        profiler.shopManager = mock(ShopManager.class);
        profiler.salesManager = mock(SalesManager.class);
        profiler.tradeLogManager = mock(TradeLogManager.class);
        when(profiler.isEnabled()).thenReturn(true);
        when(pm.getPlugin("PixelProfiler")).thenReturn(profiler);
        SellGUIMain main = mock(SellGUIMain.class);
        when(main.getLogger()).thenReturn(Logger.getAnonymousLogger());
        ShopManager.permitted = true;
        PriceBook.value = 7;
        hook = new PixelProfilerHook(main);
        item = mock(ItemStack.class);
        Material material = mock(Material.class);
        when(material.name()).thenReturn("DIAMOND");
        when(item.getType()).thenReturn(material);
        when(item.clone()).thenReturn(item);
    }
    @AfterEach void close() { bukkit.close(); }
    @Test void followsTheLivePriceWithoutCaching() {
        assertEquals(7, hook.price(item));
        PriceBook.value = 3.5;
        assertEquals(3.5, hook.price(item));
    }
    @Test void processedGoodsUseTheirExactPriceEvenWithoutTheProfiler() {
        ProcessedPlugin processed = mock(ProcessedPlugin.class);
        when(processed.isEnabled()).thenReturn(true);
        when(Bukkit.getPluginManager().getPlugin("BMSProcessedGoods")).thenReturn(processed);
        when(processed.unitPrice(item)).thenReturn(12.5);
        when(profiler.isEnabled()).thenReturn(false);
        assertEquals(12.5, hook.price(item));
    }
    @Test void invalidProcessedPricesFallBackToTheProfilerQuote() {
        ProcessedPlugin processed = mock(ProcessedPlugin.class);
        when(processed.isEnabled()).thenReturn(true);
        when(Bukkit.getPluginManager().getPlugin("BMSProcessedGoods")).thenReturn(processed);
        for (double value : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            when(processed.unitPrice(item)).thenReturn(value);
            assertEquals(7, hook.price(item));
        }
    }
    @Test void profilerRestrictionsWinOverAnyPrice() {
        ShopManager.permitted = false;
        assertEquals(0, hook.price(item));
    }
    @Test void invalidAndUnavailablePricesFailClosed() {
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, 0, -1}) {
            PriceBook.value = value; assertEquals(0, hook.price(item));
        }
        PriceBook.value = 500;
        when(profiler.isEnabled()).thenReturn(false);
        assertEquals(0, hook.price(item));
    }
    @Test void reloadUsesTheCurrentShopManager() {
        profiler.shopManager = null;
        assertEquals(0, hook.price(item));
    }
    @Test void recordsExactPaidAmountAndRestocksOnce() {
        Player player = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id); when(player.getName()).thenReturn("Test");
        hook.sold(player, List.of(new SoldItem(item, 4, 7, 28)), 28);
        verify(profiler.salesManager).record("DIAMOND", id, "Test", 4L, 28);
        verify(profiler.salesManager).invalidateTop("DIAMOND");
        verify(profiler.shopManager).restockOnSale(new org.illustro.pixelprofile.items.ItemKey("DIAMOND"), 4);
        verify(profiler.tradeLogManager).logSourced(id, "Test", "sellgui", 28, "sold 4x DIAMOND");
    }
}
