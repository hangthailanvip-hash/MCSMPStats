package vn.mcsmp;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.Component;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.*;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import java.math.BigDecimal;
import java.util.Random;
import java.util.regex.*;

public class MCSMPStats extends JavaPlugin implements Listener {
    private final Random random = new Random();
    private boolean dupeEnabled = true;
    private static final Pattern SHORT_NUM_PATTERN = Pattern.compile("(?i)^(\\d+(?:\\.\\d+)?)([kmbt])$");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dupeEnabled = getConfig().getBoolean("dupe-enabled", true);
        new StatsExpansion().register();
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    private String expandShortNumbers(String rawCommand) {
        String[] parts = rawCommand.split(" ");
        if (parts.length < 3) return rawCommand;
        String cmd = parts[0].toLowerCase().replaceFirst("^/", "");
        if (cmd.contains(":")) cmd = cmd.substring(cmd.indexOf(":") + 1);
        if (!cmd.matches("pay|money|eco|bal|balance|shards|shard|frozenshards")) return rawCommand;

        boolean modified = false;
        for (int i = 1; i < parts.length; i++) {
            Matcher m = SHORT_NUM_PATTERN.matcher(parts[i]);
            if (m.matches()) {
                BigDecimal val = new BigDecimal(m.group(1));
                BigDecimal mult = switch (m.group(2).toLowerCase()) {
                    case "k" -> new BigDecimal("1000");
                    case "m" -> new BigDecimal("1000000");
                    case "b" -> new BigDecimal("1000000000");
                    case "t" -> new BigDecimal("1000000000000");
                    default -> BigDecimal.ONE;
                };
                parts[i] = val.multiply(mult).stripTrailingZeros().toPlainString();
                modified = true;
            }
        }
        return modified ? String.join(" ", parts) : rawCommand;
    }

    @EventHandler
    public void onPlayerCommand(PlayerCommandPreprocessEvent e) {
        String c = expandShortNumbers(e.getMessage());
        if (!c.equals(e.getMessage())) e.setMessage(c);
    }

    @EventHandler
    public void onServerCommand(ServerCommandEvent e) {
        String c = expandShortNumbers(e.getCommand());
        if (!c.equals(e.getCommand())) e.setCommand(c);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String cmd = command.getName().toLowerCase();
        if (!sender.isOp()) {
            sender.sendMessage("§cBạn không có quyền sử dụng lệnh này!");
            return true;
        }
        if (cmd.equals("framedupe")) {
            if (args.length > 0) {
                if (args[0].equalsIgnoreCase("on")) dupeEnabled = true;
                else if (args[0].equalsIgnoreCase("off")) dupeEnabled = false;
                else { sender.sendMessage("§eCách dùng: §f/framedupe [on|off]"); return true; }
            } else dupeEnabled = !dupeEnabled;
            getConfig().set("dupe-enabled", dupeEnabled);
            saveConfig();
            sender.sendMessage(dupeEnabled ? "§a§l[MCSMP] §fItem Frame Dupe đã §a§lBẬT§f!" : "§c§l[MCSMP] §fItem Frame Dupe đã §c§lTẮT§f!");
            return true;
        }
        if (cmd.matches("gmc|gms|gma|gmsp")) {
            GameMode mode = switch (cmd) {
                case "gmc" -> GameMode.CREATIVE;
                case "gms" -> GameMode.SURVIVAL;
                case "gma" -> GameMode.ADVENTURE;
                default -> GameMode.SPECTATOR;
            };
            Player target = (args.length > 0) ? Bukkit.getPlayerExact(args[0]) : (sender instanceof Player p ? p : null);
            if (target == null) { sender.sendMessage("§cKhông tìm thấy người chơi!"); return true; }
            target.setGameMode(mode);
            target.sendMessage("§a§l[MCSMP] §fĐã chuyển sang chế độ §e" + mode.name() + "§f!");
            return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemFrameHit(EntityDamageByEntityEvent e) {
        if (!dupeEnabled || !(e.getEntity() instanceof ItemFrame frame) || !(e.getDamager() instanceof Player p)) return;
        ItemStack inside = frame.getItem();
        if (inside.getType() == Material.AIR) return;
        if (inside.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox shulker && !shulker.getInventory().isEmpty()) {
            p.sendMessage("§cKhông thể dupe Hộp Shulker đang chứa đồ!");
            return;
        }
        ItemStack clone = inside.clone();
        frame.setItem(null);
        frame.getWorld().dropItemNaturally(frame.getLocation(), clone.clone());
        if (random.nextInt(100) < 50) {
            frame.getWorld().dropItemNaturally(frame.getLocation(), clone.clone());
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.5f);
            p.sendActionBar(Component.text("§a§l✔ NHÂN ĐÔI THÀNH CÔNG (x2)!"));
        } else {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.8f);
            p.sendActionBar(Component.text("§e§l✘ KHÔNG NHÂN ĐÔI ĐƯỢC! (Giữ nguyên đồ gốc)"));
        }
    }

    private static class StatsExpansion extends PlaceholderExpansion {
        @Override public @NotNull String getIdentifier() { return "mcsmp"; }
        @Override public @NotNull String getAuthor() { return "Vuacheatontop"; }
        @Override public @NotNull String getVersion() { return "3.1"; }
        @Override public boolean persist() { return true; }

        @Override
        public String onRequest(OfflinePlayer p, @NotNull String params) {
            if (p == null) return "";
            switch (params.toLowerCase()) {
                case "money":
                    RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
                    if (rsp == null) return "0";
                    double bal = rsp.getProvider().getBalance(p);
                    if (bal >= 1_000_000_000) return String.format("%.1fB", bal / 1_000_000_000);
                    if (bal >= 1_000_000) return String.format("%.1fM", bal / 1_000_000);
                    if (bal >= 1_000) return String.format("%.1fK", bal / 1_000);
                    return String.format("%.0f", bal);
                case "kills": return String.valueOf(p.getStatistic(Statistic.PLAYER_KILLS));
                case "deaths": return String.valueOf(p.getStatistic(Statistic.DEATHS));
                case "playtime":
                    long sec = p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20;
                    return (sec / 3600) + "h " + ((sec % 3600) / 60) + "m";
                default: return null;
            }
        }
    }
}
