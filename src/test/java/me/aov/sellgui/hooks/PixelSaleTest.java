package me.aov.sellgui.hooks;

import me.aov.sellgui.SellGUIMain;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PixelSaleTest {
    MockedStatic<Bukkit> bukkit;
    SellGUIMain main;
    Player player;
    PlayerInventory inventory;
    Economy economy;
    PixelProfilerHook hook;
    ItemStack[] slots;

    @BeforeEach void setup() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
        main = mock(SellGUIMain.class);
        player = mock(Player.class);
        inventory = mock(PlayerInventory.class);
        economy = mock(Economy.class);
        hook = mock(PixelProfilerHook.class);
        when(main.getEcon()).thenReturn(economy);
        when(main.getPixelProfilerHook()).thenReturn(hook);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getInventory()).thenReturn(inventory);
        slots = new ItemStack[41];
        when(inventory.getSize()).thenReturn(41);
        when(inventory.getStorageContents()).thenAnswer(i -> java.util.Arrays.copyOf(slots, 36));
        when(inventory.getItem(anyInt())).thenAnswer(i -> slots[i.getArgument(0)]);
        doAnswer(i -> { slots[i.getArgument(0)] = i.getArgument(1); return null; }).when(inventory).setItem(anyInt(), any());
    }
    @AfterEach void close() { bukkit.close(); }
    ItemStack item(int amount) {
        ItemStack item = mock(ItemStack.class);
        Material material = mock(Material.class);
        when(material.name()).thenReturn("DIAMOND");
        when(item.getType()).thenReturn(material);
        when(item.getAmount()).thenReturn(amount);
        when(item.clone()).thenReturn(item);
        return item;
    }
    void payout(boolean success) {
        when(economy.depositPlayer(eq(player), anyDouble())).thenReturn(new EconomyResponse(0, 0,
                success ? EconomyResponse.ResponseType.SUCCESS : EconomyResponse.ResponseType.FAILURE, "test"));
    }
    @Test void paysOneLiveQuoteAndReportsExactAmountsExcludingOffhandAndArmor() {
        slots[0] = item(12); slots[36] = item(1); slots[40] = item(1);
        payout(true);
        AtomicInteger calls = new AtomicInteger();
        var result = PixelSale.sell(main, player, inventory, (s,i) -> true, i -> { calls.incrementAndGet(); return 2.5; });
        assertEquals(1, calls.get());
        assertEquals(30, PixelSale.total(result));
        assertNull(slots[0]); assertNotNull(slots[36]); assertNotNull(slots[40]);
        verify(economy).depositPlayer(player, 30);
        verify(hook).sold(player, result, 30);
    }
    @Test void paymentFailureRestoresItemsAndDoesNotReportSales() {
        ItemStack original = slots[0] = item(64);
        payout(false);
        assertTrue(PixelSale.sell(main, player, inventory, (s,i) -> true, i -> 5).isEmpty());
        assertSame(original, slots[0]);
        verifyNoInteractions(hook);
    }
    @Test void throwingEconomyRestoresItems() {
        ItemStack original = slots[0] = item(2);
        when(economy.depositPlayer(eq(player), anyDouble())).thenThrow(new IllegalStateException("offline"));
        assertThrows(IllegalStateException.class, () -> PixelSale.sell(main, player, inventory, (s,i) -> true, i -> 5));
        assertSame(original, slots[0]); verifyNoInteractions(hook);
    }
    @Test void exclusionsAndNonFinitePricesCannotPayOrRemoveAnything() {
        for (double price : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            ItemStack original = slots[0] = item(2);
            assertTrue(PixelSale.sell(main, player, inventory, (s,i) -> true, i -> price).isEmpty());
            assertSame(original, slots[0]);
        }
        assertTrue(PixelSale.sell(main, player, inventory, (s,i) -> false, i -> 5).isEmpty());
        verifyNoInteractions(economy, hook);
    }
    @Test void aNewTransactionUsesTheChangedMarketPrice() {
        payout(true);
        slots[0] = item(2);
        assertEquals(20, PixelSale.total(PixelSale.sell(main, player, inventory, (s,i) -> true, i -> 10)));
        slots[0] = item(2);
        assertEquals(14, PixelSale.total(PixelSale.sell(main, player, inventory, (s,i) -> true, i -> 7)));
    }
    @Test void refusesAsyncInventoryMutation() {
        bukkit.when(Bukkit::isPrimaryThread).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> PixelSale.sell(main, player, inventory, (s,i) -> true, i -> 1));
        verifyNoInteractions(economy, hook);
    }
}
