package com.royalbattle;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class Lang {
    private static Map<String, String> messages = new HashMap<>();
    private static File langFile;

    public static void reload() {
        try {
            langFile = new File(RoyalBattle.getInstance().getDataFolder(), "lang.yml");
            if (!langFile.exists()) {
                RoyalBattle.getInstance().saveResource("lang.yml", false);
            }
            FileConfiguration config = YamlConfiguration.loadConfiguration(langFile);
            messages.clear();
            for (String key : config.getKeys(false)) {
                messages.put(key, config.getString(key));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static String get(String key) {
        if (messages.isEmpty()) reload();
        return messages.getOrDefault(key, "§c[Нет перевода: " + key + "]");
    }

    public static String get(String key, Map<String, String> placeholders) {
        String msg = get(key);
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                msg = msg.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        return msg;
    }
} 