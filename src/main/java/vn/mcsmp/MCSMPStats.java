package vn.mcsmp;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class MCSMPStats extends JavaPlugin {
    @Override
    public void onEnable() {
        new StatsExpansion().register();
        getLogger().info("MCSMPStats da hoat dong!");
    }

    private static class StatsExpansion extends PlaceholderExpansion {
        @Override public @NotNull String getIdentifier() { return "mcsmp"; }
        @Override public @NotNull String getAuthor() { return "Vuacheatontop"; }
        @Override public @NotNull String getVersion() { return "1.0"; }
        @Override public boolean persist() { return true; }

        @Override
        public String onRequest(OfflinePlayer player, @NotNull String params) {
            if (player == null) return "";
            switch (params.toLowerCase()) {
                case "money":
                    RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
                    if (rsp == null) return "0";
                    double bal = rsp.getProvider().getBalance(player);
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
