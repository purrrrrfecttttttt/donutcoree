package com.donutcore;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class DonutCore extends JavaPlugin {

    private Economy economy;
    private Board board;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        economy = new Economy(this);
        economy.load();
        board = new Board(this);

        Commands commands = new Commands(this);
        for (String name : new String[]{"balance", "pay", "baltop", "sell", "worth", "shards", "rtp", "donutcore"}) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(commands);
                cmd.setTabCompleter(commands);
            }
        }
        getServer().getPluginManager().registerEvents(new Events(this), this);

        // Autosave every 5 minutes
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, economy::save, 6000L, 6000L);

        // Playtime shards
        long minutes = Math.max(1, getConfig().getLong("shards.playtime-minutes", 10));
        long amount = getConfig().getLong("shards.playtime-amount", 1);
        long ticks = minutes * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                economy.addShards(p.getUniqueId(), amount);
                p.sendMessage(c(prefix() + "You earned &d" + amount + " shard(s) &7for playing!"));
            }
        }, ticks, ticks);

        // Scoreboard refresh
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) board.update(p);
        }, 20L, 20L);

        // Handle /reload
        for (Player p : Bukkit.getOnlinePlayers()) {
            economy.ensure(p.getUniqueId(), p.getName(), getConfig().getDouble("starting-balance", 1000));
            board.show(p);
        }
        getLogger().info("DonutCore enabled.");
    }

    @Override
    public void onDisable() {
        if (economy != null) economy.save();
    }

    public Economy eco() { return economy; }
    public Board board() { return board; }

    public String prefix() { return getConfig().getString("prefix", "&d&lDonut &8» &7"); }

    public static Component c(String legacyAmpersand) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(legacyAmpersand);
    }
}
