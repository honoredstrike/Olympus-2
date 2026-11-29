package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.Random;

public class Zeus extends God {
    private final Random rnd = new Random();

    public Zeus() {
        super("zeus", "Zeus", NamedTextColor.YELLOW, Material.LIGHTNING_ROD, "King of the Gods, wielder of thunder");
    }

    @Override
    public int iconBase() { return 0xE000; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: hits can chain lightning to nearby enemies. Immune to lightning.",
            "Right-click: Thunder Strike on your target.",
            "Sneak + right-click: Shockwave that stuns and knocks back.",
            "Swap hands (F): Storm, lightning rains over a wide area."
        };
    }

    @Override
    public void onDamageDealt(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
        if (rnd.nextDouble() > num("chain-chance", 0.2)) return;
        int max = (int) num("chain-targets", 2);
        double dmg = num("chain-damage", 3);
        int hit = 0;
        for (LivingEntity t : CombatUtil.enemiesNear(p, victim.getLocation(), num("chain-radius", 6))) {
            if (t.equals(victim)) continue;
            if (hit++ >= max) break;
            t.getWorld().strikeLightningEffect(t.getLocation());
            CombatUtil.damage(p, t, dmg);
        }
    }

    @Override
    public void onDamageTaken(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.LIGHTNING) e.setCancelled(true);
    }

    @Override
    public boolean activeOne(Player p) {
        LivingEntity t = CombatUtil.targetEnemy(p, num("strike-range", 30));
        if (t == null) {
            p.sendActionBar(Component.text("No target in sight", NamedTextColor.GRAY));
            return false;
        }
        t.getWorld().strikeLightningEffect(t.getLocation());
        CombatUtil.damage(p, t, num("strike-damage", 8));
        t.setFireTicks(40);
        CombatUtil.column(t.getLocation(), 12, org.bukkit.Color.fromRGB(255, 200, 60));
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        double r = num("shockwave-radius", 6);
        for (LivingEntity t : CombatUtil.enemiesNear(p, p.getLocation(), r)) {
            CombatUtil.damage(p, t, num("shockwave-damage", 4));
            Vector kb = CombatUtil.awayFrom(p.getLocation(), t.getLocation(), p.getLocation().getDirection())
                .multiply(1.2).setY(0.4);
            t.setVelocity(kb);
            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 6));
        }
        CombatUtil.expandingRing(p.getLocation(), r, org.bukkit.Color.fromRGB(255, 200, 60));
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 120, r / 2, 0.6, r / 2, 0.2);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1.4f);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        int ticks = (int) (num("storm-duration-seconds", 8) * 20);
        double radius = num("storm-radius", 12);
        double dmg = num("storm-damage", 6);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2f, 0.6f);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t >= ticks) { cancel(); return; }
                if (t % 8 == 0) {
                    Location c = p.getLocation().add((rnd.nextDouble() * 2 - 1) * radius, 0, (rnd.nextDouble() * 2 - 1) * radius);
                    c.setY(p.getWorld().getHighestBlockYAt(c) + 1);
                    p.getWorld().strikeLightningEffect(c);
                    for (LivingEntity e : CombatUtil.enemiesNear(p, c, 3)) CombatUtil.damage(p, e, dmg);
                }
                t++;
            }
        }.runTaskTimer(plugin(), 0L, 1L);
        return true;
    }
}
