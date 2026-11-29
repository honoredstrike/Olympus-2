package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Artemis extends God {
    private final Map<UUID, UUID> huntTarget = new HashMap<>();
    private final Map<UUID, Long> huntUntil = new HashMap<>();

    public Artemis() {
        super("artemis", "Artemis", NamedTextColor.AQUA, Material.AMETHYST_SHARD, "Goddess of the Hunt");
    }

    @Override
    public int iconBase() { return 0xE020; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: bonus bow damage and arrows fly straight.",
            "Right-click: Multishot, a volley of arrows.",
            "Sneak + right-click: Trap that roots enemies.",
            "Swap hands (F): Moonlit Hunt, mark a target and your arrows track them."
        };
    }

    @Override
    public void onProjectileLaunch(Player p, Projectile proj) {
        if (!(proj instanceof AbstractArrow arrow)) return;
        arrow.setGravity(false);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (arrow.isValid()) arrow.remove(); }, 60L);

        UUID id = p.getUniqueId();
        if (huntUntil.getOrDefault(id, 0L) > System.currentTimeMillis()) {
            Entity target = Bukkit.getEntity(huntTarget.get(id));
            if (target instanceof LivingEntity le && le.isValid()) home(arrow, le);
        }
    }

    @Override
    public void onDamageDealt(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof AbstractArrow) {
            e.setDamage(e.getDamage() * num("bow-damage-multiplier", 1.25));
        }
    }

    private void home(AbstractArrow arrow, LivingEntity target) {
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!arrow.isValid() || arrow.isInBlock() || !target.isValid() || t++ > 60) { cancel(); return; }
                Vector to = target.getEyeLocation().toVector().subtract(arrow.getLocation().toVector());
                if (to.lengthSquared() < 1.0E-4) { cancel(); return; }
                to.normalize();
                Vector v = arrow.getVelocity();
                double speed = Math.max(v.length(), 1.5);
                Vector dir = v.lengthSquared() < 1.0E-4 ? to : v.clone().normalize().multiply(0.6).add(to.multiply(0.4)).normalize();
                arrow.setVelocity(dir.multiply(speed));
            }
        }.runTaskTimer(plugin(), 1L, 1L);
    }

    @Override
    public boolean activeOne(Player p) {
        int n = (int) num("multishot-arrows", 5);
        double spread = Math.toRadians(num("multishot-spread-degrees", 30));
        double dmg = num("multishot-damage", 3);
        Vector base = p.getEyeLocation().getDirection();
        for (int i = 0; i < n; i++) {
            double ang = n == 1 ? 0 : -spread / 2 + spread * i / (n - 1);
            Arrow a = p.launchProjectile(Arrow.class, base.clone().rotateAroundY(ang).multiply(3.0));
            a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            a.setDamage(dmg);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.3f);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        double range = num("trap-range", 12);
        RayTraceResult r = p.rayTraceBlocks(range);
        final Location loc = r != null
            ? r.getHitPosition().toLocation(p.getWorld())
            : p.getEyeLocation().add(p.getLocation().getDirection().multiply(range * 0.6));
        final double radius = num("trap-radius", 3);
        final int rootTicks = (int) (num("trap-root-seconds", 3) * 20);
        final int lifeTicks = (int) (num("trap-lifetime-seconds", 20) * 20);
        p.getWorld().playSound(loc, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);

        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                t += 5;
                if (!p.isOnline() || t > lifeTicks) { cancel(); return; }
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8;
                    loc.getWorld().spawnParticle(Particle.END_ROD,
                        loc.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius), 1, 0, 0, 0, 0);
                }
                if (t < 20) return; // arming time
                List<LivingEntity> victims = CombatUtil.enemiesNear(p, loc, radius);
                if (victims.isEmpty()) return;
                for (LivingEntity e : victims) {
                    e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, rootTicks, 10));
                    e.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, rootTicks, 128));
                }
                loc.getWorld().spawnParticle(Particle.CRIT, loc.clone().add(0, 1, 0), 40, radius / 2, 0.5, radius / 2, 0.1);
                loc.getWorld().playSound(loc, Sound.BLOCK_CHAIN_BREAK, 1f, 0.8f);
                cancel();
            }
        }.runTaskTimer(plugin(), 0L, 5L);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        LivingEntity target = CombatUtil.targetEnemy(p, 40);
        if (target == null) {
            var near = CombatUtil.enemiesNear(p, p.getLocation(), 30);
            if (!near.isEmpty()) target = near.get(0);
        }
        if (target == null) {
            p.sendActionBar(Component.text("No prey in range", NamedTextColor.GRAY));
            return false;
        }
        long ms = (long) (num("hunt-duration-seconds", 10) * 1000);
        huntTarget.put(p.getUniqueId(), target.getUniqueId());
        huntUntil.put(p.getUniqueId(), System.currentTimeMillis() + ms);
        target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, (int) (ms / 50), 0));
        CombatUtil.expandingRing(target.getLocation(), 3, org.bukkit.Color.fromRGB(127, 224, 188));
        CombatUtil.column(target.getLocation(), 8, org.bukkit.Color.fromRGB(127, 224, 188));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1f);
        return true;
    }
}
