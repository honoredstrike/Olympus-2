package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Ares extends God {
    private final Map<UUID, Integer> stacks = new HashMap<>();
    private final Map<UUID, Long> lastKill = new HashMap<>();
    private final Map<UUID, Long> bloodlustUntil = new HashMap<>();

    public Ares() {
        super("ares", "Ares", NamedTextColor.RED, Material.NETHERITE_SCRAP, "God of War");
    }

    @Override
    public int iconBase() { return 0xE010; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: stacking strength per kill, fades out of combat.",
            "Right-click: Charge, a dash that knocks enemies back.",
            "Sneak + right-click: War Cry, buffs you and nearby allies.",
            "Swap hands (F): Bloodlust, lifesteal and max damage for 20s."
        };
    }

    private boolean inBloodlust(Player p) {
        return bloodlustUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis();
    }

    @Override
    public void onKill(Player p, LivingEntity victim) {
        long now = System.currentTimeMillis();
        long window = (long) (num("stack-window-seconds", 15) * 1000);
        UUID id = p.getUniqueId();
        int s = (now - lastKill.getOrDefault(id, 0L) > window) ? 1 : stacks.getOrDefault(id, 0) + 1;
        s = Math.min(s, (int) num("max-stacks", 5));
        stacks.put(id, s);
        lastKill.put(id, now);
        if (!inBloodlust(p)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, (int) (window / 50), s - 1));
        }
    }

    @Override
    public void onDamageDealt(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
        if (!inBloodlust(p)) return;
        double heal = e.getDamage() * num("lifesteal", 0.35);
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        p.setHealth(Math.min(max, p.getHealth() + heal));
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 1);
    }

    @Override
    public void onTick(Player p) {
        UUID id = p.getUniqueId();
        long now = System.currentTimeMillis();
        long window = (long) (num("stack-window-seconds", 15) * 1000);
        if (stacks.containsKey(id) && now - lastKill.getOrDefault(id, 0L) > window) stacks.remove(id);
        Long until = bloodlustUntil.get(id);
        if (until != null) {
            if (until > now) {
                p.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, p.getLocation().add(0, 2, 0), 2, 0.3, 0.2, 0.3, 0);
            } else {
                bloodlustUntil.remove(id);
                p.sendActionBar(Component.text("Bloodlust fades", NamedTextColor.GRAY));
            }
        }
    }

    @Override
    public boolean activeOne(Player p) {
        Vector flat = p.getLocation().getDirection().setY(0);
        final Vector dir = flat.lengthSquared() < 1.0E-4 ? new Vector(0, 0, 1) : flat.normalize();
        double dmg = num("charge-damage", 4);
        p.setVelocity(dir.clone().multiply(num("charge-speed", 1.8)).setY(0.15));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ATTACK, 1f, 1f);
        Set<UUID> hit = new HashSet<>();
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!p.isOnline() || t++ >= 10) { cancel(); return; }
                for (LivingEntity e : CombatUtil.enemiesNear(p, p.getLocation(), 2.2)) {
                    if (!hit.add(e.getUniqueId())) continue;
                    CombatUtil.damage(p, e, dmg);
                    e.setVelocity(dir.clone().multiply(1.2).setY(0.4));
                }
                p.getWorld().spawnParticle(Particle.CRIT, p.getLocation().add(0, 1, 0), 10, 0.3, 0.3, 0.3, 0.1);
            }
        }.runTaskTimer(plugin(), 0L, 1L);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        double r = num("warcry-radius", 10);
        int dur = (int) (num("warcry-duration-seconds", 8) * 20);
        buff(p, dur);
        for (var e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof Player o && CombatUtil.isAlly(p, o)) buff(o, dur);
        }
        CombatUtil.expandingRing(p.getLocation(), r, org.bukkit.Color.fromRGB(230, 60, 70));
        p.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, p.getLocation().add(0, 1, 0), 30, r / 3, 0.6, r / 3, 0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.2f, 0.9f);
        return true;
    }

    private void buff(Player o, int dur) {
        o.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, dur, 0));
        o.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dur, 0));
    }

    @Override
    public boolean ultimate(Player p) {
        long ms = (long) (num("bloodlust-duration-seconds", 20) * 1000);
        bloodlustUntil.put(p.getUniqueId(), System.currentTimeMillis() + ms);
        int ticks = (int) (ms / 50);
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, ticks, 2));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 0));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1f, 0.7f);
        p.showTitle(net.kyori.adventure.title.Title.title(
            Component.text("BLOODLUST", NamedTextColor.DARK_RED), Component.empty()));
        return true;
    }
}
