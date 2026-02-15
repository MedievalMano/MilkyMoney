package com.kasarlar.milkymoney.earning;

import com.kasarlar.milkymoney.antiexploit.AFKDetector;
import com.kasarlar.milkymoney.antiexploit.DiminishingReturns;
import com.kasarlar.milkymoney.antiexploit.LimitManager;
import com.kasarlar.milkymoney.antiexploit.SpawnerDetector;
import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.economy.EconomyManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

public class MobKillingReward {

    private final EconomyConfig config;
    private final EconomyManager economy;
    private final LimitManager limitManager;
    private final AFKDetector afkDetector;
    private final SpawnerDetector spawnerDetector;
    private final DiminishingReturns diminishing;

    public MobKillingReward(EconomyConfig config, EconomyManager economy,
                            LimitManager limitManager, AFKDetector afkDetector,
                            SpawnerDetector spawnerDetector, DiminishingReturns diminishing) {
        this.config = config;
        this.economy = economy;
        this.limitManager = limitManager;
        this.afkDetector = afkDetector;
        this.spawnerDetector = spawnerDetector;
        this.diminishing = diminishing;
    }

    /**
     * Mob öldürme ödülünü hesapla ve ver.
     * @return Verilen ödül miktarı (0 ise ödül verilmedi)
     */
    public RewardResult processKill(Player killer, Entity mob) {
        EntityType mobType = mob.getType();

        // 1. AFK kontrolü
        double afkMultiplier = afkDetector.getActivityMultiplier(killer);
        if (afkMultiplier <= 0) {
            return new RewardResult(0, "AFK tespit edildi");
        }

        // 2. Base ödülü belirle (spawner vs doğal)
        double baseReward;
        boolean isSpawner = spawnerDetector.isFromSpawner(mob);

        if (isSpawner) {
            baseReward = config.spawnerMobRewards.getOrDefault(mobType, 0.0);
            if (baseReward <= 0) {
                return new RewardResult(0, "Spawner mobu - ödül yok");
            }
        } else {
            baseReward = config.naturalMobRewards.getOrDefault(mobType, 0.0);
            if (baseReward <= 0) {
                return new RewardResult(0, null);
            }
        }

        // 3. Diminishing returns (aynı mob tipi spam)
        double diminishMult = diminishing.getMobKillMultiplier(
            killer.getUniqueId(),
            mobType.name(),
            config.mobCooldownWindow,
            config.diminishingFull,
            config.diminishing75,
            config.diminishing50
        );

        // 4. AFK çarpanı uygula
        double adjustedReward = baseReward * afkMultiplier * diminishMult;

        // 5. Limit kontrolü (günlük + saatlik + dakikalık)
        double finalAmount = limitManager.calculateFinalAmount(
            killer.getUniqueId(), "mob", adjustedReward
        );

        if (finalAmount <= 0) {
            return new RewardResult(0, "Günlük mob ödül limitine ulaştın");
        }

        // 6. Ödülü ver
        economy.deposit(killer.getUniqueId(), finalAmount, "mob", mobType.name());
        limitManager.trackEarning(killer.getUniqueId(), "mob", finalAmount);

        String source = mobType.name() + (isSpawner ? " (Spawner)" : "");
        return new RewardResult(finalAmount, source);
    }

    public record RewardResult(double amount, String message) {
        public boolean hasReward() {
            return amount > 0;
        }
    }
}
