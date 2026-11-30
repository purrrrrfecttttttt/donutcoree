package com.donutcore;

import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Flicker-free sidebar scoreboard using teams. */
public final class Board {

    private static final int LINES = 8;
    private final DonutCore plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();

    public Board(DonutCore plugin) { this.plugin = plugin; }

    public void show(Player p) {
        Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective o = sb.registerNewObjective("donut", Criteria.DUMMY,
                DonutCore.c(plugin.getConfig().getString("scoreboard-title", "&d&lDONUT SMP")));
        o.setDisplaySlot(DisplaySlot.SIDEBAR);

        for (int i = 0; i < LINES; i++) {
            Team t = sb.registerNewTeam("l" + i);
            String entry = "\u00A7" + Integer.toHexString(i) + "\u00A7r";
            t.addEntry(entry);
            o.getScore(entry).setScore(LINES - i);
        }
        boards.put(p.getUniqueId(), sb);
        p.setScoreboard(sb);
        update(p);
    }

    public void hide(Player p) {
        boards.remove(p.getUniqueId());
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    public void update(Player p) {
        Scoreboard sb = boards.get(p.getUniqueId());
        if (sb == null) return;
        UUID id = p.getUniqueId();
        Economy eco = plugin.eco();

        long ticks = p.getStatistic(Statistic.PLAY_ONE_MINUTE);
        long minutes = ticks / 20 / 60;
        String playtime = (minutes / 60) + "h " + (minutes % 60) + "m";

        String[] lines = new String[]{
                "",
                "&d&l$ &fMoney: &a$" + Economy.format(eco.getMoney(id)),
                "&d&l\u2726 &fShards: &d" + eco.getShards(id),
                "&d&l\u2694 &fKills: &c" + eco.getKills(id),
                "&d&l\u231A &fPlaytime: &e" + playtime,
                "&d&l\u263B &fOnline: &b" + Bukkit.getOnlinePlayers().size(),
                "",
                "&d" + plugin.getConfig().getString("server-ip", "play.yourserver.net")
        };
        for (int i = 0; i < LINES; i++) {
            Team t = sb.getTeam("l" + i);
            if (t != null) t.prefix(DonutCore.c(lines[i]));
        }
    }
}
