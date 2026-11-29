package dev.olympus;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Action-bar ability readout using the resource pack's icon font. */
public final class Hud {
    private static final Key FONT = Key.key("olympus", "icons");

    private Hud() {}

    private static Component icon(God g, int i) {
        return Component.text(String.valueOf((char) (g.iconBase() + i))).font(FONT).color(NamedTextColor.WHITE);
    }

    private static Component slot(God g, PlayerData d, int i, String key) {
        double left = d.remaining(key);
        Component status = left > 0
            ? Component.text(String.format("%.1fs", left), NamedTextColor.RED)
            : Component.text("Ready", NamedTextColor.GREEN);
        return Component.empty().append(icon(g, i)).append(Component.text(" ")).append(status);
    }

    public static Component build(God g, PlayerData d, double max) {
        Component sep = Component.text("  |  ", NamedTextColor.DARK_GRAY);
        Component ult = d.charge() >= max
            ? Component.text("READY (F)", NamedTextColor.GOLD)
            : Component.text((int) (d.charge() / max * 100) + "%", NamedTextColor.GRAY);
        return Component.empty()
            .append(slot(g, d, 0, "a1")).append(sep)
            .append(slot(g, d, 1, "a2")).append(sep)
            .append(icon(g, 2)).append(Component.text(" ")).append(ult);
    }
}
