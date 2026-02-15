package com.kasarlar.milkymoney.commands;

import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.economy.EconomyManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

public class ParaCommand implements CommandExecutor, TabCompleter {

    private final EconomyManager economy;
    private final EconomyConfig config;

    public ParaCommand(EconomyManager economy, EconomyConfig config) {
        this.economy = economy;
        this.config = config;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Bu komut sadece oyuncular tarafından kullanılabilir.");
            return true;
        }

        if (args.length == 0) {
            showBalance(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "gonder", "transfer", "pay" -> handleTransfer(player, args);
            case "top", "zenginler" -> handleTop(player);
            case "istatistik", "stats" -> handleStats(player);
            default -> {
                player.sendMessage(Component.text("Kullanım: /para [gonder|top|istatistik]", NamedTextColor.YELLOW));
            }
        }

        return true;
    }

    private void showBalance(Player player) {
        double balance = economy.getBalance(player.getUniqueId());
        player.sendMessage(Component.empty()
            .append(Component.text("━━━━━ ", NamedTextColor.GOLD))
            .append(Component.text("MilkyMoney", NamedTextColor.YELLOW, TextDecoration.BOLD))
            .append(Component.text(" ━━━━━", NamedTextColor.GOLD))
        );
        player.sendMessage(Component.text("Bakiyen: ", NamedTextColor.GRAY)
            .append(Component.text(formatMoney(balance) + config.currencySymbol, NamedTextColor.GREEN, TextDecoration.BOLD))
        );
    }

    private void handleTransfer(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(Component.text("Kullanım: /para gonder <oyuncu> <miktar>", NamedTextColor.YELLOW));
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(Component.text("Oyuncu bulunamadı: " + args[1], NamedTextColor.RED));
            return;
        }

        if (target.equals(player)) {
            player.sendMessage(Component.text("Kendine para gönderemezsin!", NamedTextColor.RED));
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[2]);
        } catch (NumberFormatException e) {
            player.sendMessage(Component.text("Geçersiz miktar: " + args[2], NamedTextColor.RED));
            return;
        }

        if (amount <= 0) {
            player.sendMessage(Component.text("Miktar 0'dan büyük olmalı!", NamedTextColor.RED));
            return;
        }

        double tax = Math.max(amount * (config.transferTaxPercent / 100.0), config.transferTaxMin);
        double totalCost = amount + tax;

        if (!economy.getAccount(player.getUniqueId()).has(totalCost)) {
            player.sendMessage(Component.text(
                "Yeterli paran yok! Gerekli: " + formatMoney(totalCost) + config.currencySymbol +
                " (miktar: " + formatMoney(amount) + " + vergi: " + formatMoney(tax) + ")",
                NamedTextColor.RED
            ));
            return;
        }

        if (economy.transfer(player.getUniqueId(), target.getUniqueId(),
                amount, config.transferTaxPercent, config.transferTaxMin)) {
            player.sendMessage(Component.text(
                formatMoney(amount) + config.currencySymbol + " gönderildi → " + target.getName() +
                " (vergi: " + formatMoney(tax) + config.currencySymbol + ")",
                NamedTextColor.GREEN
            ));
            target.sendMessage(Component.text(
                formatMoney(amount) + config.currencySymbol + " alındı ← " + player.getName(),
                NamedTextColor.GREEN
            ));
        }
    }

    private void handleTop(Player player) {
        List<Map.Entry<String, Double>> top = economy.getTopBalances(10);

        player.sendMessage(Component.empty()
            .append(Component.text("━━━ ", NamedTextColor.GOLD))
            .append(Component.text("En Zenginler", NamedTextColor.YELLOW, TextDecoration.BOLD))
            .append(Component.text(" ━━━", NamedTextColor.GOLD))
        );

        for (int i = 0; i < top.size(); i++) {
            Map.Entry<String, Double> entry = top.get(i);
            String playerName = getPlayerName(entry.getKey());
            NamedTextColor rankColor = i < 3 ? NamedTextColor.GOLD : NamedTextColor.GRAY;

            player.sendMessage(Component.text((i + 1) + ". ", rankColor, TextDecoration.BOLD)
                .append(Component.text(playerName, NamedTextColor.WHITE))
                .append(Component.text(" - " + formatMoney(entry.getValue()) + config.currencySymbol, NamedTextColor.GREEN))
            );
        }

        if (top.isEmpty()) {
            player.sendMessage(Component.text("Henüz kimse yok!", NamedTextColor.GRAY));
        }
    }

    private void handleStats(Player player) {
        Map<String, Double> stats = economy.getPlayerStats(player.getUniqueId());
        double balance = economy.getBalance(player.getUniqueId());

        player.sendMessage(Component.empty()
            .append(Component.text("━━━ ", NamedTextColor.GOLD))
            .append(Component.text("Günlük İstatistikler", NamedTextColor.YELLOW, TextDecoration.BOLD))
            .append(Component.text(" ━━━", NamedTextColor.GOLD))
        );

        player.sendMessage(Component.text("Toplam Bakiye: ", NamedTextColor.GRAY)
            .append(Component.text(formatMoney(balance) + config.currencySymbol, NamedTextColor.GREEN, TextDecoration.BOLD))
        );

        Map<String, String> categoryNames = Map.of(
            "mob", "Mob Öldürme",
            "mining", "Madencilik",
            "fishing", "Balıkçılık",
            "farming", "Çiftçilik"
        );

        Map<String, Double> limits = Map.of(
            "mob", config.dailyLimitMob,
            "mining", config.dailyLimitMining,
            "fishing", config.dailyLimitFishing,
            "farming", config.dailyLimitFarming
        );

        for (Map.Entry<String, String> cat : categoryNames.entrySet()) {
            double earned = stats.getOrDefault(cat.getKey(), 0.0);
            double limit = limits.getOrDefault(cat.getKey(), 0.0);
            int percent = limit > 0 ? (int) ((earned / limit) * 100) : 0;

            NamedTextColor barColor = percent >= 100 ? NamedTextColor.RED :
                                       percent >= 75 ? NamedTextColor.YELLOW : NamedTextColor.GREEN;

            player.sendMessage(Component.text(cat.getValue() + ": ", NamedTextColor.GRAY)
                .append(Component.text(formatMoney(earned), barColor))
                .append(Component.text("/" + formatMoney(limit) + config.currencySymbol, NamedTextColor.DARK_GRAY))
                .append(Component.text(" (" + percent + "%)", barColor))
            );
        }
    }

    private String getPlayerName(String uuid) {
        try {
            var offlinePlayer = Bukkit.getOfflinePlayer(UUID.fromString(uuid));
            String name = offlinePlayer.getName();
            return name != null ? name : uuid.substring(0, 8);
        } catch (Exception e) {
            return uuid.substring(0, 8);
        }
    }

    private String formatMoney(double amount) {
        if (amount == (long) amount) {
            return String.valueOf((long) amount);
        }
        return String.format("%.2f", amount);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                       @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("gonder", "top", "istatistik").stream()
                .filter(s -> s.startsWith(args[0].toLowerCase()))
                .collect(Collectors.toList());
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("gonder") || args[0].equalsIgnoreCase("transfer"))) {
            return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                .collect(Collectors.toList());
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("gonder") || args[0].equalsIgnoreCase("transfer"))) {
            return List.of("100", "500", "1000");
        }
        return List.of();
    }
}
