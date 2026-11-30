package com.donutcore;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class Events implements Listener {

    private final DonutCore plugin;

    public Events(DonutCore plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.eco().ensure(p.getUniqueId(), p.getName(), plugin.getConfig().getDouble("starting-balance", 1000));
        plugin.board().show(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.board().hide(e.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;

        double reward = plugin.getConfig().getDouble("kill-reward", 250);
        plugin.eco().addKill(killer.getUniqueId());
        plugin.eco().addMoney(killer.getUniqueId(), reward);
        killer.sendMessage(DonutCore.c(plugin.prefix() + "You earned &a$" + Economy.format(reward)
                + " &7for killing &f" + victim.getName() + "&7."));
    }
}
