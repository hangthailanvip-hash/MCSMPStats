package vn.mcsmp;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.Component;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
        getLogger().info("MCSMPStats v3.0 (Money + Shards k/m/b/t & Safe Dupe) da hoat dong!");
    }

    // --- TỰ ĐỔI K, M, B, T CHO CẢ LỆNH TIỀN VÀ LỆNH SHARDS ---
    private String expandShortNumbers(String rawCommand) {
        String[] parts = rawCommand.split(" ");
        if (parts.length < 3) return rawCommand;

        String cmd = parts[0].toLowerCase();
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        if (cmd.contains(":")) cmd = cmd.substring(cmd.indexOf(":") + 1);

        if (!cmd.equals("pay") && !cmd.equals("money") && !cmd.equals("eco") && !cmd.equals("bal") && !cmd.equals("balance")
                && !cmd.equals("shards") && !cmd.equals("shard") && !cmd.equals("frozenshards")) {
            return rawCommand;
        }

        boolean modified = false;
        for (int i = 1; i < parts.length; i++) {
            Matcher matcher = SHORT_NUM_PATTERN.matcher(parts[i]);
            if (matcher.matches()) {
                BigDecimal value = new BigDecimal(matcher.group(1));
                String suffix = matcher.group(2).toLowerCase();
                BigDecimal multiplier = switch (suffix) {
                    case "k" -> new BigDecimal("1000");
                    case "m" -> new BigDecimal("1000000");
                    case "b" -> new BigDecimal("1000000000");
                    case "t" -> new BigDecimal("1000000000000");
                    default -> BigDecimal.ONE;
                };
                parts[i] = value.multiply(multiplier).stripTrailingZeros().toPlainString();
                modified = true;
            }
        }
        return modified ? String.join(" ", parts) : rawCommand;
    }

    @EventHandler
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        String converted = expandShortNumbers(event.getMessage());
        if (!converted.equals(event.getMessage())) {
            event.setMessage(converted);
        }
    }

    @EventHandler
    public void onServerCommand(ServerCommandEvent event) {
        String converted = expandShortNumbers(event.getCommand());
        if (!converted.equals(event.getCommand())) {
            event.setCommand(converted);
        }
    }

    // --- LỆNH ADMIN BẬT / TẮT DUPE (/framedupe) ---
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("framedupe")) return false;

        if (!sender.isOp()) {
            sender.sendMessage("§cBạn không có quyền sử dụng lệnh này!");
            return true;
        }

        if (args.length > 0) {
            if (args[0].equalsIgnoreCase("on")) {
                dupeEnabled = true;
            } else if (args[0].equalsIgnoreCase("off")) {
                dupeEnabled = false;
            } else {
                sender.sendMessage("§eCách dùng: §f/framedupe [on|off]");
                return true;
            }
        } else {
            dupeEnabled = !dupeEnabled;
        }

        getConfig().set("dupe-enabled", dupeEnabled);
        saveConfig();

        if (dupeEnabled) {
            sender.sendMessage("§a§l[MCSMP] §fItem Frame Dupe đã §a§lBẬT§f!");
        } else {
            sender.sendMessage("§c§l[MCSMP] §fItem Frame Dupe đã §c§lTẮT§f!");
        }
        return true;
    }

    // --- ITEM FRAME DUPE 50/50 AN TOÀN (50% x2 / 50% GIỮ NGUYÊN 1 MÓN GỐC) ---
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemFrameHit(EntityDamageByEntityEvent event) {
        if (!dupeEnabled) return;
        if (!(event.getEntity() instanceof ItemFrame frame)) return;
        if (!(event.getDamager() instanceof Player player)) return;

        ItemStack inside = frame.getItem();
        if (inside.getType() == Material.AIR) return;

        if (inside.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox shulker) {
            if (!shulker.getInventory().isEmpty()) {
                player.sendMessage("§cKhông thể dupe Hộp Shulker đang chứa đồ bên trong!");
                return;
            }
        }

        ItemStack clonedItem = inside.clone();
        frame.setItem(null);

        if (random.nextInt(100) < 50) {
            frame.getWorld().dropItemNaturally(frame.getLocation(), clonedItem.clone());
            frame.getWorld().dropItemNaturally(frame.getLocation(), clonedItem.clone());
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.5f);
            player.sendActionBar(Component.text("§a§l✔ NHÂN ĐÔI THÀNH CÔNG (x2)!"));
        } else {
            frame.getWorld().dropItemNaturally(frame.getLocation(), clonedItem.clone());
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.8f);
            player.sendActionBar(Component.text("§e§l✘ KHÔNG NHÂN ĐÔI ĐƯỢC! (Giữ nguyên đồ gốc)"));
        }
    }

    // --- BẢNG ĐIỂM PLACEHOLDERAPI (B, M, K) ---
    private static class StatsExpansion extends PlaceholderExpansion {
        @Override public @NotNull String getIdentifier() { return "mcsmp"; }
        @Override public @NotNull String getAuthor() { return "Vuacheatontop"; }
        @Override public @NotNull String getVersion() { return "3.0"; }
        @Override public boolean persist() { return true; }

        @Override
        public String onRequest(OfflinePlayer player, @NotNull String params) {
            if (player == null) return "";
            switch (params.toLowerCase()) {
                case "money":
                    RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
                    if (rsp == null) return "0";
                    double bal = rsp.getProvider().getBalance(player);
                    if (bal >= 1_000_000_000) return String.format("%.1fB", bal / 1_000_000_000);
                    if (bal >= 1_000_000) return String.format("%.1fM", bal / 1_000_000);
                    if (bal >= 1_000) return String.format("%.1fK", bal / 1_000);
                    return String.format("%.0f", bal);
                case "kills":
                    return String.valueOf(player.getStatistic(Statistic.PLAYER_KILLS));
                case "deaths":
                    return String.valueOf(player.getStatistic(Statistic.DEATHS));
                case "playtime":
                    long seconds = player.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20;
                    long hours = seconds / 3600;
                    long mins = (seconds % 3600) / 60;
                    return hours + "h " + mins + "m";
                default:
                    return null;
            }
        }
    }
}
