package com.royalbattle;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class PvPListener implements Listener {
    private final PvPManager pvpManager;

    public PvPListener(JavaPlugin plugin) {
        this.pvpManager = PvPManager.getInstance(plugin);
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getDamager() instanceof Player)) {
            return;
        }

        Player victim = (Player) event.getEntity();
        Player attacker = (Player) event.getDamager();

        // Если игра не активна, отменяем урон
        if (!GameManager.getInstance().isGameActive()) {
            event.setCancelled(true);
            return;
        }

        // Если PvP выключен (например, первые 30 минут после подготовки)
        if (!GameManager.getInstance().isPvPEnabled()) {
            event.setCancelled(true);
            attacker.sendMessage("§cPvP будет доступно через 30 минут после подготовки!");
            return;
        }

        // Если игрок в режиме бессмертия, отменяем урон
        if (pvpManager.isImmortal(victim)) {
            event.setCancelled(true);
            return;
        }

        // Если игрок в режиме бессмертия, отменяем урон
        if (pvpManager.isImmortal(attacker)) {
            event.setCancelled(true);
            return;
        }

        // Запускаем бой между игроками
        pvpManager.startCombat(victim, attacker);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        pvpManager.handlePlayerQuit(player);
    }
} 