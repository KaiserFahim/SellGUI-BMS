package me.aov.sellgui.hooks;
import me.aov.sellgui.*;
import me.aov.sellgui.commands.SellAllCommand;
import me.aov.sellgui.gui.SellMenuConfig;
import me.aov.sellgui.handlers.SellGUIPlaceholderExpansion;
import me.aov.sellgui.listeners.PacketEventsPacketListener;
import me.aov.sellgui.managers.PriceManager;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PriceRoutingTest {
    @Test void guiSellallApiPlaceholderAndLoreAllUseTheExactProfilerQuote() throws Exception {
        SellGUIMain main = mock(SellGUIMain.class);
        ItemStack item = mock(ItemStack.class);
        when(main.usesPixelProfiler()).thenReturn(true);
        when(main.pixelPrice(item)).thenReturn(12.345);
        when(main.getCustomItemsConfig()).thenReturn(new YamlConfiguration());
        PriceManager manager = new PriceManager(main);
        assertEquals(12.345, manager.getItemPrice(item));
        assertEquals(12.345, manager.getItemPriceWithPlayer(item, null));
        assertEquals(12.345, new SellGUIAPI(main).getPrice(item, null));
        assertEquals(12.345, new SellGUIPlaceholderExpansion(main).getPrice(item, null));
        try (var menus = mockStatic(SellMenuConfig.class)) {
            assertEquals(12.345, new SellAllCommand(main).getPrice(item, null));
            menus.when(() -> SellMenuConfig.isExclusiveToAnyMenu(main, item)).thenReturn(true);
            assertEquals(0, new SellAllCommand(main).getPrice(item, null));
        }
        SellGUI gui = mock(SellGUI.class, CALLS_REAL_METHODS);
        field(gui, "main", main);
        doReturn(true).when(gui).canAcceptItem(item);
        assertEquals(12.345, gui.getPrice(item, null));
        doReturn(false).when(gui).canAcceptItem(item);
        assertEquals(0, gui.getPrice(item, null));

        PacketEventsPacketListener listener = mock(PacketEventsPacketListener.class, CALLS_REAL_METHODS);
        field(listener, "main", main);
        var calculate = PacketEventsPacketListener.class.getDeclaredMethod("calculatePrice", ItemStack.class, Player.class);
        calculate.setAccessible(true);
        assertEquals(12.345, (double) calculate.invoke(listener, item, null));
        // No stored PDC worth, local prices or bonuses were consulted on any of these paths.
        verifyNoInteractions(item);
    }
    private static void field(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true); field.set(target, value);
    }
}
