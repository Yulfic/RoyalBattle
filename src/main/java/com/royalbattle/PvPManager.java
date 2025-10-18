package com.royalbattle;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PvPManager {
    private static PvPManager instance;
    private final JavaPlugin plugin;
    private final Map<UUID, BossBar> playerBossBars;
    private final Map<UUID, BukkitTask> playerTasks;
    private final Map<UUID, UUID> playerOpponents;
    private final Map<UUID, BukkitTask> immortalityTasks;
    private final Map<UUID, Long> lastCombatTime;
    private static final int COMBAT_DURATION = 30; // 30 секунд
    private static final long COMBAT_TIMEOUT = 10000; // 10 секунд в миллисекундах

    private PvPManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.playerBossBars = new HashMap<>();
        this.playerTasks = new HashMap<>();
        this.playerOpponents = new HashMap<>();
        this.immortalityTasks = new HashMap<>();
        this.lastCombatTime = new HashMap<>();
    }

    public static PvPManager getInstance(JavaPlugin plugin) {
        if (instance == null) {
            instance = new PvPManager(plugin);
        }
        return instance;
    }

    public void activateImmortality(Player player) {
        // Отменяем предыдущий таймер бессмертия, если он есть
        deactivateImmortality(player);

        // Устанавливаем бессмертие на 30 секунд
        BukkitTask task = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            immortalityTasks.remove(player.getUniqueId());
            player.sendMessage("§cВаше бессмертие закончилось!");
        }, 600L); // 30 секунд * 20 тиков

        immortalityTasks.put(player.getUniqueId(), task);
        player.sendMessage("§aВы активировали бессмертие на 30 секунд!");
    }

    public void deactivateImmortality(Player player) {
        BukkitTask task = immortalityTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    public boolean isImmortal(Player player) {
        return immortalityTasks.containsKey(player.getUniqueId());
    }

    public void startCombat(Player player1, Player player2) {
        long currentTime = System.currentTimeMillis();
        lastCombatTime.put(player1.getUniqueId(), currentTime);
        lastCombatTime.put(player2.getUniqueId(), currentTime);

        // Если игроки уже в бою друг с другом, просто обновляем таймер
        if (isInCombat(player1) && getOpponent(player1) != null && getOpponent(player1).equals(player2.getUniqueId())) {
            updateCombat(player1, player2);
            return;
        }

        // Если игроки в бою с другими игроками, сначала завершаем эти бои
        if (isInCombat(player1)) {
            UUID currentOpponent1Id = playerOpponents.get(player1.getUniqueId());
            if (currentOpponent1Id != null) {
                Player currentOpponent1 = Bukkit.getPlayer(currentOpponent1Id);
                if (currentOpponent1 != null && currentOpponent1.isOnline()) {
                    endCombatForBoth(player1, currentOpponent1);
                } else {
                    // Очищаем данные, если противник офлайн
                    removeSinglePlayerCombatStatus(player1);
                    playerBossBars.remove(currentOpponent1Id);
                    BukkitTask task = playerTasks.remove(currentOpponent1Id);
                    if (task != null) task.cancel();
                    playerOpponents.remove(currentOpponent1Id);
                }
            }
        }
        if (isInCombat(player2)) {
            UUID currentOpponent2Id = playerOpponents.get(player2.getUniqueId());
            if (currentOpponent2Id != null) {
                Player currentOpponent2 = Bukkit.getPlayer(currentOpponent2Id);
                if (currentOpponent2 != null && currentOpponent2.isOnline()) {
                    endCombatForBoth(player2, currentOpponent2);
                } else {
                    // Очищаем данные, если противник офлайн
                    removeSinglePlayerCombatStatus(player2);
                    playerBossBars.remove(currentOpponent2Id);
                    BukkitTask task = playerTasks.remove(currentOpponent2Id);
                    if (task != null) task.cancel();
                    playerOpponents.remove(currentOpponent2Id);
                }
            }
        }

        // Создаем боссбары для обоих игроков
        BossBar bossBar1 = Bukkit.createBossBar(
            "§cВ бою с " + player2.getName(),
            BarColor.RED,
            BarStyle.SOLID
        );
        BossBar bossBar2 = Bukkit.createBossBar(
            "§cВ бою с " + player1.getName(),
            BarColor.RED,
            BarStyle.SOLID
        );

        // Показываем боссбары
        bossBar1.addPlayer(player1);
        bossBar2.addPlayer(player2);

        // Сохраняем боссбары
        playerBossBars.put(player1.getUniqueId(), bossBar1);
        playerBossBars.put(player2.getUniqueId(), bossBar2);

        // Сохраняем информацию о противниках
        playerOpponents.put(player1.getUniqueId(), player2.getUniqueId());
        playerOpponents.put(player2.getUniqueId(), player1.getUniqueId());

        // Запускаем таймеры
        startCombatTimer(player1, player2);
    }

    private void updateCombat(Player player1, Player player2) {
        // Обновляем текст боссбаров
        BossBar bossBar1 = playerBossBars.get(player1.getUniqueId());
        BossBar bossBar2 = playerBossBars.get(player2.getUniqueId());
        
        if (bossBar1 != null && bossBar2 != null) {
            bossBar1.setTitle("§cВ бою с " + player2.getName());
            bossBar2.setTitle("§cВ бою с " + player1.getName());
            
            // Сбрасываем прогресс
            bossBar1.setProgress(1.0);
            bossBar2.setProgress(1.0);
        }

        // Отменяем старые таймеры
        if (playerTasks.containsKey(player1.getUniqueId())) {
            playerTasks.get(player1.getUniqueId()).cancel();
        }
        if (playerTasks.containsKey(player2.getUniqueId())) {
            playerTasks.get(player2.getUniqueId()).cancel();
        }

        // Запускаем новые таймеры
        startCombatTimer(player1, player2);
    }

    private void startCombatTimer(Player player1, Player player2) {
        // Создаем таймер для первого игрока
        BukkitTask task1 = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            BossBar bossBar = playerBossBars.get(player1.getUniqueId());
            if (bossBar != null) {
                double progress = bossBar.getProgress() - (1.0 / (COMBAT_DURATION * 20));
                if (progress <= 0) {
                    endCombatForBoth(player1, player2); // Теперь вызывает endCombatForBoth
                } else {
                    bossBar.setProgress(progress);
                }
            }
        }, 0L, 1L);

        // Создаем таймер для второго игрока
        BukkitTask task2 = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            BossBar bossBar = playerBossBars.get(player2.getUniqueId());
            if (bossBar != null) {
                double progress = bossBar.getProgress() - (1.0 / (COMBAT_DURATION * 20));
                if (progress <= 0) {
                    endCombatForBoth(player2, player1); // Теперь вызывает endCombatForBoth
                } else {
                    bossBar.setProgress(progress);
                }
            }
        }, 0L, 1L);

        // Сохраняем таймеры
        playerTasks.put(player1.getUniqueId(), task1);
        playerTasks.put(player2.getUniqueId(), task2);
    }

    // Новый метод: Завершает бой для обоих указанных игроков.
    public void endCombatForBoth(Player player1, Player player2) {
        removeSinglePlayerCombatStatus(player1);
        removeSinglePlayerCombatStatus(player2);
    }

    // Новый вспомогательный метод: Удаляет боевой статус для одного игрока, не затрагивая таймер/боссбар противника
    public void removeSinglePlayerCombatStatus(Player player) { // Сделал public для RoyalBattle.onDisable
        UUID playerId = player.getUniqueId();
        
        BossBar bossBar = playerBossBars.remove(playerId);
        if (bossBar != null) {
            bossBar.removeAll();
        }

        BukkitTask task = playerTasks.remove(playerId);
        if (task != null) {
            task.cancel();
        }
        playerOpponents.remove(playerId); // Удаляем запись этого игрока из карты
    }

    // Измененный killPlayer - теперь он только устанавливает здоровье, без удаления боевого статуса
    public void killPlayer(Player player) {
        player.setHealth(0);
    }

    // Новый метод для обработки выхода игрока
    public void handlePlayerQuit(Player player) {
        UUID playerId = player.getUniqueId();
        UUID opponentId = playerOpponents.get(playerId);

        // Убиваем только если игрок был в бою
        if (isInCombat(player)) {
            killPlayer(player);
            player.setGameMode(org.bukkit.GameMode.SPECTATOR);
        }
        removeSinglePlayerCombatStatus(player); // Это удалит его боссбар и задачу

        // 2. Обновляем статус противника, если он был в бою с этим игроком
        if (opponentId != null) {
            Player opponent = Bukkit.getPlayer(opponentId);
            if (opponent != null && opponent.isOnline()) {
                // Таймер противника должен продолжать идти.
                // Просто удаляем ссылку на вышедшего игрока.
                playerOpponents.remove(opponentId); // Это удаляет запись противника из карты
                
                // Опционально: Обновляем заголовок боссбара противника
                BossBar opponentBossBar = playerBossBars.get(opponentId);
                if (opponentBossBar != null) {
                    opponentBossBar.setTitle("§aБой завершен: Противник покинул игру");
                }
            } else {
                // Если противник тоже офлайн, очищаем его остаточные данные
                playerBossBars.remove(opponentId);
                BukkitTask task = playerTasks.remove(opponentId);
                if (task != null) task.cancel();
                playerOpponents.remove(opponentId);
            }
        }
    }

    public boolean isInCombat(Player player) {
        Long lastCombat = lastCombatTime.get(player.getUniqueId());
        if (lastCombat == null) {
            return false;
        }
        return System.currentTimeMillis() - lastCombat < COMBAT_TIMEOUT;
    }

    public UUID getOpponent(Player player) {
        return playerOpponents.get(player.getUniqueId());
    }

    public void clearCombat(Player player) {
        lastCombatTime.remove(player.getUniqueId());
    }
} 