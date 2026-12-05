package org.illustro.pixelprofile.items;
import org.bukkit.inventory.ItemStack;
/** Test double for the external API; not included in the plugin jar. */
public record ItemKey(String canonical) {
    public static ItemKey from(ItemStack item) { return new ItemKey(item.getType().name()); }
    public static ItemKey parse(String text) { return new ItemKey(text); }
}
