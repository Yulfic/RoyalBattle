package com.royalbattle;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.stream.Collectors;

public class CustomItems {

    public static ItemStack getImmortalityTotem() {
        RoyalBattle plugin = RoyalBattle.getPlugin(RoyalBattle.class);
        
        Material material = Material.valueOf(plugin.getConfig().getString("custom-items.immortality-totem.material", "TOTEM_OF_UNDYING"));
        String displayName = plugin.getConfig().getString("custom-items.immortality-totem.display-name", "§dТотем Бессмертия");
        int customModelData = plugin.getConfig().getInt("custom-items.immortality-totem.custom-model-data", 1);
        List<String> lore = plugin.getConfig().getStringList("custom-items.immortality-totem.lore");

        ItemStack totem = new ItemStack(material);
        ItemMeta meta = totem.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayName);
            meta.setCustomModelData(customModelData);
            meta.setLore(lore);

            NamespacedKey key = new NamespacedKey(plugin, "immortality_totem");
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

            NamespacedKey disabledKey = new NamespacedKey(plugin, "totem_disabled");
            meta.getPersistentDataContainer().set(disabledKey, PersistentDataType.BYTE, (byte) 1);

            totem.setItemMeta(meta);
        }
        return totem;
    }
} 