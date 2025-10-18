package com.royalbattle;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class GameManager {
    private static GameManager instance;
    private boolean isGameActive;
    private boolean isPreparationPhase;
    private boolean isPvPEnabled = false;
    private BossBar bossBar;
    private BukkitTask preparationTimer;
    private BukkitTask mainTimer;
    private BukkitTask pvpTimer;
    private BukkitTask barrierShrinkTimer;
    private BukkitTask barrierShrinkTask;
    private JavaPlugin plugin;
    private final Set<java.util.UUID> participants = new HashSet<>();
    private final java.util.Map<java.util.UUID, Boolean> aliveParticipants = new java.util.HashMap<>();

    private GameManager() {
        this.isGameActive = false;
        this.isPreparationPhase = false;
        this.bossBar = Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
    }

    public static GameManager getInstance() {
        if (instance == null) {
            instance = new GameManager();
        }
        return instance;
    }

    public void initialize(JavaPlugin plugin) {
        this.plugin = plugin;
        FileConfiguration config = plugin.getConfig();
        this.isGameActive = config.getBoolean("game.active", false);
        this.isPreparationPhase = config.getBoolean("game.preparation", false);
        this.isPvPEnabled = config.getBoolean("game.pvp-enabled", false);
        this.participants.clear();
        this.aliveParticipants.clear();
        if (config.isList("game.participants")) {
            for (String uuid : config.getStringList("game.participants")) {
                try {
                    java.util.UUID id = java.util.UUID.fromString(uuid);
                    this.participants.add(id);
                    this.aliveParticipants.put(id, true); // по умолчанию живой
                } catch (Exception ignored) {}
            }
        }
        if (config.isConfigurationSection("game.alive")) {
            for (String uuid : config.getConfigurationSection("game.alive").getKeys(false)) {
                try {
                    java.util.UUID id = java.util.UUID.fromString(uuid);
                    boolean alive = config.getBoolean("game.alive." + uuid, true);
                    this.aliveParticipants.put(id, alive);
                } catch (Exception ignored) {}
            }
        }
        if (isGameActive) {
            stopGame();
        }
    }

    public void startGame() {
        if (isGameActive) {
            return;
        }
        isGameActive = true;
        isPreparationPhase = true;
        participants.clear();
        aliveParticipants.clear();
        for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
            participants.add(p.getUniqueId());
            aliveParticipants.put(p.getUniqueId(), true);
        }
        saveGameState();
        startBarrierShrinkTimer();
        
        // Показываем BossBar всем игрокам
        for (Player player : Bukkit.getOnlinePlayers()) {
            bossBar.addPlayer(player);
        }

        // Запускаем таймер подготовки
        int preparationTime = plugin.getConfig().getInt("game.timers.preparation", 10);
        startPreparationTimer(preparationTime);
    }

    public void stopGame() {
        if (!isGameActive) {
            return;
        }
        isGameActive = false;
        isPreparationPhase = false;
        saveGameState();
        
        // Останавливаем таймеры
        if (preparationTimer != null) {
            preparationTimer.cancel();
            preparationTimer = null;
        }
        if (mainTimer != null) {
            mainTimer.cancel();
            mainTimer = null;
        }
        if (pvpTimer != null) {
            pvpTimer.cancel();
            pvpTimer = null;
        }
        if (barrierShrinkTimer != null) { barrierShrinkTimer.cancel(); barrierShrinkTimer = null; }
        if (barrierShrinkTask != null) { barrierShrinkTask.cancel(); barrierShrinkTask = null; }

        // Скрываем BossBar
        bossBar.removeAll();
        bossBar.setTitle("");
        bossBar.setProgress(1.0);
    }

    public boolean isGameActive() {
        return isGameActive;
    }

    public boolean isPreparationPhase() {
        return isPreparationPhase;
    }

    private void startPreparationTimer(int seconds) {
        final int[] timeLeft = {seconds};
        
        preparationTimer = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            @Override
            public void run() {
                if (timeLeft[0] <= 0) {
                    preparationTimer.cancel();
                    preparationTimer = null;
                    isPreparationPhase = false;
                    removeBlocks();
                    startNoPvPTimer();
                    return;
                }

                bossBar.setTitle("Подготовка: " + timeLeft[0] + " сек");
                bossBar.setProgress((double) timeLeft[0] / seconds);
                timeLeft[0]--;
            }
        }, 0L, 20L);
    }

    // Таймер 30 минут без PvP
    private void startNoPvPTimer() {
        isPvPEnabled = false;
        int noPvPTime = plugin.getConfig().getInt("game.timers.no-pvp", 1800);
        final int[] timeLeft = {noPvPTime};
        pvpTimer = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            @Override
            public void run() {
                if (timeLeft[0] <= 0) {
                    pvpTimer.cancel();
                    pvpTimer = null;
                    isPvPEnabled = true;
                    startGameTimer();
                    return;
                }
                int minutes = timeLeft[0] / 60;
                int seconds = timeLeft[0] % 60;
                bossBar.setTitle(String.format("До начала PvP: %02d:%02d", minutes, seconds));
                bossBar.setProgress(noPvPTime > 0 ? (double) timeLeft[0] / noPvPTime : 1.0);
                timeLeft[0]--;
            }
        }, 0L, 20L);
    }

    private void startGameTimer() {
        int gameTime = plugin.getConfig().getInt("game.timers.game", 0);
        final int[] time = {0};
        mainTimer = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            @Override
            public void run() {
                time[0]++;
                int minutes = time[0] / 60;
                int seconds = time[0] % 60;
                bossBar.setTitle(String.format("Игра идёт: %02d:%02d", minutes, seconds));
                if (gameTime > 0) {
                    bossBar.setProgress((double) (gameTime - time[0]) / gameTime);
                    if (time[0] >= gameTime) {
                        mainTimer.cancel();
                        mainTimer = null;
                        stopGame();
                    }
                } else {
                    bossBar.setProgress(1.0);
                }
            }
        }, 0L, 20L);
    }

    private void removeBlocks() {
        List<String> blocksToRemove = plugin.getConfig().getStringList("game.blocks-to-remove");
        for (String blockLocation : blocksToRemove) {
            String[] parts = blockLocation.split(",");
            if (parts.length == 4) {
                World world = Bukkit.getWorld(parts[0]);
                if (world != null) {
                    int x = Integer.parseInt(parts[1]);
                    int y = Integer.parseInt(parts[2]);
                    int z = Integer.parseInt(parts[3]);
                    world.getBlockAt(x, y, z).setType(org.bukkit.Material.AIR);
                    plugin.getLogger().info("[RoyalBattle] Блок по координатам " + parts[0] + ", " + x + ", " + y + ", " + z + " заменён на воздух.");
                } else {
                    plugin.getLogger().warning("[RoyalBattle] Мир '" + parts[0] + "' не найден для удаления блока по координатам: " + blockLocation);
                }
            } else {
                plugin.getLogger().warning("[RoyalBattle] Некорректная запись координат блока: " + blockLocation);
            }
        }
    }

    public void addPlayer(Player player) {
        bossBar.addPlayer(player);
    }

    public void removePlayer(Player player) {
        bossBar.removePlayer(player);
    }

    public boolean isPvPEnabled() {
        return isPvPEnabled;
    }

    public void onPlayerJoin(Player player) {
        if (!isGameActive) return;
        if (!participants.contains(player.getUniqueId())) {
            player.setGameMode(org.bukkit.GameMode.SPECTATOR);
        }
        bossBar.addPlayer(player);
        if (isPreparationPhase) {
            // Подготовка
            bossBar.setTitle(Lang.get("bossbar_preparation").replace("%time%", "..."));
        } else if (!isPvPEnabled) {
            // До PvP
            bossBar.setTitle(Lang.get("bossbar_nopvp").replace("%min%", "..").replace("%sec%", ".."));
        } else {
            // Игра
            bossBar.setTitle(Lang.get("bossbar_game").replace("%min%", "..").replace("%sec%", ".."));
        }
        bossBar.setProgress(1.0);
    }

    private void saveGameState() {
        plugin.getConfig().set("game.active", isGameActive);
        plugin.getConfig().set("game.preparation", isPreparationPhase);
        plugin.getConfig().set("game.pvp-enabled", isPvPEnabled);
        java.util.List<String> uuids = new java.util.ArrayList<>();
        for (java.util.UUID uuid : participants) {
            uuids.add(uuid.toString());
        }
        plugin.getConfig().set("game.participants", uuids);
        // Сохраняем alive-статус
        for (java.util.UUID uuid : participants) {
            plugin.getConfig().set("game.alive." + uuid.toString(), aliveParticipants.getOrDefault(uuid, true));
        }
        plugin.saveConfig();
    }

    private void startBarrierShrinkTimer() {
        int delay = plugin.getConfig().getInt("barrier.shrink-delay", 172800); // сек
        barrierShrinkTimer = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            startBarrierShrink();
        }, delay * 20L);
    }

    private void startBarrierShrink() {
        org.bukkit.World world = Bukkit.getWorlds().get(0); // основной мир
        double finalRadius = plugin.getConfig().getDouble("barrier.final-radius", 50);
        double speed = plugin.getConfig().getDouble("barrier.shrink-speed", 0.1); // блоков в сек
        double currentRadius = world.getWorldBorder().getSize() / 2.0;
        double shrinkTime = (currentRadius - finalRadius) / speed; // в секундах
        long shrinkTicks = (long) (shrinkTime * 20L); // переводим секунды в тики
        world.getWorldBorder().setSize(finalRadius, shrinkTicks);
        plugin.getLogger().info("[RoyalBattle] Барьер начал сжиматься до " + finalRadius + " за " + shrinkTime + " секунд (" + shrinkTicks + " тиков).");
    }

    // Проверка победителя
    public void checkWinner() {
        int alive = 0;
        java.util.UUID lastAliveId = null;
        for (java.util.UUID uuid : participants) {
            if (aliveParticipants.getOrDefault(uuid, true)) {
                alive++;
                lastAliveId = uuid;
            }
        }
        if (alive == 1 && lastAliveId != null) {
            String winnerName = lastAliveId.toString();
            Player winner = Bukkit.getPlayer(lastAliveId);
            if (winner != null) winnerName = winner.getName();
            Bukkit.broadcastMessage("§aПобедитель: " + winnerName);
            // --- Запись победителя в win.yml ---
            org.bukkit.configuration.file.YamlConfiguration winConfig = new org.bukkit.configuration.file.YamlConfiguration();
            winConfig.set("winner.uuid", lastAliveId.toString());
            winConfig.set("winner.name", winnerName);
            try {
                java.io.File winFile = new java.io.File(plugin.getDataFolder(), "win.yml");
                winConfig.save(winFile);
            } catch (Exception e) {
                plugin.getLogger().warning("Не удалось сохранить win.yml: " + e.getMessage());
            }
            // --- конец записи ---
            stopGame();
        }
        if (alive == 0) {
            Bukkit.broadcastMessage("§cНет победителя!");
            stopGame();
        }
    }
    // Вызов checkWinner() можно делать после смерти/выхода игрока и периодически

    public void setAlive(Player player, boolean alive) {
        aliveParticipants.put(player.getUniqueId(), alive);
        saveGameState();
    }

    public java.util.Set<java.util.UUID> getParticipants() {
        return new java.util.HashSet<>(participants);
    }
    public java.util.Map<java.util.UUID, Boolean> getAliveParticipants() {
        return new java.util.HashMap<>(aliveParticipants);
    }
} 