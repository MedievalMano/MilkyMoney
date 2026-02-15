package com.kasarlar.milkymoney.economy;

import java.util.UUID;

public class Account {

    private final UUID uuid;
    private double balance;
    private double totalEarned;
    private double totalSpent;

    public Account(UUID uuid, double balance, double totalEarned, double totalSpent) {
        this.uuid = uuid;
        this.balance = balance;
        this.totalEarned = totalEarned;
        this.totalSpent = totalSpent;
    }

    public UUID getUuid() {
        return uuid;
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = balance;
    }

    public double getTotalEarned() {
        return totalEarned;
    }

    public double getTotalSpent() {
        return totalSpent;
    }

    public void addEarned(double amount) {
        this.totalEarned += amount;
    }

    public void addSpent(double amount) {
        this.totalSpent += amount;
    }

    public boolean deposit(double amount) {
        if (amount <= 0) return false;
        this.balance += amount;
        this.totalEarned += amount;
        return true;
    }

    public boolean withdraw(double amount) {
        if (amount <= 0 || amount > balance) return false;
        this.balance -= amount;
        this.totalSpent += amount;
        return true;
    }

    public boolean has(double amount) {
        return balance >= amount;
    }
}
