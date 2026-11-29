package dev.olympus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class GodMenu implements Listener {
    private final OlympusPlugin plugin;

    public GodMenu(OlympusPlugin plugin) { this.plugin = plugin; }

    private static class Holder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public void open(Player p) {
        int size = Math.max(9, (int) Math.ceil(plugin.registry().all().size() / 9.0) * 9);
        Inventory inv = Bukkit.createInventory(new Holder(), size, Component.text("Choose your Blessing"));
        for (God g : plugin.registry().all()) inv.addItem(BlessingItem.create(g));
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack clicked = e.getCurrentItem();
        God g = plugin.registry().get(BlessingItem.godId(clicked));
        if (g == null) return;
        plugin.players().setGod(p, g);
        p.closeInventory();
        p.sendMessage(Component.text("You received the Blessing of " + g.displayName() + ".", g.color()));
        p.sendMessage(Component.text("Right-click: Active I | Sneak + right-click: Active II | F: Ultimate", NamedTextColor.GRAY));
    }
}
