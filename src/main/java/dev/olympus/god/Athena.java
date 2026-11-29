package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class Athena extends God {
    private static final Color SILVER = Color.fromRGB(190, 205, 235);
    private final Map<UUID, Long> reflectUntil = new HashMap<>();
    private final Random rnd = new Random();

    public Athena() {
        super("athena", "Athena", NamedTextColor.GRAY, Material.IRON_NUGGET, "Goddess of Wisdom and War");
    }

    @Override
    public int iconBase() { return 0xE070; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: takes less damage from projectiles.",
            "Right-click: Shield Bash, a dash that stuns what it hits.",
            "Sneak + right-click: Reflect the next hit back at the attacker.",
            "Swap hands (F): Aegis, you and nearby allies are protected for a few seconds."
        };
    }

    @Override
    public void onDamageTaken(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.PROJECTILE) {
            e.setDamage(e.getDamage() * (1 - num("projectile-reduction", 0.4)));
        }
        UUID id = p.getUniqueId();
        if (reflectUntil.getOrDefault(id, 0L) > System.currentTimeMillis() && e instanceof EntityDamageByEntityEvent by) {
            Entity src = by.getDamager();
            if (src instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) src = shooter;
            if (src instanceof LivingEntity attacker) {
                double dmg = e.getDamage();
                e.setCancelled(true);
                reflectUntil.remove(id);
                CombatUtil.damage(p, attacker, dmg);
                p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.2f, 1.2f);
                p.getWorld().spawnParticle(Particle.CRIT, p.getLocation().add(0, 1, 0), 25, 0.4, 0.6, 0.4, 0.2);
            }
        }
    }

    @Override
    public void onTick(Player p) {
        reflectUntil.entrySet().removeIf(en -> en.getValue() < System.currentTimeMillis());
    }

    @Override
    public boolean activeOne(Player p) {
        Vector flat = p.getLocation().getDirection().setY(0);
        final Vector dir = flat.lengthSquared() < 1.0E-4 ? new Vector(0, 0, 1) : flat.normalize();
        final double dmg = num("bash-damage", 4);
        p.setVelocity(dir.clone().multiply(num("bash-speed", 1.5)).setY(0.1));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 0.8f);
        final Set<UUID> hit = new HashSet<>();
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!p.isOnline() || t++ >= 8) { cancel(); return; }
                for (LivingEntity e : CombatUtil.enemiesNear(p, p.getLocation(), 2.2)) {
                    if (!hit.add(e.getUniqueId())) continue;
                    CombatUtil.damage(p, e, dmg);
                    e.setVelocity(dir.clone().multiply(0.9).setY(0.3));
                    e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (num("bash-stun-seconds", 1.5) * 20), 6));
                    e.getWorld().spawnParticle(Particle.CRIT, e.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.2);
                }
            }
        }.runTaskTimer(plugin(), 0L, 1L);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        long ms = (long) (num("reflect-window-seconds", 4) * 1000);
        reflectUntil.put(p.getUniqueId(), System.currentTimeMillis() + ms);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_IRON, 1f, 1.2f);
        CombatUtil.expandingRing(p.getLocation(), 2, SILVER);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        final double r = num("aegis-radius", 6);
        final int ticks = (int) (num("aegis-duration-seconds", 5) * 20);
        final Location center = p.getLocation();
        giveAegis(p, ticks);
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof Player o && CombatUtil.isAlly(p, o)) giveAegis(o, ticks);
        }
        p.getWorld().playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.4f);
        Particle.DustOptions o = new Particle.DustOptions(SILVER, 1.4f);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!p.isOnline() || t >= ticks) { cancel(); return; }
                Location c = p.getLocation().add(0, 1, 0);
                for (int i = 0; i < 24; i++) {
                    Vector v = new Vector(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian());
                    if (v.lengthSquared() < 1.0E-4) continue;
                    v.normalize().multiply(2.2);
                    c.getWorld().spawnParticle(Particle.DUST, c.clone().add(v), 1, 0, 0, 0, 0, o);
                }
                t += 5;
            }
        }.runTaskTimer(plugin(), 0L, 5L);
        return true;
    }

    private void giveAegis(Player o, int ticks) {
        o.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, ticks, 4));
        o.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, ticks, 1));
    }
}
