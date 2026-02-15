package com.kasarlar.milkymoney.listeners;

import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.earning.FarmingReward;
import com.kasarlar.milkymoney.earning.MiningReward;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

public class BlockBreakListener implements Listener {

    private final MiningReward miningReward;
    private final FarmingReward farmingReward;
    private final EconomyConfig config;

    public BlockBreakListener(MiningReward miningReward, FarmingReward farmingReward, EconomyConfig config) {
        this.miningReward = miningReward;
        this.farmingReward = farmingReward;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();

        // Önce madencilik dene
        MiningReward.RewardResult miningResult = miningReward.processBlockBreak(player, event.getBlock());
        if (miningResult.hasReward()) {
            player.sendActionBar(Component.text(
                "+" + formatMoney(miningResult.amount()) + config.currencySymbol + " (" + miningResult.message() + ")",
                NamedTextColor.GREEN
            ));
            return;
        }
        if (miningResult.message() != null && miningResult.message().contains("limit")) {
            player.sendActionBar(Component.text(miningResult.message(), NamedTextColor.RED));
            return;
        }

        // Madencilik değilse, çiftçilik dene
        FarmingReward.RewardResult farmingResult = farmingReward.processHarvest(player, event.getBlock());
        if (farmingResult.hasReward()) {
            player.sendActionBar(Component.text(
                "+" + formatMoney(farmingResult.amount()) + config.currencySymbol + " (" + farmingResult.message() + ")",
                NamedTextColor.GREEN
            ));
        } else if (farmingResult.message() != null && farmingResult.message().contains("limit")) {
            player.sendActionBar(Component.text(farmingResult.message(), NamedTextColor.RED));
        }
    }

    private String formatMoney(double amount) {
        if (amount == (long) amount) {
            return String.valueOf((long) amount);
        }
        return String.format("%.2f", amount);
    }
}
