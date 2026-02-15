package com.kasarlar.milkymoney.listeners;

import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.earning.FishingReward;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;

public class FishingListener implements Listener {

    private final FishingReward fishingReward;
    private final EconomyConfig config;

    public FishingListener(FishingReward fishingReward, EconomyConfig config) {
        this.fishingReward = fishingReward;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        if (!(event.getCaught() instanceof Item caughtItem)) return;

        Player player = event.getPlayer();

        FishingReward.RewardResult result = fishingReward.processCatch(player, caughtItem);

        if (result.hasReward()) {
            player.sendActionBar(Component.text(
                "+" + formatMoney(result.amount()) + config.currencySymbol + " (" + result.message() + ")",
                NamedTextColor.GREEN
            ));
        } else if (result.message() != null) {
            if (result.message().contains("AFK") || result.message().contains("limit")) {
                player.sendActionBar(Component.text(result.message(), NamedTextColor.RED));
            }
        }
    }

    private String formatMoney(double amount) {
        if (amount == (long) amount) {
            return String.valueOf((long) amount);
        }
        return String.format("%.2f", amount);
    }
}
