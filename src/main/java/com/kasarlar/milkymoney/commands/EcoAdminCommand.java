package com.kasarlar.milkymoney.commands;

import com.kasarlar.milkymoney.config.EconomyConfig;
import com.kasarlar.milkymoney.economy.EconomyManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.stream.Collectors;

public class EcoAdminCommand implements CommandExecutor, TabCompleter {

    private final EconomyManager economy;
    private final EconomyConfig config;

    public EcoAdminCommand(EconomyManager economy, EconomyConfig config) {
        this.economy = economy;
        this.config = config;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("milkymoney.admin")) {
            sender.sendMessage(Component.text("Bu komutu kullanma yetkin yok!", NamedTextColor.RED));
            return true;
        }

        if (args.length < 2) {
            sendUsage(sender);
            return true;
        }

        String action = args[0].toLowerCase();
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);

        switch (action) {
            case "set" -> handleSet(sender, target, args);
            case "give" -> handleGive(sender, target, args);
            case "take" -> handleTake(sender, target, args);
            case "reset" -> handleReset(sender, target);
            case "bakiye", "check" -> handleCheck(sender, target);
            default -> sendUsage(sender);
        }

        return true;
    }

    private void handleSet(CommandSender sender, OfflinePlayer target, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Kullanım: /ecoadmin set <oyuncu> <miktar>", NamedTextColor.YELLOW));
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[2]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Geçersiz miktar: " + args[2], NamedTextColor.RED));
            return;
        }

        economy.setBalance(target.getUniqueId(), amount);
        sender.sendMessage(Component.text(
            target.getName() + " bakiyesi " + formatMoney(amount) + config.currencySymbol + " olarak ayarlandı.",
            NamedTextColor.GREEN
        ));
    }

    private void handleGive(CommandSender sender, OfflinePlayer target, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Kullanım: /ecoadmin give <oyuncu> <miktar>", NamedTextColor.YELLOW));
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[2]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Geçersiz miktar: " + args[2], NamedTextColor.RED));
            return;
        }

        if (amount <= 0) {
            sender.sendMessage(Component.text("Miktar 0'dan büyük olmalı!", NamedTextColor.RED));
            return;
        }

        economy.deposit(target.getUniqueId(), amount, "admin", "ADMIN_GIVE");
        sender.sendMessage(Component.text(
            target.getName() + " hesabına " + formatMoney(amount) + config.currencySymbol + " eklendi.",
            NamedTextColor.GREEN
        ));

        if (target.isOnline()) {
            ((Player) target).sendMessage(Component.text(
                "Admin tarafından " + formatMoney(amount) + config.currencySymbol + " eklendi.",
                NamedTextColor.GREEN
            ));
        }
    }

    private void handleTake(CommandSender sender, OfflinePlayer target, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Kullanım: /ecoadmin take <oyuncu> <miktar>", NamedTextColor.YELLOW));
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[2]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Geçersiz miktar: " + args[2], NamedTextColor.RED));
            return;
        }

        if (economy.withdraw(target.getUniqueId(), amount)) {
            sender.sendMessage(Component.text(
                target.getName() + " hesabından " + formatMoney(amount) + config.currencySymbol + " çekildi.",
                NamedTextColor.GREEN
            ));
        } else {
            sender.sendMessage(Component.text(
                target.getName() + " hesabında yeterli para yok!",
                NamedTextColor.RED
            ));
        }
    }

    private void handleReset(CommandSender sender, OfflinePlayer target) {
        economy.resetDailyLimits(target.getUniqueId());
        sender.sendMessage(Component.text(
            target.getName() + " günlük limitleri sıfırlandı.",
            NamedTextColor.GREEN
        ));
    }

    private void handleCheck(CommandSender sender, OfflinePlayer target) {
        double balance = economy.getBalance(target.getUniqueId());
        sender.sendMessage(Component.text(
            target.getName() + " bakiyesi: " + formatMoney(balance) + config.currencySymbol,
            NamedTextColor.GREEN
        ));
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(Component.text("━━━ EcoAdmin Komutları ━━━", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/ecoadmin set <oyuncu> <miktar>", NamedTextColor.YELLOW)
            .append(Component.text(" - Bakiye ayarla", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/ecoadmin give <oyuncu> <miktar>", NamedTextColor.YELLOW)
            .append(Component.text(" - Para ver", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/ecoadmin take <oyuncu> <miktar>", NamedTextColor.YELLOW)
            .append(Component.text(" - Para al", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/ecoadmin reset <oyuncu>", NamedTextColor.YELLOW)
            .append(Component.text(" - Günlük limitleri sıfırla", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/ecoadmin bakiye <oyuncu>", NamedTextColor.YELLOW)
            .append(Component.text(" - Bakiye görüntüle", NamedTextColor.GRAY)));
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
        if (!sender.hasPermission("milkymoney.admin")) return List.of();

        if (args.length == 1) {
            return List.of("set", "give", "take", "reset", "bakiye").stream()
                .filter(s -> s.startsWith(args[0].toLowerCase()))
                .collect(Collectors.toList());
        }
        if (args.length == 2) {
            return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                .collect(Collectors.toList());
        }
        if (args.length == 3 && List.of("set", "give", "take").contains(args[0].toLowerCase())) {
            return List.of("100", "500", "1000", "5000");
        }
        return List.of();
    }
}
