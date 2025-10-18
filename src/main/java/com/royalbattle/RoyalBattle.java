package com.royalbattle;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import org.bukkit.entity.Player;

public class RoyalBattle extends JavaPlugin {
    private static RoyalBattle instance;
    private FileConfiguration menuConfig;
    private File menuFile;
    private PvPManager pvpManager;

    @Override
    public void onEnable() {
        instance = this;
        
        // Сохраняем конфиг по умолчанию
        saveDefaultConfig();
        
        // Инициализируем файл для хранения данных меню
        menuFile = new File(getDataFolder(), "menu.yml");
        if (!menuFile.exists()) {
            try {
                menuFile.createNewFile();
            } catch (IOException e) {
                getLogger().severe("Не удалось создать файл menu.yml!");
                e.printStackTrace();
            }
        }
        menuConfig = YamlConfiguration.loadConfiguration(menuFile);
        
        // Инициализируем менеджеры
        pvpManager = PvPManager.getInstance(this);
        
        // Регистрируем команды
        getCommand("chestmenu").setExecutor(new ChestMenuCommand());
        getCommand("chestreset").setExecutor(new ChestResetCommand());
        getCommand("chestchance").setExecutor(new ChestChanceCommand());
        getCommand("chestvalue").setExecutor(new ChestValueCommand());
        getCommand("royalbattle").setExecutor(new GameCommand());
        
        // Регистрируем слушатели событий
        getServer().getPluginManager().registerEvents(new ChestMenuListener(), this);
        getServer().getPluginManager().registerEvents(new BlockBreakListener(), this);
        getServer().getPluginManager().registerEvents(new ImmortalityTotemListener(this), this);
        getServer().getPluginManager().registerEvents(new PvPListener(this), this);
        
        // Инициализируем GameManager
        GameManager.getInstance().initialize(this);
        Lang.reload();
        
        getLogger().info("RoyalBattle успешно включен!");
    }

    @Override
    public void onDisable() {
        // Сохраняем данные меню при выключении
        try {
            menuConfig.save(menuFile);
        } catch (IOException e) {
            getLogger().severe("Не удалось сохранить файл menu.yml!");
            e.printStackTrace();
        }
        
        // Очищаем все боссбары при выключении плагина
        if (pvpManager != null) {
            for (Player player : getServer().getOnlinePlayers()) {
                pvpManager.removeSinglePlayerCombatStatus(player);
            }
        }
        
        // Останавливаем игру при выключении плагина
        if (GameManager.getInstance().isGameActive()) {
            GameManager.getInstance().stopGame();
        }
        
        getLogger().info("RoyalBattle выключен!");
    }

    public static RoyalBattle getInstance() {
        return instance;
    }

    public FileConfiguration getMenuConfig() {
        return menuConfig;
    }

    public void saveMenuConfig() {
        try {
            menuConfig.save(menuFile);
        } catch (IOException e) {
            getLogger().severe("Не удалось сохранить файл menu.yml!");
            e.printStackTrace();
        }
    }
} 