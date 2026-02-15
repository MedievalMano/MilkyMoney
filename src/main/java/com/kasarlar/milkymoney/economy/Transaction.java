package com.kasarlar.milkymoney.economy;

import java.util.UUID;

public record Transaction(
    UUID playerUuid,
    String category,
    double amount,
    String source,
    long timestamp
) {
    public Transaction(UUID playerUuid, String category, double amount, String source) {
        this(playerUuid, category, amount, source, System.currentTimeMillis());
    }
}
