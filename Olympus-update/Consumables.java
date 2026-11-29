package dev.olympus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.block.Block;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Three single-use items: Vase (place it, then break it for a new god), Fate Coin (right-click: re-rolls your god) and Caduceus (place it down: restores 1 life). */
public class Consumables implements Listener {
    public static final String REROLL = "reroll";
    public static final String RESTORE = "restore";
    public static final String VASE = "vase";

    private final OlympusPlugin plugin;
    private final NamespacedKey key;
    private final Random rng = new Random();
    private final Set<String> vases = new HashSet<>();
    private final File vaseFile;

    public Consumables(OlympusPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "consumable");
        this.vaseFile = new File(plugin.getDataFolder(), "vases.yml");
        if (vaseFile.exists()) vases.addAll(YamlConfiguration.loadConfiguration(vaseFile).getStringList("vases"));
    }

    public static boolean validType(String t) { return REROLL.equals(t) || RESTORE.equals(t) || VASE.equals(t); }

    private static String id(Block b) {
        return b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ();
    }

    private void saveVases() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("vases", new java.util.ArrayList<>(vases));
        try { plugin.getDataFolder().mkdirs(); y.save(vaseFile); } catch (IOException ignored) { }
    }

    public ItemStack create(String type, int amount) {
        boolean reroll = REROLL.equals(type);
        boolean vase = VASE.equals(type);
        ItemStack it = new ItemStack(vase ? Material.DECORATED_POT : reroll ? Material.NAUTILUS_SHELL : Material.LIGHTNING_ROD, Math.max(1, amount));
        ItemMeta m = it.getItemMeta();
        TextColor color = vase ? TextColor.color(0xD9783A) : reroll ? TextColor.color(0xE8C547) : TextColor.color(0xFFB347);
        m.displayName(Component.text(vase ? "Vase of the Fates" : reroll ? "Fate Coin" : "Caduceus", color, TextDecoration.BOLD)
            .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(vase ? "A sealed vase. What waits inside?" : reroll ? "A coin spun by the Fates." : "The winged staff of the healer.", NamedTextColor.GRAY)
            .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("Rare", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        lore.add(Component.text(vase ? "PLACE, THEN BREAK" : reroll ? "RIGHT-CLICK" : "PLACE DOWN", NamedTextColor.GOLD, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(vase ? "Place it down and smash it to replace your Blessing with a random different god." : reroll ? "Re-rolls your Blessing into a random different god." : "Restores 1 life and mends your Blessing one step.",
            NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(vase ? "Shatters when broken." : "Consumed on use.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
        m.lore(lore);
        m.setItemModel(new NamespacedKey("olympus", vase ? "vase" : reroll ? "fate_coin" : "caduceus"));
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, type);
        it.setItemMeta(m);
        return it;
    }

    private String typeOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        String type = typeOf(hand);
        if (type == null) return;
        if (RESTORE.equals(type) || VASE.equals(type)) return;   // these work when placed (see onPlace)
        e.setCancelled(true);
        if (REROLL.equals(type) && reroll(p)) hand.setAmount(hand.getAmount() - 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onVasePlace(BlockPlaceEvent e) {
        if (!VASE.equals(typeOf(e.getItemInHand()))) return;
        vases.add(id(e.getBlockPlaced()));
        saveVases();
        e.getPlayer().sendActionBar(Component.text("Break the vase to learn your fate.", NamedTextColor.GOLD));
    }

    @EventHandler(ignoreCancelled = true)
    public void onVaseBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!vases.remove(id(b))) return;
        saveVases();
        e.setDropItems(false);
        e.setExpToDrop(0);
        Location c = b.getLocation().add(0.5, 0.5, 0.5);
        b.getWorld().spawnParticle(Particle.BLOCK, c, 40, 0.3, 0.3, 0.3, 0.1, Material.TERRACOTTA.createBlockData());
        b.getWorld().playSound(c, Sound.BLOCK_DECORATED_POT_SHATTER, 1f, 0.9f);
        if (!reroll(e.getPlayer())) e.getPlayer().sendActionBar(Component.text("The vase is empty.", NamedTextColor.GRAY));
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (!RESTORE.equals(typeOf(e.getItemInHand()))) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Location at = e.getBlockPlaced().getLocation().add(0.5, 1.0, 0.5);
        if (!restore(p, at)) return;
        ItemStack held = p.getInventory().getItem(e.getHand());
        if (held != null) held.setAmount(held.getAmount() - 1);
    }

    private boolean reroll(Player p) {
        God current = plugin.players().get(p).god();
        List<God> options = new ArrayList<>();
        for (God g : plugin.registry().all()) if (g != current) options.add(g);
        if (options.isEmpty()) return false;
        God next = options.get(rng.nextInt(options.size()));
        plugin.players().setGod(p, next);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
        p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1, 0), 60, 0.5, 0.8, 0.5, 0.6);
        p.showTitle(Title.title(
            Component.text("Blessing of " + next.displayName(), next.color(), TextDecoration.BOLD),
            Component.text("The Fates have chosen", NamedTextColor.GRAY),
            Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))));
        return true;
    }

    private boolean restore(Player p, Location at) {
        Lives lives = plugin.lives();
        int now = lives.get(p);
        if (now >= lives.max()) {
            p.sendActionBar(Component.text("Your Blessing is already whole.", NamedTextColor.GRAY));
            return false;
        }
        lives.set(p, now + 1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 1.6f);
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.2, 0), 8, 0.4, 0.5, 0.4, 0);
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 25, 0.4, 0.7, 0.4, 0.05);
        p.sendActionBar(Component.text("Restored. " + lives.get(p) + "/" + lives.max() + " lives.", NamedTextColor.GOLD));
        spawnStatue(at);
        return true;
    }

    /** A caduceus statue that rises from the ground for a few seconds, then fades away. */
    private void spawnStatue(Location at) {
        ItemDisplay statue = at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(create(RESTORE, 1));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setTransformation(new Transformation(new Vector3f(0f, 0f, 0f), new Quaternionf(),
                new Vector3f(2f, 2f, 2f), new Quaternionf()));
            d.setPersistent(false);
        });
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (!statue.isValid() || t++ > 70) { statue.remove(); cancel(); return; }
                double a = t * 0.4;
                Location c = at.clone();
                at.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a) * 0.7, (t % 20) * 0.1, Math.sin(a) * 0.7), 1, 0, 0, 0, 0);
                at.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a + Math.PI) * 0.7, (t % 20) * 0.1, Math.sin(a + Math.PI) * 0.7), 1, 0, 0, 0, 0);
                if (t % 10 == 0) at.getWorld().spawnParticle(Particle.HEART, c.clone().add(0, 1.8, 0), 2, 0.3, 0.2, 0.3, 0);
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }
}
