package com.kasarlar.milkymoney.listeners;

import com.kasarlar.milkymoney.antiexploit.AFKDetector;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerMoveListener implements Listener {

    private final AFKDetector afkDetector;

    public PlayerMoveListener(AFKDetector afkDetector) {
        this.afkDetector = afkDetector;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        // Sadece blok değişikliğinde güncelle (performans için)
        if (event.getFrom().getBlockX() == event.getTo().getBlockX() &&
            event.getFrom().getBlockY() == event.getTo().getBlockY() &&
            event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            // Yaw/pitch değişikliği (kafa hareketi) - yine de kaydet
            if (event.getFrom().getYaw() != event.getTo().getYaw() ||
                event.getFrom().getPitch() != event.getTo().getPitch()) {
                afkDetector.updatePosition(event.getPlayer());
            }
            return;
        }
        afkDetector.updatePosition(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        afkDetector.removePlayer(event.getPlayer().getUniqueId());
    }
}
