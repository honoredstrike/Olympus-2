package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.List;

public class Dionysus extends God {
    private static final Color WINE = Color.fromRGB(200, 60, 160);

    public Dionysus() {
        super("dionysus", "Dionysus", NamedTextColor.LIGHT_PURPLE, Material.FERMENTED_SPIDER_EYE, "God of Wine and Madness");
    }

    @Override
    public int iconBase() { return 0xE080; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: immune to poison and nausea.",
            "Right-click: Wine Splash that confuses enemies.",
            "Sneak + right-click: Swap places with your target.",
            "Swap hands (F): Frenzy, nearby enemies are drawn into fighting each other."
        };
    }

    @Override
    public void onTick(Player p) {
        p.removePotionEffect(PotionEffectType.POISON);
        p.removePotionEffect(PotionEffectType.NAUSEA);
    }

    @Override
    public void onDamageTaken(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.POISON) e.setCancelled(true);
    }

    @Override
    public boolean activeOne(Player p) {
        LivingEntity t = CombatUtil.targetEnemy(p, num("splash-range", 20));
        Location c = t != null ? t.getLocation()
            : p.getEyeLocation().add(p.getLocation().getDirection().multiply(8));
        double r = num("splash-radius", 4);
        int ticks = (int) (num("splash-duration-seconds", 6) * 20);
        for (LivingEntity e : CombatUtil.enemiesNear(p, c, r)) {
            e.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, ticks, 0));
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 0));
        }
        Particle.DustOptions o = new Particle.DustOptions(WINE, 1.6f);
        c.getWorld().spawnParticle(Particle.DUST, c.clone().add(0, 1, 0), 60, r / 2, 0.6, r / 2, 0, o);
        c.getWorld().playSound(c, Sound.ENTITY_SPLASH_POTION_BREAK, 1.2f, 0.8f);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        LivingEntity t = CombatUtil.targetEnemy(p, num("swap-range", 25));
        if (t == null) {
            p.sendActionBar(Component.text("No target in sight", NamedTextColor.GRAY));
            return false;
        }
        Location a = p.getLocation();
        Location b = t.getLocation();
        a.getWorld().spawnParticle(Particle.PORTAL, a.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.5);
        b.getWorld().spawnParticle(Particle.PORTAL, b.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.5);
        p.teleport(b);
        t.teleport(a);
        p.getWorld().playSound(b, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        final double r = num("frenzy-radius", 12);
        final int ticks = (int) (num("frenzy-duration-seconds", 6) * 20);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_CELEBRATE, 1.5f, 0.8f);
        CombatUtil.expandingRing(p.getLocation(), r, WINE);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!p.isOnline() || t >= ticks) { cancel(); return; }
                List<LivingEntity> es = CombatUtil.enemiesNear(p, p.getLocation(), r);
                for (LivingEntity e : es) {
                    LivingEntity nearest = null;
                    double best = Double.MAX_VALUE;
                    for (LivingEntity o : es) {
                        if (o == e) continue;
                        double d = e.getLocation().distanceSquared(o.getLocation());
                        if (d < best) { best = d; nearest = o; }
                    }
                    if (nearest == null) continue;
                    if (e instanceof Mob m) {
                        m.setTarget(nearest);
                    } else if (e instanceof Player) {
                        Vector toward = nearest.getLocation().toVector().subtract(e.getLocation().toVector()).setY(0);
                        if (toward.lengthSquared() > 1.0E-4) {
                            e.setVelocity(e.getVelocity().add(toward.normalize().multiply(0.25)));
                        }
                        e.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 60, 0));
                    }
                    e.getWorld().spawnParticle(Particle.NOTE, e.getLocation().add(0, 2, 0), 1);
                }
                t += 10;
            }
        }.runTaskTimer(plugin(), 0L, 10L);
        return true;
    }
}
