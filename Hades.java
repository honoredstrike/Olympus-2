package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Random;

public class Hades extends God {
    private final Random rnd = new Random();

    public Hades() {
        super("hades", "Hades", NamedTextColor.DARK_PURPLE, Material.NETHERITE_INGOT, "Lord of the Underworld");
    }

    @Override
    public int iconBase() { return 0xE030; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: heal a little on every kill.",
            "Right-click: Summon skeleton guards that fight for you.",
            "Sneak + right-click: Drag a target to you.",
            "Swap hands (F): Underworld, slows and withers nearby enemies and summons empowered guards."
        };
    }

    @Override
    public void onKill(Player p, LivingEntity victim) {
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        p.setHealth(Math.min(max, p.getHealth() + num("kill-heal", 4)));
        p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.02);
    }

    private void spawnGuards(Player p, int count, boolean empowered) {
        NamespacedKey key = new NamespacedKey(plugin(), "owner");
        long life = (long) (num("guard-lifetime-seconds", 20) * 20);
        List<LivingEntity> enemies = CombatUtil.enemiesNear(p, p.getLocation(), 20);
        for (int i = 0; i < count; i++) {
            Location loc = p.getLocation().add((rnd.nextDouble() * 2 - 1) * 2, 0, (rnd.nextDouble() * 2 - 1) * 2);
            final Skeleton sk = p.getWorld().spawn(loc, Skeleton.class);
            sk.customName(Component.text(p.getName() + "'s Guard", NamedTextColor.DARK_PURPLE));
            sk.setCustomNameVisible(true);
            sk.getPersistentDataContainer().set(key, PersistentDataType.STRING, p.getUniqueId().toString());
            sk.setLootTable(null);
            sk.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, (int) life + 40, 0));
            if (empowered) {
                sk.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, (int) life, 1));
                sk.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, (int) life, 1));
            }
            if (!enemies.isEmpty()) sk.setTarget(enemies.get(i % enemies.size()));
            p.getWorld().spawnParticle(Particle.SOUL, loc.clone().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.02);
            Bukkit.getScheduler().runTaskLater(plugin(), () -> {
                if (sk.isValid()) {
                    sk.getWorld().spawnParticle(Particle.SOUL, sk.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.02);
                    sk.remove();
                }
            }, life);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SKELETON_AMBIENT, 1f, 0.6f);
    }

    @Override
    public boolean activeOne(Player p) {
        spawnGuards(p, (int) num("guard-count", 2), false);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        LivingEntity t = CombatUtil.targetEnemy(p, num("drag-range", 25));
        if (t == null) {
            p.sendActionBar(Component.text("No target in sight", NamedTextColor.GRAY));
            return false;
        }
        CombatUtil.beam(p.getEyeLocation().add(0, -0.3, 0), t.getEyeLocation(), Color.fromRGB(150, 90, 240));
        CombatUtil.damage(p, t, num("drag-damage", 3));
        Vector pull = CombatUtil.awayFrom(t.getLocation(), p.getLocation(), p.getLocation().getDirection());
        t.setVelocity(pull.multiply(num("drag-strength", 1.7)).setY(0.35));
        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 2));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.6f);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        int ticks = (int) (num("underworld-duration-seconds", 8) * 20);
        double r = num("underworld-radius", 8);
        spawnGuards(p, (int) num("underworld-guards", 3), true);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1f, 0.5f);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t >= ticks) { cancel(); return; }
                for (LivingEntity e : CombatUtil.enemiesNear(p, p.getLocation(), r)) {
                    e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 1));
                    e.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 30, 0));
                }
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12;
                    p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME,
                        p.getLocation().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 1, 0, 0, 0, 0);
                }
                t += 10;
            }
        }.runTaskTimer(plugin(), 0L, 10L);
        return true;
    }
}
