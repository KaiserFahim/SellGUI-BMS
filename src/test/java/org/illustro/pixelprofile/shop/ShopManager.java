package org.illustro.pixelprofile.shop;
import org.bukkit.inventory.ItemStack;
import org.illustro.pixelprofile.items.ItemKey;
public class ShopManager {
    public static boolean permitted;
    static boolean sellable(ItemStack item) { return permitted; }
    public void restockOnSale(ItemKey key, int amount) {}
}
