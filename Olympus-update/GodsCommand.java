package dev.olympus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class GodsCommand implements CommandExecutor, TabCompleter {
    private final OlympusPlugin plugin;

    public GodsCommand(OlympusPlugin plugin) { this.plugin = plugin; }

    private static void say(CommandSender s, String msg) {
        s.sendMessage(Component.text(msg, NamedTextColor.GRAY));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player p) plugin.menu().open(p);
            else say(sender, "Players only. Try /gods list");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "list" -> {
                StringBuilder sb = new StringBuilder("Blessings: ");
                plugin.registry().all().forEach(g -> sb.append(g.id()).append(' '));
                say(sender, sb.toString().trim());
            }
            case "set" -> {
                if (args.length < 2) { say(sender, "Usage: /gods set <god> [player]"); return true; }
                God g = plugin.registry().get(args[1]);
                if (g == null) { say(sender, "Unknown god. Try /gods list"); return true; }
                Player target = args.length > 2 ? Bukkit.getPlayer(args[2]) : (sender instanceof Player p ? p : null);
                if (target == null) { say(sender, "No such player."); return true; }
                if (!target.equals(sender) && !sender.hasPermission("olympus.admin")) { say(sender, "No permission."); return true; }
                plugin.players().setGod(target, g);
                say(sender, target.getName() + " now has the Blessing of " + g.displayName() + ".");
            }
            case "clear" -> {
                if (sender instanceof Player p) {
                    plugin.players().setGod(p, null);
                    say(sender, "Blessing removed.");
                }
            }
            case "charge" -> {
                if (!sender.hasPermission("olympus.admin")) { say(sender, "No permission."); return true; }
                Player target = args.length > 1 ? Bukkit.getPlayer(args[1]) : (sender instanceof Player p ? p : null);
                if (target == null) { say(sender, "No such player."); return true; }
                plugin.players().get(target).setCharge(plugin.getConfig().getDouble("ultimate.max", 100));
                say(sender, "Ultimate charged for " + target.getName() + ".");
            }
            case "lives" -> {
                // /gods lives [player]   |   /gods lives set|add <player> <n>
                if (args.length >= 4 && (args[1].equalsIgnoreCase("set") || args[1].equalsIgnoreCase("add"))) {
                    if (!sender.hasPermission("olympus.admin")) { say(sender, "No permission."); return true; }
                    Player t = Bukkit.getPlayer(args[2]);
                    if (t == null) { say(sender, "No such player."); return true; }
                    int n;
                    try { n = Integer.parseInt(args[3]); } catch (NumberFormatException ex) { say(sender, "Give a number."); return true; }
                    plugin.lives().set(t, args[1].equalsIgnoreCase("set") ? n : plugin.lives().get(t) + n);
                    say(sender, t.getName() + " now has " + plugin.lives().get(t) + "/" + plugin.lives().max() + " lives.");
                } else {
                    Player t = args.length > 1 ? Bukkit.getPlayer(args[1]) : (sender instanceof Player p ? p : null);
                    if (t == null) { say(sender, "Usage: /gods lives [player]"); return true; }
                    say(sender, t.getName() + " has " + plugin.lives().get(t) + "/" + plugin.lives().max() + " lives.");
                }
            }
            case "give" -> {
                // /gods give <reroll|restore|vase> [player] [amount]
                if (!sender.hasPermission("olympus.admin")) { say(sender, "No permission."); return true; }
                if (args.length < 2 || !Consumables.validType(args[1].toLowerCase())) {
                    say(sender, "Usage: /gods give <reroll|restore|vase> [player] [amount]");
                    return true;
                }
                Player t = args.length > 2 ? Bukkit.getPlayer(args[2]) : (sender instanceof Player p ? p : null);
                if (t == null) { say(sender, "No such player."); return true; }
                int n = 1;
                if (args.length > 3) {
                    try { n = Math.max(1, Math.min(64, Integer.parseInt(args[3]))); }
                    catch (NumberFormatException ex) { say(sender, "Amount must be a number."); return true; }
                }
                t.getInventory().addItem(plugin.consumables().create(args[1].toLowerCase(), n))
                    .values().forEach(left -> t.getWorld().dropItemNaturally(t.getLocation(), left));
                say(sender, "Gave " + n + " " + args[1].toLowerCase() + " to " + t.getName() + ".");
            }
            case "reload" -> {
                if (!sender.hasPermission("olympus.admin")) { say(sender, "No permission."); return true; }
                plugin.reloadConfig();
                say(sender, "Olympus config reloaded.");
            }
            default -> say(sender, "Usage: /gods [list|set|clear|charge|lives|give|reload]");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("list", "set", "clear", "charge", "lives", "give", "reload")) if (s.startsWith(args[0].toLowerCase())) out.add(s);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (String s : List.of("reroll", "restore", "vase")) if (s.startsWith(args[1].toLowerCase())) out.add(s);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            plugin.registry().all().forEach(g -> { if (g.id().startsWith(args[1].toLowerCase())) out.add(g.id()); });
        }
        return out;
    }
}
