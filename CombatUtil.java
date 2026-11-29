package dev.olympus;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.List;

public final class CombatUtil {
    private CombatUtil() {}

    // True while an ability is dealing damage, so passives don't trigger off ability hits.
    private static boolean abilityDamage;

    public static boolean isAbilityDamage() { return abilityDamage; }

    public static void damage(Player source, LivingEntity target, double amount) {
        if (!canHarm(source, target)) return;
        abilityDamage = true;
        try {
            target.damage(amount, source);
        } finally {
            abilityDamage = false;
        }
    }

    public static boolean canHarm(Player src, Entity target) {
        if (!(target instanceof LivingEntity) || target.equals(src) || target instanceof ArmorStand) return false;
        var cfg = OlympusPlugin.get().getConfig();
        if (target instanceof Player tp) {
            if (!cfg.getBoolean("pvp", true) || !tp.getWorld().getPVP()) return false;
            if (tp.getGameMode() == GameMode.CREATIVE || tp.getGameMode() == GameMode.SPECTATOR) return false;
            return !isAlly(src, tp);
        }
        return cfg.getBoolean("hit-mobs", true);
    }

    /** Allies = same scoreboard team (if you use teams). */
    public static boolean isAlly(Player a, Player b) {
        if (a.equals(b)) return true;
        Team ta = a.getScoreboard().getEntryTeam(a.getName());
        Team tb = b.getScoreboard().getEntryTeam(b.getName());
        return ta != null && ta.equals(tb);
    }

    public static List<LivingEntity> enemiesNear(Player p, Location center, double radius) {
        return center.getWorld().getNearbyEntities(center, radius, radius, radius).stream()
            .filter(e -> canHarm(p, e))
            .map(e -> (LivingEntity) e)
            .sorted(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(center)))
            .toList();
    }

    /** The enemy the player is looking at, or null. */
    public static LivingEntity targetEnemy(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTraceEntities(
            p.getEyeLocation(), p.getEyeLocation().getDirection(), range, 0.6, e -> canHarm(p, e));
        return r == null ? null : (LivingEntity) r.getHitEntity();
    }

    /** A vertical beam of dust particles. */
    public static void column(Location base, double height, Color color) {
        Particle.DustOptions o = new Particle.DustOptions(color, 1.4f);
        for (double y = 0; y <= height; y += 0.4) {
            base.getWorld().spawnParticle(Particle.DUST, base.clone().add(0, y, 0), 2, 0.1, 0, 0.1, 0, o);
        }
    }

    /** A line of dust particles between two points. */
    public static void beam(Location from, Location to, Color color) {
        Particle.DustOptions o = new Particle.DustOptions(color, 1.2f);
        Vector step = to.toVector().subtract(from.toVector());
        double len = step.length();
        if (len < 0.1) return;
        step.normalize().multiply(0.4);
        Location cur = from.clone();
        for (double d = 0; d < len; d += 0.4) {
            from.getWorld().spawnParticle(Particle.DUST, cur, 1, 0, 0, 0, 0, o);
            cur.add(step);
        }
    }

    /** A ring that expands outward over half a second. */
    public static void expandingRing(Location c, double maxR, Color color) {
        Particle.DustOptions o = new Particle.DustOptions(color, 1.3f);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                t++;
                double r = maxR * t / 10.0;
                int pts = (int) Math.max(16, r * 8);
                for (int i = 0; i < pts; i++) {
                    double a = 2 * Math.PI * i / pts;
                    c.getWorld().spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r), 1, 0, 0, 0, 0, o);
                }
                if (t >= 10) cancel();
            }
        }.runTaskTimer(OlympusPlugin.get(), 0L, 1L);
    }

    /** Horizontal direction from one point to another; falls back to look direction. */
    public static Vector awayFrom(Location from, Location to, Vector fallback) {
        Vector v = to.toVector().subtract(from.toVector()).setY(0);
        if (v.lengthSquared() < 1.0E-4) return fallback.clone().setY(0).normalize();
        return v.normalize();
    }
}
