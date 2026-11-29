package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class Poseidon extends God {
    private static final Color BLUE = Color.fromRGB(70, 140, 255);

    public Poseidon() {
        super("poseidon", "Poseidon", NamedTextColor.BLUE, Material.PRISMARINE_CRYSTALS, "Lord of the Seas");
    }

    @Override
    public int iconBase() { return 0xE040; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: faster and stronger in water or rain.",
            "Right-click: Tidal Wave, a surge that knocks enemies back.",
            "Sneak + right-click: Whirlpool that drags enemies in and damages them.",
            "Swap hands (F): Tsunami, a wall of water that damages and flings enemies."
        };
    }

    private static Vector flatDir(Player p) {
        Vector d = p.getLocation().getDirection().setY(0);
        return d.lengthSquared() < 1.0E-4 ? new Vector(0, 0, 1) : d.normalize();
    }

    @Override
    public void onTick(Player p) {
        boolean wet = p.isInWater();
        if (!wet && p.getWorld().hasStorm()) {
            wet = p.getLocation().getBlockY() >= p.getWorld().getHighestBlockYAt(p.getLocation());
        }
        if (!wet) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 60, 0));
        if (p.isInWater()) p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 60, 0));
    }

    private void waveParticles(Location origin, Vector dir, double range) {
        Vector perp = new Vector(-dir.getZ(), 0, dir.getX());
        Particle.DustOptions o = new Particle.DustOptions(BLUE, 1.5f);
        new BukkitRunnable() {
            int i = 0;
            @Override
            public void run() {
                if (i > 8) { cancel(); return; }
                Location c = origin.clone().add(dir.clone().multiply(1 + i * range / 8.0));
                for (double w = -3; w <= 3; w += 0.5) {
                    Location l = c.clone().add(perp.clone().multiply(w)).add(0, 0.4, 0);
                    l.getWorld().spawnParticle(Particle.SPLASH, l, 6, 0.2, 0.3, 0.2, 0.1);
                    l.getWorld().spawnParticle(Particle.DUST, l, 2, 0.2, 0.3, 0.2, 0, o);
                }
                i++;
            }
        }.runTaskTimer(plugin(), 0L, 1L);
    }

    @Override
    public boolean activeOne(Player p) {
        Vector dir = flatDir(p);
        Location origin = p.getLocation();
        double range = num("wave-range", 8);
        for (LivingEntity t : CombatUtil.enemiesNear(p, origin, range)) {
            Vector to = t.getLocation().toVector().subtract(origin.toVector()).setY(0);
            if (to.lengthSquared() > 1.0E-4 && to.clone().normalize().dot(dir) < 0.3) continue;
            CombatUtil.damage(p, t, num("wave-damage", 3));
            t.setVelocity(dir.clone().multiply(1.5).setY(0.5));
            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
        }
        waveParticles(origin, dir, range);
        p.getWorld().playSound(origin, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1f, 0.8f);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        double range = num("whirlpool-range", 14);
        RayTraceResult r = p.rayTraceBlocks(range);
        final Location c = r != null
            ? r.getHitPosition().toLocation(p.getWorld())
            : p.getEyeLocation().add(p.getLocation().getDirection().multiply(range * 0.7));
        final double radius = num("whirlpool-radius", 5);
        final double dmg = num("whirlpool-damage", 2);
        final int ticks = (int) (num("whirlpool-duration-seconds", 3) * 20);
        Particle.DustOptions o = new Particle.DustOptions(BLUE, 1.4f);
        p.getWorld().playSound(c, Sound.BLOCK_WATER_AMBIENT, 1.5f, 0.6f);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!p.isOnline() || t >= ticks) { cancel(); return; }
                for (LivingEntity e : CombatUtil.enemiesNear(p, c, radius)) {
                    Vector pull = c.toVector().subtract(e.getLocation().toVector()).setY(0);
                    if (pull.lengthSquared() > 0.04) {
                        e.setVelocity(e.getVelocity().add(pull.normalize().multiply(0.3)));
                    }
                    if (t % 10 == 0) CombatUtil.damage(p, e, dmg);
                }
                for (int i = 0; i < 4; i++) {
                    double a = t * 0.5 + i * Math.PI / 2;
                    for (double rr = 1; rr <= radius; rr += 1.5) {
                        double aa = a + rr * 0.6;
                        c.getWorld().spawnParticle(Particle.DUST, c.clone().add(Math.cos(aa) * rr, 0.3, Math.sin(aa) * rr), 1, 0, 0, 0, 0, o);
                    }
                }
                c.getWorld().spawnParticle(Particle.SPLASH, c.clone().add(0, 0.3, 0), 10, radius / 2, 0.2, radius / 2, 0.1);
                t += 2;
            }
        }.runTaskTimer(plugin(), 0L, 2L);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        final Vector dir = flatDir(p);
        final Vector perp = new Vector(-dir.getZ(), 0, dir.getX());
        final Location origin = p.getLocation();
        final double dmg = num("tsunami-damage", 6);
        final double length = num("tsunami-length", 22);
        final Set<UUID> hit = new HashSet<>();
        Particle.DustOptions o = new Particle.DustOptions(BLUE, 1.8f);
        p.getWorld().playSound(origin, Sound.ENTITY_GENERIC_SPLASH, 2f, 0.5f);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                double d = 2 + t * 0.6;
                if (!p.isOnline() || d > length) { cancel(); return; }
                Location c = origin.clone().add(dir.clone().multiply(d));
                for (double w = -4.5; w <= 4.5; w += 0.5) {
                    for (double h = 0; h <= 2.5; h += 0.8) {
                        Location l = c.clone().add(perp.clone().multiply(w)).add(0, h, 0);
                        l.getWorld().spawnParticle(Particle.DUST, l, 1, 0.1, 0.1, 0.1, 0, o);
                    }
                    c.getWorld().spawnParticle(Particle.SPLASH, c.clone().add(perp.clone().multiply(w)).add(0, 1, 0), 4, 0.2, 0.5, 0.2, 0.1);
                }
                for (LivingEntity e : CombatUtil.enemiesNear(p, c, 4)) {
                    Vector rel = e.getLocation().toVector().subtract(c.toVector());
                    if (Math.abs(rel.dot(perp)) > 5 || !hit.add(e.getUniqueId())) continue;
                    CombatUtil.damage(p, e, dmg);
                    e.setVelocity(dir.clone().multiply(1.6).setY(0.7));
                }
                t++;
            }
        }.runTaskTimer(plugin(), 0L, 1L);
        return true;
    }
}
