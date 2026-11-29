package dev.olympus;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class OlympusPlugin extends JavaPlugin {
    private static OlympusPlugin instance;
    private GodRegistry registry;
    private PlayerManager players;
    private GodMenu menu;
    private Lives lives;
    private Consumables consumables;

    public static OlympusPlugin get() { return instance; }
    public GodRegistry registry() { return registry; }
    public PlayerManager players() { return players; }
    public GodMenu menu() { return menu; }
    public Lives lives() { return lives; }
    public Consumables consumables() { return consumables; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        registry = new GodRegistry();
        players = new PlayerManager(this);
        menu = new GodMenu(this);
        lives = new Lives(this);
        consumables = new Consumables(this);

        getServer().getPluginManager().registerEvents(new AbilityListener(this), this);
        getServer().getPluginManager().registerEvents(menu, this);
        getServer().getPluginManager().registerEvents(lives, this);
        getServer().getPluginManager().registerEvents(consumables, this);

        GodsCommand cmd = new GodsCommand(this);
        getCommand("gods").setExecutor(cmd);
        getCommand("gods").setTabCompleter(cmd);

        // Every 4 ticks: action bar. Every 5th run (about once a second): passive ticks.
        final int[] tick = {0};
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            tick[0]++;
            boolean second = tick[0] % 5 == 0;
            double max = getConfig().getDouble("ultimate.max", 100);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (second) lives.tickVisual(p);
                players.adoptFromItem(p, p.getInventory().getItemInMainHand());
                PlayerData d = players.get(p);
                God g = d.god();
                if (g == null) continue;
                if (second) g.onTick(p);
                if (BlessingItem.isBlessing(p.getInventory().getItemInMainHand())) {
                    p.sendActionBar(Hud.build(g, d, max).append(lives.hud(p)));
                }
            }
        }, 4L, 4L);
    }
}
