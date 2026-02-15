package com.kasarlar.milkymoney;

import com.kasarlar.milkymoney.antiexploit.AFKDetector;
import com.kasarlar.milkymoney.antiexploit.DiminishingReturns;
import com.kasarlar.milkymoney.antiexploit.LimitManager;
import com.kasarlar.milkymoney.antiexploit.SpawnerDetector;
import com.kasarlar.milkymoney.commands.EcoAdminCommand;
import com.kasarlar.milkymoney.commands.ParaCommand;
import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.earning.FarmingReward;
import com.kasarlar.milkymoney.earning.FishingReward;
import com.kasarlar.milkymoney.earning.MiningReward;
import com.kasarlar.milkymoney.earning.MobKillingReward;
import com.kasarlar.milkymoney.economy.EconomyManager;
import com.kasarlar.milkymoney.listeners.*;
import com.kasarlar.milkymoney.storage.SQLiteStorage;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;

public class MilkyMoney extends JavaPlugin {

    private SQLiteStorage storage;
    private EconomyManager economyManager;
    private EconomyConfig economyConfig;

    @Override
    public void onEnable() {
        // 1. Config
        saveDefaultConfig();
        economyConfig = new EconomyConfig(getConfig());

        // 2. Storage
        storage = new SQLiteStorage(getDataFolder(), getLogger());
        try {
            if (!getDataFolder().exists()) {
                getDataFolder().mkdirs();
            }
            storage.initialize();
        } catch (SQLException e) {
            getLogger().severe("Veritabanı başlatılamadı: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // 3. Economy Manager
        economyManager = new EconomyManager(storage, economyConfig.startingBalance);

        // 4. Anti-Exploit Systems
        AFKDetector afkDetector = new AFKDetector(economyConfig);
        SpawnerDetector spawnerDetector = new SpawnerDetector(this);
        LimitManager limitManager = new LimitManager(economyConfig, economyManager);
        DiminishingReturns diminishingReturns = new DiminishingReturns();

        // 5. Earning Systems
        MobKillingReward mobReward = new MobKillingReward(
            economyConfig, economyManager, limitManager, afkDetector, spawnerDetector, diminishingReturns
        );
        MiningReward miningReward = new MiningReward(
            economyConfig, economyManager, limitManager, afkDetector, storage
        );
        FishingReward fishingReward = new FishingReward(
            economyConfig, economyManager, limitManager, afkDetector
        );
        FarmingReward farmingReward = new FarmingReward(
            economyConfig, economyManager, limitManager, afkDetector, diminishingReturns
        );

        // 6. Listeners
        getServer().getPluginManager().registerEvents(
            new MobKillListener(mobReward, spawnerDetector, economyConfig), this
        );
        getServer().getPluginManager().registerEvents(
            new BlockBreakListener(miningReward, farmingReward, economyConfig), this
        );
        getServer().getPluginManager().registerEvents(
            new FishingListener(fishingReward, economyConfig), this
        );
        getServer().getPluginManager().registerEvents(
            new PlayerMoveListener(afkDetector), this
        );
        getServer().getPluginManager().registerEvents(
            new DeathPenaltyListener(economyManager, economyConfig), this
        );

        // 7. Commands
        var paraCmd = getCommand("para");
        if (paraCmd != null) {
            ParaCommand paraCommand = new ParaCommand(economyManager, economyConfig);
            paraCmd.setExecutor(paraCommand);
            paraCmd.setTabCompleter(paraCommand);
        }

        var ecoAdminCmd = getCommand("ecoadmin");
        if (ecoAdminCmd != null) {
            EcoAdminCommand ecoAdminCommand = new EcoAdminCommand(economyManager, economyConfig);
            ecoAdminCmd.setExecutor(ecoAdminCommand);
            ecoAdminCmd.setTabCompleter(ecoAdminCommand);
        }

        // 8. Auto-save task (her 5 dakikada bir)
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            economyManager.saveAll();
        }, 6000L, 6000L); // 5 dakika = 6000 tick

        getLogger().info("MilkyMoney v" + getDescription().getVersion() + " aktif!");
        getLogger().info("Günlük limitler - Mob: " + economyConfig.dailyLimitMob +
            " | Maden: " + economyConfig.dailyLimitMining +
            " | Balık: " + economyConfig.dailyLimitFishing +
            " | Çiftçilik: " + economyConfig.dailyLimitFarming);
    }

    @Override
    public void onDisable() {
        if (economyManager != null) {
            economyManager.saveAll();
        }
        if (storage != null) {
            storage.close();
        }
        getLogger().info("MilkyMoney kapatıldı. Veriler kaydedildi.");
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    public EconomyConfig getEconomyConfig() {
        return economyConfig;
    }
}
