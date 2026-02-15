package com.kasarlar.milkymoney.listeners;

import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.economy.EconomyManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class DeathPenaltyListener implements Listener {

    private final EconomyManager economy;
    private final EconomyConfig config;

    public DeathPenaltyListener(EconomyManager economy, EconomyConfig config) {
        this.economy = economy;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        double balance = economy.getBalance(player.getUniqueId());

        if (balance <= 0) return;

        double penalty = balance * (config.deathPenaltyPercent / 100.0);
        penalty = Math.min(penalty, config.deathPenaltyMax);
        penalty = Math.round(penalty * 100.0) / 100.0;

        if (penalty > 0) {
            economy.withdraw(player.getUniqueId(), penalty);
            player.sendMessage(Component.text(
                "Öldün! -" + formatMoney(penalty) + config.currencySymbol + " ceza kesildi.",
                NamedTextColor.RED
            ));
        }
    }

    private String formatMoney(double amount) {
        if (amount == (long) amount) {
            return String.valueOf((long) amount);
        }
        return String.format("%.2f", amount);
    }
}
