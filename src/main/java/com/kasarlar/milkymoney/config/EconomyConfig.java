package com.kasarlar.milkymoney.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

public class EconomyConfig {

    private final FileConfiguration config;

    // Currency
    public final String currencySymbol;
    public final String currencyName;
    public final double startingBalance;

    // Daily limits
    public final double dailyLimitMob;
    public final double dailyLimitMining;
    public final double dailyLimitFishing;
    public final double dailyLimitFarming;

    // Mob rewards
    public final Map<EntityType, Double> naturalMobRewards = new EnumMap<>(EntityType.class);
    public final Map<EntityType, Double> spawnerMobRewards = new EnumMap<>(EntityType.class);

    // Mob anti-exploit
    public final int mobCooldownWindow;
    public final int diminishingFull;
    public final int diminishing75;
    public final int diminishing50;

    // Mining rewards
    public final Map<String, Double> miningRewards = new HashMap<>();
    public final boolean silkTouchReward;
    public final int chunkOreFull;
    public final int chunkOreReduced50;
    public final double miningHourlySoftLimit;
    public final double miningMinuteSoftLimit;

    // Fishing rewards
    public final Map<String, Double> fishingRewards = new HashMap<>();
    public final int fishingMovementCheckSeconds;
    public final int fishingSameLocationLimit;
    public final double fishingTimingStdThreshold;
    public final double fishingHourlyLimit;

    // Farming rewards
    public final Map<String, Double> farmingRewards = new HashMap<>();
    public final int farmingDiminishingFull;
    public final int farmingDiminishing50;
    public final double farmingMinuteSoftLimit;

    // AFK detection
    public final int afkCheckInterval;
    public final double afkMinMovement;
    public final double afkHeadOnlyMultiplier;

    // Money sinks
    public final double deathPenaltyPercent;
    public final double deathPenaltyMax;
    public final double transferTaxPercent;
    public final double transferTaxMin;

    // Messages
    public final String prefix;
    public final Map<String, String> messages = new HashMap<>();

    public EconomyConfig(FileConfiguration config) {
        this.config = config;

        currencySymbol = config.getString("currency-symbol", "₺");
        currencyName = config.getString("currency-name", "Lira");
        startingBalance = config.getDouble("starting-balance", 100.0);

        // Daily limits
        dailyLimitMob = config.getDouble("daily-limits.mob-killing", 500.0);
        dailyLimitMining = config.getDouble("daily-limits.mining", 800.0);
        dailyLimitFishing = config.getDouble("daily-limits.fishing", 300.0);
        dailyLimitFarming = config.getDouble("daily-limits.farming", 400.0);

        // Mob rewards
        loadMobRewards(config.getConfigurationSection("mob-rewards.natural"), naturalMobRewards);
        loadMobRewards(config.getConfigurationSection("mob-rewards.spawner"), spawnerMobRewards);

        // Mob anti-exploit
        mobCooldownWindow = config.getInt("mob-antiexploit.cooldown-window", 2);
        diminishingFull = config.getInt("mob-antiexploit.diminishing-thresholds.full-reward", 5);
        diminishing75 = config.getInt("mob-antiexploit.diminishing-thresholds.reduced-75", 10);
        diminishing50 = config.getInt("mob-antiexploit.diminishing-thresholds.reduced-50", 20);

        // Mining rewards
        loadStringRewards(config.getConfigurationSection("mining-rewards"), miningRewards);
        silkTouchReward = config.getBoolean("mining-antiexploit.silk-touch-reward", false);
        chunkOreFull = config.getInt("mining-antiexploit.chunk-ore-limits.full-reward", 50);
        chunkOreReduced50 = config.getInt("mining-antiexploit.chunk-ore-limits.reduced-50", 100);
        miningHourlySoftLimit = config.getDouble("mining-antiexploit.hourly-soft-limit", 150.0);
        miningMinuteSoftLimit = config.getDouble("mining-antiexploit.minute-soft-limit", 30.0);

        // Fishing rewards
        loadStringRewards(config.getConfigurationSection("fishing-rewards"), fishingRewards);
        fishingMovementCheckSeconds = config.getInt("fishing-antiexploit.movement-check-seconds", 30);
        fishingSameLocationLimit = config.getInt("fishing-antiexploit.same-location-limit", 8);
        fishingTimingStdThreshold = config.getDouble("fishing-antiexploit.timing-std-threshold", 2.0);
        fishingHourlyLimit = config.getDouble("fishing-antiexploit.hourly-limit", 80.0);

        // Farming rewards
        loadStringRewards(config.getConfigurationSection("farming-rewards"), farmingRewards);
        farmingDiminishingFull = config.getInt("farming-antiexploit.diminishing-thresholds.full-reward", 100);
        farmingDiminishing50 = config.getInt("farming-antiexploit.diminishing-thresholds.reduced-50", 500);
        farmingMinuteSoftLimit = config.getDouble("farming-antiexploit.minute-soft-limit", 20.0);

        // AFK
        afkCheckInterval = config.getInt("afk-detection.check-interval", 60);
        afkMinMovement = config.getDouble("afk-detection.min-movement", 3.0);
        afkHeadOnlyMultiplier = config.getDouble("afk-detection.head-only-multiplier", 0.5);

        // Money sinks
        deathPenaltyPercent = config.getDouble("money-sinks.death-penalty-percent", 2.0);
        deathPenaltyMax = config.getDouble("money-sinks.death-penalty-max", 100.0);
        transferTaxPercent = config.getDouble("money-sinks.transfer-tax-percent", 1.0);
        transferTaxMin = config.getDouble("money-sinks.transfer-tax-min", 1.0);

        // Messages
        prefix = config.getString("messages.prefix", "&6[MilkyMoney] &r");
        ConfigurationSection msgSection = config.getConfigurationSection("messages");
        if (msgSection != null) {
            for (String key : msgSection.getKeys(false)) {
                if (!key.equals("prefix")) {
                    messages.put(key, msgSection.getString(key));
                }
            }
        }
    }

    private void loadMobRewards(ConfigurationSection section, Map<EntityType, Double> target) {
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            try {
                EntityType type = EntityType.valueOf(key);
                target.put(type, section.getDouble(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void loadStringRewards(ConfigurationSection section, Map<String, Double> target) {
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            target.put(key, section.getDouble(key));
        }
    }

    public double getDailyLimit(String category) {
        return switch (category) {
            case "mob" -> dailyLimitMob;
            case "mining" -> dailyLimitMining;
            case "fishing" -> dailyLimitFishing;
            case "farming" -> dailyLimitFarming;
            default -> Double.MAX_VALUE;
        };
    }
}
