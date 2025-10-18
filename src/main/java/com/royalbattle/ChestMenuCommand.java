package com.royalbattle;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ChestMenuCommand implements CommandExecutor {
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cЭта команда может быть использована только игроком!");
            return true;
        }

        Player player = (Player) sender;
        if (!player.hasPermission("royalbattle.chestmenu")) {
            player.sendMessage("§cУ вас нет прав на использование этой команды!");
            return true;
        }

        ChestMenu.openMenu(player);
        return true;
    }
} 