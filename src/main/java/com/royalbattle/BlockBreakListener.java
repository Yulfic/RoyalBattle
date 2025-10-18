package com.royalbattle;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.entity.Player;
import java.util.List;

public class BlockBreakListener implements Listener {
    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        // Если идёт подготовка — запрещаем ломать любые блоки
        if (GameManager.getInstance().isPreparationPhase()) {
            event.setCancelled(true);
            player.sendMessage("§cНельзя ломать блоки во время подготовки!");
            return;
        }
        // После подготовки (и во время таймера до PvP, и после включения PvP) — можно ломать любые блоки
    }
} 