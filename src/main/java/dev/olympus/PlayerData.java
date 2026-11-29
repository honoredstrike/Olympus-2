package dev.olympus;

import java.util.HashMap;
import java.util.Map;

public class PlayerData {
    private God god;
    private double charge;
    private final Map<String, Long> cooldownEnds = new HashMap<>();

    public God god() { return god; }
    public void god(God g) { this.god = g; }
    public double charge() { return charge; }
    public void setCharge(double c) { this.charge = c; }

    public void addCharge(double amount, double max) {
        charge = Math.min(max, charge + amount);
    }

    public double remaining(String key) {
        long end = cooldownEnds.getOrDefault(key, 0L);
        return Math.max(0, (end - System.currentTimeMillis()) / 1000.0);
    }

    public void setCooldown(String key, double seconds) {
        cooldownEnds.put(key, System.currentTimeMillis() + (long) (seconds * 1000));
    }

    public void reset() {
        charge = 0;
        cooldownEnds.clear();
    }
}
