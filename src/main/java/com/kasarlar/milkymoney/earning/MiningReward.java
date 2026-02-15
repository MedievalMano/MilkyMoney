package com.kasarlar.milkymoney.earning;

import com.kasarlar.milkymoney.antiexploit.AFKDetector;
import com.kasarlar.milkymoney.antiexploit.LimitManager;
import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.economy.EconomyManager;
import com.kasarlar.milkymoney.storage.SQLiteStorage;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class MiningReward {

    private final EconomyConfig config;
    private final EconomyManager economy;
    private final LimitManager limitManager;
    private final AFKDetector afkDetector;
    private final SQLiteStorage storage;

    public MiningReward(EconomyConfig config, EconomyManager economy,
                        LimitManager limitManager, AFKDetector afkDetector,
                        SQLiteStorage storage) {
        this.config = config;
        this.economy = economy;
        this.limitManager = limitManager;
        this.afkDetector = afkDetector;
        this.storage = storage;
    }

    public RewardResult processBlockBreak(Player player, Block block) {
        String blockName = block.getType().name();

        // 1. Bu bir ore mu?
        Double baseReward = config.miningRewards.get(blockName);
        if (baseReward == null || baseReward <= 0) {
            return new RewardResult(0, null);
        }

        // 2. AFK kontrolü
        double afkMult = afkDetector.getActivityMultiplier(player);
        if (afkMult <= 0) {
            return new RewardResult(0, "AFK tespit edildi");
        }

        // 3. Silk Touch kontrolü
        if (!config.silkTouchReward && hasSilkTouch(player)) {
            return new RewardResult(0, "Silk Touch - ödül yok");
        }

        // 4. Chunk limiti kontrolü
        String world = block.getWorld().getName();
        int chunkX = block.getChunk().getX();
        int chunkZ = block.getChunk().getZ();
        double chunkMult = getChunkMultiplier(world, chunkX, chunkZ);

        // Chunk ore sayacını artır
        storage.incrementChunkOres(world, chunkX, chunkZ);

        // 5. Tüm çarpanları uygula
        double adjustedReward = baseReward * afkMult * chunkMult;

        // 6. Limit kontrolü
        double finalAmount = limitManager.calculateFinalAmount(
            player.getUniqueId(), "mining", adjustedReward
        );

        if (finalAmount <= 0) {
            return new RewardResult(0, "Günlük madencilik limitine ulaştın");
        }

        // 7. Ödül ver
        economy.deposit(player.getUniqueId(), finalAmount, "mining", blockName);
        limitManager.trackEarning(player.getUniqueId(), "mining", finalAmount);

        return new RewardResult(finalAmount, blockName);
    }

    private boolean hasSilkTouch(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (mainHand.getType() == Material.AIR) return false;
        return mainHand.containsEnchantment(Enchantment.SILK_TOUCH);
    }

    private double getChunkMultiplier(String world, int chunkX, int chunkZ) {
        int oresMined = storage.getChunkOresMined(world, chunkX, chunkZ);

        if (oresMined < config.chunkOreFull) return 1.0;
        if (oresMined < config.chunkOreReduced50) return 0.5;
        return 0.25;
    }

    public record RewardResult(double amount, String message) {
        public boolean hasReward() {
            return amount > 0;
        }
    }
}
