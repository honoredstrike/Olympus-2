package dev.olympus;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** One god = one blessing: a passive, two actives and an ultimate. */
public abstract class God {
    private final String id;
    private final String displayName;
    private final NamedTextColor color;
    private final Material icon;
    private final String tagline;

    protected God(String id, String displayName, NamedTextColor color, Material icon, String tagline) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
        this.icon = icon;
        this.tagline = tagline;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public NamedTextColor color() { return color; }
    public Material icon() { return icon; }
    public String tagline() { return tagline; }

    protected OlympusPlugin plugin() { return OlympusPlugin.get(); }

    /** Reads gods.<id>.<key> from config.yml. */
    protected double num(String key, double def) {
        return plugin().getConfig().getDouble("gods." + id + "." + key, def);
    }

    /** First private-use character of this god's three HUD icons (see the resource pack font). */
    public int iconBase() { return 0xE000; }

    public double cooldown(int slot) { return num("active-" + slot + "-cooldown", slot == 1 ? 8 : 14); }

    /** Lore lines shown on the item and in the menu. */
    public abstract String[] describe();

    /** Return true if the ability was actually used (starts the cooldown). */
    public abstract boolean activeOne(Player p);
    public abstract boolean activeTwo(Player p);
    /** Return true if the ultimate fired (resets the charge). */
    public abstract boolean ultimate(Player p);

    // Passive hooks, all optional.
    public void onDamageDealt(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {}
    public void onDamageTaken(Player p, EntityDamageEvent e) {}
    public void onKill(Player p, LivingEntity victim) {}
    public void onProjectileLaunch(Player p, Projectile projectile) {}
    public void onTick(Player p) {}
}
