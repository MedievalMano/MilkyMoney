package com.kasarlar.milkymoney.listeners;

import com.kasarlar.milkymoney.antiexploit.SpawnerDetector;
import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.earning.MobKillingReward;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;

public class MobKillListener implements Listener {

    private final MobKillingReward mobReward;
    private final SpawnerDetector spawnerDetector;
    private final EconomyConfig config;

    public MobKillListener(MobKillingReward mobReward, SpawnerDetector spawnerDetector, EconomyConfig config) {
        this.mobReward = mobReward;
        this.spawnerDetector = spawnerDetector;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (event.isCancelled()) return;
        spawnerDetector.onMobSpawn(event.getEntity(), event.getSpawnReason());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();

        if (killer == null) return;

        MobKillingReward.RewardResult result = mobReward.processKill(killer, entity);

        if (result.hasReward()) {
            killer.sendActionBar(Component.text(
                "+" + formatMoney(result.amount()) + config.currencySymbol + " (" + result.message() + ")",
                NamedTextColor.GREEN
            ));
        } else if (result.message() != null && result.message().contains("limit")) {
            killer.sendActionBar(Component.text(
                result.message(),
                NamedTextColor.RED
            ));
        }

        // Spawner cache temizle
        spawnerDetector.onMobDeath(entity);
    }

    private String formatMoney(double amount) {
        if (amount == (long) amount) {
            return String.valueOf((long) amount);
        }
        return String.format("%.2f", amount);
    }
}
