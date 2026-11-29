package dev.olympus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.persistence.PersistentDataType;

import java.time.Duration;

/** Five-life system: every death withers the player's Blessing further. */
public class Lives implements Listener {
    private final OlympusPlugin plugin;
    private final NamespacedKey livesKey;
    private final NamespacedKey modKey;

    public Lives(OlympusPlugin plugin) {
        this.plugin = plugin;
        this.livesKey = new NamespacedKey(plugin, "lives");
        this.modKey = new NamespacedKey(plugin, "withered");
    }

    private boolean enabled() { return plugin.getConfig().getBoolean("lives.enabled", true); }
    public int max() { return Math.max(1, plugin.getConfig().getInt("lives.max", 5)); }

    public int get(Player p) {
        Integer v = p.getPersistentDataContainer().get(livesKey, PersistentDataType.INTEGER);
        return v == null ? max() : Math.max(0, Math.min(v, max()));
    }

    public void set(Player p, int n) {
        n = Math.max(0, Math.min(n, max()));
        p.getPersistentDataContainer().set(livesKey, PersistentDataType.INTEGER, n);
        if (n > 0 && p.getGameMode() == GameMode.SPECTATOR) p.setGameMode(GameMode.SURVIVAL);
        apply(p);
    }

    /** Apply the max-health penalty for the player's current lives. */
    public void apply(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        if (a == null) return;
        for (AttributeModifier m : new java.util.ArrayList<>(a.getModifiers())) {
            if (m.getKey().equals(modKey)) a.removeModifier(m);
        }
        refreshItems(p);
        if (!enabled()) return;
        int lost = max() - get(p);
        double perLife = plugin.getConfig().getDouble("lives.health-lost-per-death", 0.0);
        double minHealth = plugin.getConfig().getDouble("lives.min-health", 10.0);
        double base = a.getBaseValue();
        double loss = Math.min(lost * perLife, Math.max(0, base - minHealth));
        if (loss > 0) a.addModifier(new AttributeModifier(modKey, -loss, AttributeModifier.Operation.ADD_NUMBER));
        if (p.getHealth() > a.getValue()) p.setHealth(a.getValue());
    }

    /** Swap Blessings in the inventory for the version that matches the player's lives. */
    public void refreshItems(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            var it = inv.getItem(i);
            String id = BlessingItem.godId(it);
            if (id == null) continue;
            God g = plugin.registry().get(id);
            if (g != null) inv.setItem(i, BlessingItem.create(g, get(p), max()));
        }
    }

    public Component hud(Player p) {
        if (!enabled()) return Component.empty();
        int l = get(p);
        NamedTextColor c = l >= max() - 1 ? NamedTextColor.GREEN : l >= 3 ? NamedTextColor.YELLOW : l >= 2 ? NamedTextColor.GOLD : NamedTextColor.DARK_RED;
        return Component.text("  |  ", NamedTextColor.DARK_GRAY)
            .append(Component.text("❤ " + l + "/" + max(), c));
    }

    /** Called about once a second: the more lives lost, the more ash falls off the player. */
    public void tickVisual(Player p) {
        if (!enabled() || !plugin.getConfig().getBoolean("lives.ash-particles", false)
                || p.getGameMode() == GameMode.SPECTATOR) return;
        int lost = max() - get(p);
        if (lost < 2) return;
        Location l = p.getLocation().add(0, 1.0, 0);
        p.getWorld().spawnParticle(Particle.ASH, l, 6 * lost, 0.4, 0.7, 0.4, 0.0);
        if (lost >= 4) {
            p.getWorld().spawnParticle(Particle.DUST, l, 8, 0.35, 0.7, 0.35, 0,
                new Particle.DustOptions(Color.fromRGB(35, 35, 35), 1.2f));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        if (!enabled()) return;
        Player p = e.getEntity();
        if (plugin.getConfig().getBoolean("lives.only-player-kills", false) && p.getKiller() == null) return;
        set(p, get(p) - 1);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (!enabled()) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            apply(p);
            int l = get(p);
            if (l <= 0) { outOfLives(p); return; }
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.4f, 0.6f);
            p.showTitle(Title.title(
                Component.text(l == 1 ? "Final life" : l + " lives left", NamedTextColor.DARK_RED),
                Component.text("Your body withers away...", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(600))));
        }, 2L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            apply(p);
            if (enabled() && get(p) <= 0 && p.getGameMode() != GameMode.SPECTATOR
                    && !p.hasPermission("olympus.admin")) outOfLives(p);
        }, 2L);
    }

    private void outOfLives(Player p) {
        String action = plugin.getConfig().getString("lives.out-of-lives-action", "spectator");
        Bukkit.broadcast(Component.text(p.getName() + " has withered away completely.", NamedTextColor.DARK_RED));
        if (action.equalsIgnoreCase("ban")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "ban " + p.getName() + " Out of lives");
        } else if (action.equalsIgnoreCase("reset")) {
            set(p, max());
        } else {
            p.setGameMode(GameMode.SPECTATOR);
        }
    }
}
