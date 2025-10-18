package com.royalbattle;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class GameCommand implements CommandExecutor {
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cЭта команда может быть использована только игроком!");
            return true;
        }

        Player player = (Player) sender;
        if (!player.hasPermission("royalbattle.game")) {
            player.sendMessage("§cУ вас нет прав на использование этой команды!");
            return true;
        }

        if (args.length == 0) {
            player.sendMessage("§cИспользование: /royalbattle <start|stop>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start":
                if (!player.hasPermission("royalbattle.start")) {
                    player.sendMessage(Lang.get("no_permission_start"));
                    return true;
                }
                if (GameManager.getInstance().isGameActive()) {
                    player.sendMessage(Lang.get("game_already_started"));
                    return true;
                }
                GameManager.getInstance().startGame();
                player.sendMessage(Lang.get("game_started"));
                break;

            case "stop":
                if (!player.hasPermission("royalbattle.stop")) {
                    player.sendMessage(Lang.get("no_permission_stop"));
                    return true;
                }
                if (!GameManager.getInstance().isGameActive()) {
                    player.sendMessage(Lang.get("game_not_started"));
                    return true;
                }
                GameManager.getInstance().stopGame();
                player.sendMessage(Lang.get("game_stopped"));
                break;

            case "reload":
                if (!player.hasPermission("royalbattle.reload")) {
                    player.sendMessage(Lang.get("no_permission_reload"));
                    return true;
                }
                RoyalBattle.getInstance().reloadConfig();
                Lang.reload();
                player.sendMessage(Lang.get("plugin_reload"));
                break;

            case "list":
                if (!player.hasPermission("royalbattle.list")) {
                    player.sendMessage(Lang.get("no_permission_list"));
                    return true;
                }
                java.util.Set<java.util.UUID> participants = GameManager.getInstance().getParticipants();
                java.util.Map<java.util.UUID, Boolean> alive = GameManager.getInstance().getAliveParticipants();
                if (participants.isEmpty()) {
                    player.sendMessage(Lang.get("participants_list_empty"));
                    return true;
                }
                player.sendMessage(Lang.get("participants_list_header"));
                for (java.util.UUID uuid : participants) {
                    org.bukkit.OfflinePlayer p = org.bukkit.Bukkit.getOfflinePlayer(uuid);
                    String name = p.getName() != null ? p.getName() : uuid.toString();
                    boolean isAlive = alive.getOrDefault(uuid, true);
                    boolean isOnline = p.isOnline();
                    String status = (isAlive ? Lang.get("participants_list_status_alive") : Lang.get("participants_list_status_dead")) + " " + (isOnline ? Lang.get("participants_list_status_online") : Lang.get("participants_list_status_offline"));
                    player.sendMessage(Lang.get("participants_list_entry").replace("%name%", name).replace("%status%", status));
                }
                break;

            default:
                player.sendMessage(Lang.get("unknown_subcommand"));
                break;
        }

        return true;
    }
} 