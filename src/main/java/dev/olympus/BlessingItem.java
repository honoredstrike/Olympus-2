package dev.olympus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class BlessingItem {
    private BlessingItem() {}

    private static NamespacedKey key() { return new NamespacedKey(OlympusPlugin.get(), "blessing"); }

    public static ItemStack create(God g) {
        ItemStack it = new ItemStack(g.icon());
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text("Blessing of " + g.displayName(), g.color(), TextDecoration.BOLD)
            .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(g.tagline(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("Mythic", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        String[] d = g.describe();
        lore.add(Component.text("PASSIVES", NamedTextColor.GOLD, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(d[0].replaceFirst("^Passive: ", ""), NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        lore.add(Component.text("POWERS", NamedTextColor.GOLD, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        for (int i = 1; i < d.length; i++) {
            lore.add(Component.text(d[i], NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        }
        m.lore(lore);
        // Resource pack hook: assets/olympus/items/<god>.json
        m.setItemModel(new NamespacedKey("olympus", g.id()));
        m.getPersistentDataContainer().set(key(), PersistentDataType.STRING, g.id());
        it.setItemMeta(m);
        return it;
    }

    public static boolean isBlessing(ItemStack it) {
        return godId(it) != null;
    }

    public static String godId(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(key(), PersistentDataType.STRING);
    }

    public static void removeAll(Player p) {
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            if (isBlessing(p.getInventory().getItem(i))) p.getInventory().setItem(i, null);
        }
    }
}
