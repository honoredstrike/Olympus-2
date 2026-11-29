package dev.olympus;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerManager {
    private final OlympusPlugin plugin;
    private final NamespacedKey godKey;
    private final Map<UUID, PlayerData> data = new HashMap<>();

    public PlayerManager(OlympusPlugin plugin) {
        this.plugin = plugin;
        this.godKey = new NamespacedKey(plugin, "god");
    }

    public PlayerData get(Player p) {
        return data.computeIfAbsent(p.getUniqueId(), id -> {
            PlayerData d = new PlayerData();
            String gid = p.getPersistentDataContainer().get(godKey, PersistentDataType.STRING);
            if (gid != null) d.god(plugin.registry().get(gid));
            return d;
        });
    }

    public void remove(UUID id) { data.remove(id); }

    /** Equip a god (or null to clear). The choice is saved on the player. */
    public void setGod(Player p, God g) {
        PlayerData d = get(p);
        d.reset();
        d.god(g);
        BlessingItem.removeAll(p);
        if (g == null) {
            p.getPersistentDataContainer().remove(godKey);
        } else {
            p.getPersistentDataContainer().set(godKey, PersistentDataType.STRING, g.id());
            giveItem(p, g);
        }
    }

    /** If the player holds a Blessing for a different god, switch their god to match it (item given by someone else). */
    public void adoptFromItem(Player p, ItemStack it) {
        String id = BlessingItem.godId(it);
        if (id == null) return;
        God g = plugin.registry().get(id);
        if (g == null) return;
        PlayerData d = get(p);
        if (d.god() == g) return;
        d.reset();
        d.god(g);
        p.getPersistentDataContainer().set(godKey, PersistentDataType.STRING, g.id());
    }

    /** Make sure an equipped player is carrying their blessing. */
    public void ensureItem(Player p) {
        God g = get(p).god();
        if (g == null) return;
        for (ItemStack it : p.getInventory().getContents()) {
            if (BlessingItem.isBlessing(it)) return;
        }
        giveItem(p, g);
    }

    private void giveItem(Player p, God g) {
        p.getInventory().addItem(BlessingItem.create(g, plugin.lives().get(p), plugin.lives().max()))
            .values().forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
    }
}
