package com.donutcore;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Simple built-in economy: money, shards and kills, saved to data.yml. */
public final class Economy {

    private final DonutCore plugin;
    private final File file;
    private final Map<UUID, Double> money = new ConcurrentHashMap<>();
    private final Map<UUID, Long> shards = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> kills = new ConcurrentHashMap<>();
    private final Map<UUID, String> names = new ConcurrentHashMap<>();

    public Economy(DonutCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("players");
        if (s == null) return;
        for (String key : s.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                money.put(id, s.getDouble(key + ".money"));
                shards.put(id, s.getLong(key + ".shards"));
                kills.put(id, s.getInt(key + ".kills"));
                String n = s.getString(key + ".name");
                if (n != null) names.put(id, n);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    public synchronized void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (UUID id : money.keySet()) {
            String p = "players." + id;
            y.set(p + ".name", names.get(id));
            y.set(p + ".money", money.getOrDefault(id, 0.0));
            y.set(p + ".shards", shards.getOrDefault(id, 0L));
            y.set(p + ".kills", kills.getOrDefault(id, 0));
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save data.yml: " + e.getMessage());
        }
    }

    public void ensure(UUID id, String name, double startingBalance) {
        names.put(id, name);
        money.putIfAbsent(id, startingBalance);
        shards.putIfAbsent(id, 0L);
        kills.putIfAbsent(id, 0);
    }

    public boolean hasAccount(UUID id) { return money.containsKey(id); }

    public double getMoney(UUID id) { return money.getOrDefault(id, 0.0); }
    public void addMoney(UUID id, double amt) { money.merge(id, amt, Double::sum); }

    public boolean takeMoney(UUID id, double amt) {
        double bal = getMoney(id);
        if (bal < amt) return false;
        money.put(id, bal - amt);
        return true;
    }

    public long getShards(UUID id) { return shards.getOrDefault(id, 0L); }
    public void addShards(UUID id, long amt) { shards.merge(id, amt, Long::sum); }

    public int getKills(UUID id) { return kills.getOrDefault(id, 0); }
    public void addKill(UUID id) { kills.merge(id, 1, Integer::sum); }

    public String nameOf(UUID id) {
        String n = names.get(id);
        if (n != null) return n;
        n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? "Unknown" : n;
    }

    public UUID findByName(String name) {
        for (Map.Entry<UUID, String> e : names.entrySet()) {
            if (e.getValue().equalsIgnoreCase(name)) return e.getKey();
        }
        return null;
    }

    public List<Map.Entry<UUID, Double>> top(int n) {
        List<Map.Entry<UUID, Double>> list = new ArrayList<>(money.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list.subList(0, Math.min(n, list.size()));
    }

    /** 1500 -> 1.5K, 2_000_000 -> 2M ... */
    public static String format(double v) {
        if (v >= 1_000_000_000_000d) return trim(v / 1_000_000_000_000d) + "T";
        if (v >= 1_000_000_000d) return trim(v / 1_000_000_000d) + "B";
        if (v >= 1_000_000d) return trim(v / 1_000_000d) + "M";
        if (v >= 1_000d) return trim(v / 1_000d) + "K";
        return trim(v);
    }

    private static String trim(double v) {
        String s = String.format(Locale.US, "%.2f", v);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }

    /** Parses 100, 1.5k, 2m, 3b, 1t. Throws NumberFormatException if invalid or not positive. */
    public static double parse(String input) {
        String s = input.toLowerCase(Locale.ROOT).replace(",", "").trim();
        double mult = 1;
        if (s.endsWith("k")) mult = 1e3;
        else if (s.endsWith("m")) mult = 1e6;
        else if (s.endsWith("b")) mult = 1e9;
        else if (s.endsWith("t")) mult = 1e12;
        if (mult != 1) s = s.substring(0, s.length() - 1);
        double v = Double.parseDouble(s) * mult;
        if (Double.isNaN(v) || Double.isInfinite(v) || v <= 0) throw new NumberFormatException("bad amount");
        return v;
    }
}
