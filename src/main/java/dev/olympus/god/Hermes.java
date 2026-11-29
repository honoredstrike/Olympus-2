package dev.olympus.god;

import dev.olympus.CombatUtil;
import dev.olympus.God;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class Hermes extends God {
    private static final Color LIME = Color.fromRGB(170, 230, 60);
    private final Map<UUID, Long> slipUntil = new HashMap<>();

    public Hermes() {
        super("hermes", "Hermes", NamedTextColor.GREEN, Material.FEATHER, "Messenger of the Gods");
    }

    @Override
    public int iconBase() { return 0xE060; }

    @Override
    public String[] describe() {
        return new String[] {
            "Passive: constant speed and no fall damage.",
            "Right-click: Blink, a short-range dash through the air.",
            "Sneak + right-click: Leave a decoy and turn briefly invisible.",
            "Swap hands (F): Time Slip, double speed and every hit slows."
        };
    }

    private boolean slipping(Player p) {
        return slipUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis();
    }

    @Override
    public void onTick(Player p) {
        if (!slipping(p)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, (int) num("speed-amplifier", 1)));
        }
        slipUntil.entrySet().removeIf(en -> en.getValue() < System.currentTimeMillis());
    }

    @Override
    public void onDamageTaken(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true);
    }

    @Override
    public void onDamageDealt(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
        if (slipping(p)) victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 2));
    }

    @Override
    public boolean activeOne(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        double range = num("blink-range", 10);
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        double d = r == null ? range : Math.max(0, eye.distance(r.getHitPosition().toLocation(p.getWorld())) - 1.0);
        if (d < 1) {
            p.sendActionBar(Component.text("No room to blink", NamedTextColor.GRAY));
            return false;
        }
        Location from = p.getLocation().add(0, 1, 0);
        Location dest = p.getLocation().add(dir.clone().multiply(d));
        if (dest.getBlock().getType().isSolid()) dest.add(0, 1, 0);
        CombatUtil.beam(from, dest.clone().add(0, 1, 0), LIME);
        p.teleport(dest);
        p.setFallDistance(0);
        p.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.5f);
        return true;
    }

    @Override
    public boolean activeTwo(Player p) {
        final Location loc = p.getLocation();
        final ArmorStand stand = p.getWorld().spawn(loc, ArmorStand.class);
        stand.customName(Component.text(p.getName(), NamedTextColor.GREEN));
        stand.setArms(true);
        stand.setBasePlate(false);
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(p);
        head.setItemMeta(sm);
        stand.getEquipment().setHelmet(head);

        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, (int) (num("decoy-invisible-seconds", 3) * 20), 0));
        p.getWorld().spawnParticle(Particle.CLOUD, loc.clone().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.05);
        p.getWorld().playSound(loc, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1.3f);

        final int life = (int) (num("decoy-lifetime-seconds", 5) * 20);
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!stand.isValid() || t >= life) {
                    if (stand.isValid()) {
                        stand.getWorld().spawnParticle(Particle.CLOUD, stand.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.03);
                        stand.remove();
                    }
                    cancel();
                    return;
                }
                for (Entity e : stand.getNearbyEntities(15, 15, 15)) {
                    if (e instanceof Mob m && m.getTarget() != null && m.getTarget().equals(p)) m.setTarget(stand);
                }
                t += 10;
            }
        }.runTaskTimer(plugin(), 0L, 10L);
        return true;
    }

    @Override
    public boolean ultimate(Player p) {
        long ms = (long) (num("slip-duration-seconds", 8) * 1000);
        slipUntil.put(p.getUniqueId(), System.currentTimeMillis() + ms);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, (int) (ms / 50), 3));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_EYE_LAUNCH, 1f, 1.5f);
        CombatUtil.expandingRing(p.getLocation(), 4, LIME);
        return true;
    }
}
