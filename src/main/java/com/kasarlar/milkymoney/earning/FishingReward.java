package com.kasarlar.milkymoney.earning;

import com.kasarlar.milkymoney.antiexploit.AFKDetector;
import com.kasarlar.milkymoney.antiexploit.LimitManager;
import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.economy.EconomyManager;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class FishingReward {

    private final EconomyConfig config;
    private final EconomyManager economy;
    private final LimitManager limitManager;
    private final AFKDetector afkDetector;

    // AFK balıkçılık tespit verisi
    private final Map<UUID, List<FishingEvent>> fishingHistory = new ConcurrentHashMap<>();

    public FishingReward(EconomyConfig config, EconomyManager economy,
                         LimitManager limitManager, AFKDetector afkDetector) {
        this.config = config;
        this.economy = economy;
        this.limitManager = limitManager;
        this.afkDetector = afkDetector;
    }

    public RewardResult processCatch(Player player, Item caughtItem) {
        String itemName = caughtItem.getItemStack().getType().name();

        // 1. Base ödül
        Double baseReward = config.fishingRewards.get(itemName);
        if (baseReward == null || baseReward <= 0) {
            return new RewardResult(0, null);
        }

        // 2. AFK kontrolü (temel hareket)
        double afkMult = afkDetector.getActivityMultiplier(player);
        if (afkMult <= 0) {
            return new RewardResult(0, "AFK tespit edildi");
        }

        // 3. Gelişmiş balıkçılık AFK tespiti
        double fishingAfkMult = checkFishingPatterns(player);
        if (fishingAfkMult <= 0) {
            return new RewardResult(0, "AFK balıkçılık tespit edildi");
        }

        // 4. Çarpanları uygula
        double adjustedReward = baseReward * afkMult * fishingAfkMult;

        // 5. Limit kontrolü
        double finalAmount = limitManager.calculateFinalAmount(
            player.getUniqueId(), "fishing", adjustedReward
        );

        if (finalAmount <= 0) {
            return new RewardResult(0, "Günlük balıkçılık limitine ulaştın");
        }

        // 6. Ödül ver
        economy.deposit(player.getUniqueId(), finalAmount, "fishing", itemName);
        limitManager.trackEarning(player.getUniqueId(), "fishing", finalAmount);

        // 7. Balıkçılık geçmişine ekle
        recordFishingEvent(player);

        return new RewardResult(finalAmount, itemName);
    }

    /**
     * Balıkçılık pattern analizi.
     * Aynı noktadan tutma ve timing düzenliliği kontrolü.
     * @return Çarpan (1.0 = normal, 0.5 = şüpheli, 0.0 = bot)
     */
    private double checkFishingPatterns(Player player) {
        UUID uuid = player.getUniqueId();
        List<FishingEvent> history = fishingHistory.get(uuid);

        if (history == null || history.size() < 5) {
            return 1.0; // Yeterli veri yok
        }

        // Eski kayıtları temizle (son 10 dakika)
        long cutoff = System.currentTimeMillis() - 600_000L;
        history.removeIf(e -> e.timestamp < cutoff);

        if (history.size() < 5) return 1.0;

        // A) Aynı noktadan tutma kontrolü (3 blok yarıçap)
        int sameLocationCount = 0;
        Location playerLoc = player.getLocation();
        for (FishingEvent event : history) {
            if (event.distanceTo(playerLoc) <= 3.0) {
                sameLocationCount++;
            }
        }

        if (sameLocationCount >= config.fishingSameLocationLimit) {
            return 0.0; // Bot - aynı noktadan çok fazla
        }

        // B) Timing düzenlilik kontrolü
        if (history.size() >= 5) {
            List<Long> intervals = new ArrayList<>();
            for (int i = 1; i < history.size(); i++) {
                intervals.add(history.get(i).timestamp - history.get(i - 1).timestamp);
            }

            double stdDev = calculateStdDev(intervals);
            if (stdDev < config.fishingTimingStdThreshold * 1000) {
                return 0.0; // Bot - çok düzenli timing
            }
        }

        return 1.0;
    }

    private void recordFishingEvent(Player player) {
        UUID uuid = player.getUniqueId();
        Location loc = player.getLocation();
        fishingHistory.computeIfAbsent(uuid, k -> new ArrayList<>())
            .add(new FishingEvent(System.currentTimeMillis(), loc.getX(), loc.getY(), loc.getZ()));

        // Max 20 kayıt tut
        List<FishingEvent> history = fishingHistory.get(uuid);
        if (history.size() > 20) {
            history.subList(0, history.size() - 20).clear();
        }
    }

    private double calculateStdDev(List<Long> values) {
        if (values.isEmpty()) return Double.MAX_VALUE;
        double mean = values.stream().mapToLong(Long::longValue).average().orElse(0);
        double variance = values.stream()
            .mapToDouble(v -> Math.pow(v - mean, 2))
            .average().orElse(0);
        return Math.sqrt(variance);
    }

    public void removePlayer(UUID uuid) {
        fishingHistory.remove(uuid);
    }

    private record FishingEvent(long timestamp, double x, double y, double z) {
        double distanceTo(Location loc) {
            return Math.sqrt(Math.pow(x - loc.getX(), 2) +
                           Math.pow(y - loc.getY(), 2) +
                           Math.pow(z - loc.getZ(), 2));
        }
    }

    public record RewardResult(double amount, String message) {
        public boolean hasReward() {
            return amount > 0;
        }
    }
}
