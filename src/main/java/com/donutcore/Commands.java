package com.donutcore;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class Commands implements CommandExecutor, TabCompleter {

    private static final Set<Material> UNSAFE = EnumSet.of(
            Material.WATER, Material.LAVA, Material.MAGMA_BLOCK, Material.CACTUS,
            Material.FIRE, Material.SOUL_FIRE, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH);

    private final DonutCore plugin;
    private final Map<UUID, Long> rtpCooldown = new HashMap<>();

    public Commands(DonutCore plugin) { this.plugin = plugin; }

    private void send(CommandSender to, String msg) {
        to.sendMessage(DonutCore.c(plugin.prefix() + msg));
    }

    private double price(Material m) {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("sell-prices");
        return s == null ? 0 : s.getDouble(m.name(), 0);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        Economy eco = plugin.eco();
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {

            case "balance" -> {
                if (args.length >= 1) {
                    UUID id = eco.findByName(args[0]);
                    if (id == null) { send(sender, "&cPlayer not found."); return true; }
                    send(sender, "&f" + eco.nameOf(id) + "&7's balance: &a$" + Economy.format(eco.getMoney(id)));
                } else if (sender instanceof Player p) {
                    send(p, "Balance: &a$" + Economy.format(eco.getMoney(p.getUniqueId())));
                } else {
                    send(sender, "&cUsage: /bal <player>");
                }
            }

            case "pay" -> {
                if (!(sender instanceof Player p)) { send(sender, "&cPlayers only."); return true; }
                if (args.length < 2) { send(p, "&cUsage: /pay <player> <amount>"); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { send(p, "&cThat player is not online."); return true; }
                if (target.equals(p)) { send(p, "&cYou can't pay yourself."); return true; }
                double amt;
                try { amt = Economy.parse(args[1]); }
                catch (NumberFormatException ex) { send(p, "&cInvalid amount. Try 500, 1.5k, 2m."); return true; }
                if (!eco.takeMoney(p.getUniqueId(), amt)) { send(p, "&cYou don't have enough money."); return true; }
                eco.addMoney(target.getUniqueId(), amt);
                send(p, "You paid &f" + target.getName() + " &a$" + Economy.format(amt) + "&7.");
                send(target, "&f" + p.getName() + " &7paid you &a$" + Economy.format(amt) + "&7.");
            }

            case "baltop" -> {
                send(sender, "&d&lTop Balances");
                int rank = 1;
                for (Map.Entry<UUID, Double> e : eco.top(10)) {
                    sender.sendMessage(DonutCore.c("&d#" + rank++ + " &f" + eco.nameOf(e.getKey())
                            + " &8- &a$" + Economy.format(e.getValue())));
                }
            }

            case "sell" -> {
                if (!(sender instanceof Player p)) { send(sender, "&cPlayers only."); return true; }
                String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "hand";
                PlayerInventory inv = p.getInventory();
                double total = 0;
                int items = 0;

                if (mode.equals("hand")) {
                    ItemStack it = inv.getItemInMainHand();
                    double pr = price(it.getType());
                    if (it.getType().isAir() || pr <= 0 || it.hasItemMeta()) {
                        send(p, "&cYou can't sell that item.");
                        return true;
                    }
                    total = pr * it.getAmount();
                    items = it.getAmount();
                    inv.setItemInMainHand(null);
                } else if (mode.equals("all")) {
                    ItemStack[] contents = inv.getStorageContents();
                    for (int i = 0; i < contents.length; i++) {
                        ItemStack it = contents[i];
                        if (it == null || it.getType().isAir() || it.hasItemMeta()) continue;
                        double pr = price(it.getType());
                        if (pr <= 0) continue;
                        total += pr * it.getAmount();
                        items += it.getAmount();
                        inv.setItem(i, null);
                    }
                    if (items == 0) { send(p, "&cNothing sellable in your inventory."); return true; }
                } else {
                    send(p, "&cUsage: /sell <hand|all>");
                    return true;
                }
                eco.addMoney(p.getUniqueId(), total);
                send(p, "Sold &f" + items + " &7item(s) for &a$" + Economy.format(total) + "&7.");
            }

            case "worth" -> {
                if (!(sender instanceof Player p)) { send(sender, "&cPlayers only."); return true; }
                ItemStack it = p.getInventory().getItemInMainHand();
                double pr = price(it.getType());
                if (it.getType().isAir() || pr <= 0) send(p, "&cThat item can't be sold.");
                else send(p, "Worth: &a$" + Economy.format(pr) + " &7each, &a$"
                        + Economy.format(pr * it.getAmount()) + " &7for the stack.");
            }

            case "shards" -> {
                if (!(sender instanceof Player p)) { send(sender, "&cPlayers only."); return true; }
                send(p, "Shards: &d" + eco.getShards(p.getUniqueId()));
            }

            case "rtp" -> {
                if (!(sender instanceof Player p)) { send(sender, "&cPlayers only."); return true; }
                long cd = plugin.getConfig().getLong("rtp.cooldown-seconds", 30) * 1000L;
                Long last = rtpCooldown.get(p.getUniqueId());
                long now = System.currentTimeMillis();
                if (last != null && now - last < cd && !p.hasPermission("donutcore.admin")) {
                    send(p, "&cWait &f" + ((cd - (now - last)) / 1000 + 1) + "s &cbefore using /rtp again.");
                    return true;
                }
                rtpCooldown.put(p.getUniqueId(), now);
                World w = Bukkit.getWorld(plugin.getConfig().getString("rtp.world", "world"));
                if (w == null) w = p.getWorld();
                send(p, "Finding a safe spot...");
                rtpAttempt(p, w, 0);
            }

            case "donutcore" -> {
                if (args.length == 0) { send(sender, "&7/dc reload | givemoney <p> <amt> | giveshards <p> <amt>"); return true; }
                switch (args[0].toLowerCase(Locale.ROOT)) {
                    case "reload" -> { plugin.reloadConfig(); send(sender, "Config reloaded."); }
                    case "givemoney", "giveshards" -> {
                        if (args.length < 3) { send(sender, "&cUsage: /dc " + args[0] + " <player> <amount>"); return true; }
                        UUID id = plugin.eco().findByName(args[1]);
                        if (id == null) { send(sender, "&cPlayer not found."); return true; }
                        double amt;
                        try { amt = Economy.parse(args[2]); }
                        catch (NumberFormatException ex) { send(sender, "&cInvalid amount."); return true; }
                        if (args[0].equalsIgnoreCase("givemoney")) plugin.eco().addMoney(id, amt);
                        else plugin.eco().addShards(id, (long) amt);
                        send(sender, "Gave &f" + (long) amt + " &7to &f" + plugin.eco().nameOf(id) + "&7.");
                    }
                    default -> send(sender, "&cUnknown subcommand.");
                }
            }
        }
        return true;
    }

    private void rtpAttempt(Player p, World w, int tries) {
        if (tries >= 8) {
            send(p, "&cCouldn't find a safe location. Try again.");
            rtpCooldown.remove(p.getUniqueId());
            return;
        }
        int min = plugin.getConfig().getInt("rtp.min-distance", 500);
        int max = Math.max(min + 1, plugin.getConfig().getInt("rtp.max-distance", 8000));
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        final int x = (rnd.nextBoolean() ? 1 : -1) * rnd.nextInt(min, max + 1);
        final int z = (rnd.nextBoolean() ? 1 : -1) * rnd.nextInt(min, max + 1);

        w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!p.isOnline()) return;
                    int y = w.getHighestBlockYAt(x, z);
                    Material ground = w.getBlockAt(x, y, z).getType();
                    if (UNSAFE.contains(ground) || ground.name().endsWith("LEAVES")) {
                        rtpAttempt(p, w, tries + 1);
                        return;
                    }
                    Location loc = new Location(w, x + 0.5, y + 1, z + 0.5);
                    p.teleportAsync(loc).thenAccept(ok -> {
                        if (ok) send(p, "Teleported to &f" + x + ", " + (y + 1) + ", " + z + "&7.");
                    });
                }));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            switch (name) {
                case "balance", "pay" -> Bukkit.getOnlinePlayers().forEach(pl -> out.add(pl.getName()));
                case "sell" -> out.addAll(List.of("hand", "all"));
                case "donutcore" -> out.addAll(List.of("reload", "givemoney", "giveshards"));
            }
        } else if (args.length == 2 && name.equals("donutcore")) {
            Bukkit.getOnlinePlayers().forEach(pl -> out.add(pl.getName()));
        }
        String prefix = args.length > 0 ? args[args.length - 1].toLowerCase(Locale.ROOT) : "";
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(prefix));
        return out;
    }
}
