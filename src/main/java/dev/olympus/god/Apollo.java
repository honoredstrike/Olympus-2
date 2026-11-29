package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class Apollo extends God {
    private static final Color GOLD = Color.fromRGB(255, 190, 70);

    public Apollo() {
        super("apollo", "Apollo", NamedTextColor.GOLD, Material.GLOWSTONE_DUST, "God of the Sun");
    }

    @Override
    public int iconBase() { return 0xE050; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: you and nearby allies regenerate.",
            "Right-click: Sunbeam that damages and blinds your target.",
            "Sneak + right-click: Heal pulse for you and nearby allies.",
            "Swap hands (F): Solar Flare, a burst that damages enemies and heals allies."
        };
    }

    private void heal(Player o, double amount) {
        double max = o.getAttribute(Attribute.MAX_HEALTH).getValue();
        o.setHealth(Math.min(max, o.getHealth() + amount));
        o.getWorld().spawnParticle(Particle.HEART, o.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0);
    }

    @Override
    public void onTick(Player p) {
        double r = num("aura-radius", 8);
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0));
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof Player o && CombatUtil.isAlly(p, o)) {
                o.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0));
            }
        }
    }

    @Override
    public boolean activeOne(Player p) {
        LivingEntity t = CombatUtil.targetEnemy(p, num("sunbeam-range", 30));
        if (t == null) {
            p.sendActionBar(Component.text("No target in sight", NamedTextColor.GRAY));
            return false;
        }
        CombatUtil.beam(p.getEyeLocation().add(0, -0.3, 0), t.getEyeLocation(), GOLD);
        CombatUtil.damage(p, t, num("sunbeam-damage", 6));
        t.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, (int) (num("sunbeam-blind-seconds", 3) * 20), 0));
        t.setFireTicks(40);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        double r = num("heal-radius", 8);
        double amount = num("heal-amount", 6);
        heal(p, amount);
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof Player o && CombatUtil.isAlly(p, o)) heal(o, amount);
        }
        CombatUtil.expandingRing(p.getLocation(), r, GOLD);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f, 1.2f);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        final double r = num("flare-radius", 10);
        final double dmg = num("flare-damage", 10);
        final double healAmt = num("flare-heal", 10);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 2f, 0.5f);
        CombatUtil.column(p.getLocation(), 6, GOLD);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            if (!p.isOnline()) return;
            Location c = p.getLocation();
            for (LivingEntity e : CombatUtil.enemiesNear(p, c, r)) {
                CombatUtil.damage(p, e, dmg);
                e.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
                e.setFireTicks(60);
            }
            heal(p, healAmt);
            for (Entity e : p.getNearbyEntities(r, r, r)) {
                if (e instanceof Player o && CombatUtil.isAlly(p, o)) heal(o, healAmt);
            }
            CombatUtil.expandingRing(c, r, GOLD);
            c.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(0, 1, 0), 120, r / 3, 1, r / 3, 0.2);
            c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.6f);
        }, 20L);
        return true;
    }
}
