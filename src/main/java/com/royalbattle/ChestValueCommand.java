package com.royalbattle;

import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;

public class ChestValueCommand implements CommandExecutor {
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cЭта команда может быть использована только игроком!");
            return true;
        }

        Player player = (Player) sender;
        if (!player.hasPermission("royalbattle.chestvalue")) {
            player.sendMessage("§cУ вас нет прав на использование этой команды!");
            return true;
        }

        if (args.length != 1) {
            player.sendMessage("§cИспользование: /chestvalue <процент>");
            return true;
        }

        try {
            int percentage = Integer.parseInt(args[0]);
            if (percentage < 0 || percentage > 100) {
                player.sendMessage("§cПроцент должен быть от 0 до 100!");
                return true;
            }

            Block targetBlock = player.getTargetBlock(null, 5);
            if (!(targetBlock.getState() instanceof Chest)) {
                player.sendMessage("§cВы должны смотреть на сундук!");
                return true;
            }

            // Сохраняем настройки сундука
            File chestConfigFile = new File(RoyalBattle.getInstance().getDataFolder(), "chests.yml");
            FileConfiguration chestConfig = YamlConfiguration.loadConfiguration(chestConfigFile);

            String location = String.format("%s,%d,%d,%d",
                targetBlock.getWorld().getName(),
                targetBlock.getX(),
                targetBlock.getY(),
                targetBlock.getZ()
            );

            chestConfig.set("chests." + location + ".min-rarity", percentage);
            chestConfig.save(chestConfigFile);

            player.sendMessage("§aМинимальная редкость предметов в сундуке установлена на " + percentage + "%");
        } catch (NumberFormatException e) {
            player.sendMessage("§cВведите корректное число!");
        } catch (IOException e) {
            player.sendMessage("§cПроизошла ошибка при сохранении настроек!");
            e.printStackTrace();
        }

        return true;
    }
} 