package dev.olympus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import java.util.UUID;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;

public class AbilityListener implements Listener {
    private final OlympusPlugin plugin;

    public AbilityListener(OlympusPlugin plugin) { this.plugin = plugin; }

    private God god(Player p) { return plugin.players().get(p).god(); }

    private static Player attacker(org.bukkit.entity.Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    // ---- Controls ----

    /** Right-click = Active I, sneak + right-click = Active II. */
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (!BlessingItem.isBlessing(p.getInventory().getItemInMainHand())) return;
        e.setCancelled(true);
        plugin.players().adoptFromItem(p, p.getInventory().getItemInMainHand());
        God g = god(p);
        if (g == null) return;
        useActive(p, g, p.isSneaking() ? 2 : 1);
    }

    /** Swap hands (F) = ultimate. */
    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        // The item being moved to the off hand is the one currently in the main hand.
        if (!BlessingItem.isBlessing(e.getOffHandItem())) return;
        e.setCancelled(true);
        plugin.players().adoptFromItem(p, e.getOffHandItem());
        God g = god(p);
        if (g == null) return;
        PlayerData d = plugin.players().get(p);
        double max = plugin.getConfig().getDouble("ultimate.max", 100);
        if (d.charge() < max) {
            p.sendActionBar(Component.text("Ultimate charging: " + (int) (d.charge() / max * 100) + "%", NamedTextColor.GRAY));
            return;
        }
        if (g.ultimate(p)) d.setCharge(0);
    }

    private void useActive(Player p, God g, int slot) {
        PlayerData d = plugin.players().get(p);
        String key = "a" + slot;
        double left = d.remaining(key);
        if (left > 0) {
            p.sendActionBar(Component.text(String.format("Active %d ready in %.1fs", slot, left), NamedTextColor.GRAY));
            return;
        }
        boolean used = slot == 1 ? g.activeOne(p) : g.activeTwo(p);
        if (used) d.setCooldown(key, g.cooldown(slot));
    }

    // ---- Passives and charge ----

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (CombatUtil.isAbilityDamage()) return;
        Player a = attacker(e.getDamager());
        if (a == null || !(e.getEntity() instanceof LivingEntity victim)) return;
        God g = god(a);
        if (g != null) g.onDamageDealt(a, victim, e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        God g = god(p);
        if (g != null) g.onDamageTaken(p, e);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageCharge(EntityDamageEvent e) {
        var cfg = plugin.getConfig();
        double max = cfg.getDouble("ultimate.max", 100);
        if (e instanceof EntityDamageByEntityEvent by && !CombatUtil.isAbilityDamage()) {
            Player a = attacker(by.getDamager());
            if (a != null && god(a) != null) {
                plugin.players().get(a).addCharge(e.getFinalDamage() * cfg.getDouble("ultimate.charge-per-damage-dealt", 4), max);
            }
        }
        if (e.getEntity() instanceof Player v && god(v) != null) {
            plugin.players().get(v).addCharge(e.getFinalDamage() * cfg.getDouble("ultimate.charge-per-damage-taken", 2), max);
        }
    }

    /** Hades' guards never target their owner or allies. */
    @EventHandler
    public void onGuardTarget(EntityTargetLivingEntityEvent e) {
        String owner = e.getEntity().getPersistentDataContainer().get(new NamespacedKey(plugin, "owner"), PersistentDataType.STRING);
        if (owner == null || !(e.getTarget() instanceof Player t)) return;
        Player o = Bukkit.getPlayer(UUID.fromString(owner));
        if (o == null || CombatUtil.isAlly(o, t)) e.setCancelled(true);
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        if (e.getEntity().getPersistentDataContainer().has(new NamespacedKey(plugin, "owner"), PersistentDataType.STRING)) {
            e.getDrops().clear();
            e.setDroppedExp(0);
            return;
        }
        Player k = e.getEntity().getKiller();
        if (k == null) return;
        God g = god(k);
        if (g != null) g.onKill(k, e.getEntity());
    }

    @EventHandler
    public void onLaunch(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        God g = god(p);
        if (g != null) g.onProjectileLaunch(p, e.getEntity());
    }

    // ---- Keep the blessing item safe ----

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (BlessingItem.isBlessing(e.getItemInHand())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (BlessingItem.isBlessing(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        e.getDrops().removeIf(BlessingItem::isBlessing);
        plugin.players().get(e.getEntity()).setCharge(0);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.players().ensureItem(p), 1L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { plugin.players().ensureItem(e.getPlayer()); }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { plugin.players().remove(e.getPlayer().getUniqueId()); }
}
