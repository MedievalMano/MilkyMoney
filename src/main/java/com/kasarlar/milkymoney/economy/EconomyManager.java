package com.kasarlar.milkymoney.economy;

import com.kasarlar.milkymoney.storage.SQLiteStorage;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyManager {

    private final SQLiteStorage storage;
    private final double startingBalance;
    private final Map<UUID, Account> cache = new ConcurrentHashMap<>();

    public EconomyManager(SQLiteStorage storage, double startingBalance) {
        this.storage = storage;
        this.startingBalance = startingBalance;
    }

    public Account getAccount(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> {
            Account acc = storage.getAccount(id);
            if (acc == null) {
                acc = storage.createAccount(id, startingBalance);
            }
            return acc;
        });
    }

    public double getBalance(UUID uuid) {
        return getAccount(uuid).getBalance();
    }

    public boolean deposit(UUID uuid, double amount, String category, String source) {
        Account account = getAccount(uuid);
        if (account.deposit(amount)) {
            storage.saveAccount(account);
            storage.addDailyEarning(uuid, category, amount);
            storage.logTransaction(new Transaction(uuid, category, amount, source));
            return true;
        }
        return false;
    }

    public boolean withdraw(UUID uuid, double amount) {
        Account account = getAccount(uuid);
        if (account.withdraw(amount)) {
            storage.saveAccount(account);
            return true;
        }
        return false;
    }

    public void setBalance(UUID uuid, double amount) {
        Account account = getAccount(uuid);
        account.setBalance(amount);
        storage.saveAccount(account);
    }

    public boolean transfer(UUID from, UUID to, double amount, double taxPercent, double minTax) {
        double tax = Math.max(amount * (taxPercent / 100.0), minTax);
        double totalCost = amount + tax;

        Account sender = getAccount(from);
        if (!sender.has(totalCost)) return false;

        sender.withdraw(totalCost);
        storage.saveAccount(sender);

        Account receiver = getAccount(to);
        receiver.deposit(amount);
        storage.saveAccount(receiver);

        storage.logTransaction(new Transaction(from, "transfer", -totalCost, "SEND:" + to));
        storage.logTransaction(new Transaction(to, "transfer", amount, "RECEIVE:" + from));

        return true;
    }

    public double getDailyEarning(UUID uuid, String category) {
        return storage.getDailyEarning(uuid, category);
    }

    public Map<String, Double> getPlayerStats(UUID uuid) {
        return storage.getPlayerStats(uuid);
    }

    public List<Map.Entry<String, Double>> getTopBalances(int limit) {
        return storage.getTopBalances(limit);
    }

    public void resetDailyLimits(UUID uuid) {
        storage.resetDailyEarnings(uuid);
    }

    public void saveAll() {
        for (Account account : cache.values()) {
            storage.saveAccount(account);
        }
    }

    public void invalidateCache(UUID uuid) {
        cache.remove(uuid);
    }
}
