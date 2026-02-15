package com.kasarlar.milkymoney.earning;

import com.kasarlar.milkymoney.antiexploit.AFKDetector;
import com.kasarlar.milkymoney.antiexploit.DiminishingReturns;
import com.kasarlar.milkymoney.antiexploit.LimitManager;
import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.economy.EconomyManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class FarmingReward {

    private static final Set<Material> CROP_MATERIALS = Set.of(
        Material.WHEAT, Material.CARROTS, Material.POTATOES,
        Material.BEETROOTS, Material.NETHER_WART,
        Material.MELON, Material.PUMPKIN,
        Material.SUGAR_CANE, Material.COCOA,
        Material.SWEET_BERRY_BUSH, Material.CACTUS
    );

    private final EconomyConfig config;
    private final EconomyManager economy;
    private final LimitManager limitManager;
    private final AFKDetector afkDetector;
    private final DiminishingReturns diminishing;

    // Crop çeşitliliği tracking
    private final Map<UUID, Set<String>> hourlyVariety = new ConcurrentHashMap<>();
    private final Map<UUID, Long> varietyResetTime = new ConcurrentHashMap<>();

    public FarmingReward(EconomyConfig config, EconomyManager economy,
                         LimitManager limitManager, AFKDetector afkDetector,
                         DiminishingReturns diminishing) {
        this.config = config;
        this.economy = economy;
        this.limitManager = limitManager;
        this.afkDetector = afkDetector;
        this.diminishing = diminishing;
    }

    public RewardResult processHarvest(Player player, Block block) {
        Material material = block.getType();

        // 1. Bu bir crop mu?
        if (!CROP_MATERIALS.contains(material)) {
            return new RewardResult(0, null);
        }

        // 2. Crop olgun mu? (Ageable olanlar için kontrol)
        if (block.getBlockData() instanceof Ageable ageable) {
            if (ageable.getAge() < ageable.getMaximumAge()) {
                return new RewardResult(0, null); // Olgun değil
            }
        }

        String cropName = material.name();

        // 3. Base ödül
        Double baseReward = config.farmingRewards.get(cropName);
        if (baseReward == null || baseReward <= 0) {
            return new RewardResult(0, null);
        }

        // 4. AFK kontrolü
        double afkMult = afkDetector.getActivityMultiplier(player);
        if (afkMult <= 0) {
            return new RewardResult(0, "AFK tespit edildi");
        }

        // 5. Azalan getiri
        double diminishMult = diminishing.getFarmingMultiplier(
            player.getUniqueId(), cropName,
            config.farmingDiminishingFull,
            config.farmingDiminishing50
        );

        // 6. Crop çeşitliliği bonusu
        double varietyBonus = getVarietyBonus(player.getUniqueId(), cropName);

        // 7. Tüm çarpanları uygula
        double adjustedReward = baseReward * afkMult * diminishMult * (1.0 + varietyBonus);

        // 8. Limit kontrolü
        double finalAmount = limitManager.calculateFinalAmount(
            player.getUniqueId(), "farming", adjustedReward
        );

        if (finalAmount <= 0) {
            return new RewardResult(0, "Günlük çiftçilik limitine ulaştın");
        }

        // 9. Ödül ver
        economy.deposit(player.getUniqueId(), finalAmount, "farming", cropName);
        limitManager.trackEarning(player.getUniqueId(), "farming", finalAmount);

        return new RewardResult(finalAmount, cropName);
    }

    /**
     * Crop çeşitliliği bonus çarpanı.
     * 3+ farklı → +%10, 5+ farklı → +%20
     */
    private double getVarietyBonus(UUID uuid, String cropName) {
        long now = System.currentTimeMillis();
        Long resetTime = varietyResetTime.get(uuid);

        if (resetTime == null || now - resetTime > 3600_000L) {
            // Saat başı reset
            varietyResetTime.put(uuid, now);
            hourlyVariety.put(uuid, ConcurrentHashMap.newKeySet());
        }

        Set<String> variety = hourlyVariety.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet());
        variety.add(cropName);

        if (variety.size() >= 5) return 0.20;
        if (variety.size() >= 3) return 0.10;
        return 0.0;
    }

    public void removePlayer(UUID uuid) {
        hourlyVariety.remove(uuid);
        varietyResetTime.remove(uuid);
    }

    public record RewardResult(double amount, String message) {
        public boolean hasReward() {
            return amount > 0;
        }
    }
}
