package com.royalbattle;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.configuration.ConfigurationSection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public class ChestMenu {
    private static final int ROWS = 6;
    private static final int SLOTS = ROWS * 9;
    private static final Map<Player, Integer> playerPages = new ConcurrentHashMap<>();
    private static final Random random = new Random();
    private static final Map<Player, Boolean> isPageTransitioning = new ConcurrentHashMap<>();

    public static void openMenu(Player player) {
        playerPages.put(player, 0);
        updateMenu(player);
    }

    public static void updateMenu(Player player) {
        int page = playerPages.get(player);
        Inventory inv = Bukkit.createInventory(null, SLOTS, "Меню сундука - Страница " + (page + 1));

        // Добавляем стрелки для навигации
        ItemStack prevPage = new ItemStack(Material.ARROW);
        ItemMeta prevMeta = prevPage.getItemMeta();
        prevMeta.setDisplayName("§fПредыдущая страница");
        prevPage.setItemMeta(prevMeta);
        inv.setItem(45, prevPage);

        ItemStack nextPage = new ItemStack(Material.ARROW);
        ItemMeta nextMeta = nextPage.getItemMeta();
        nextMeta.setDisplayName("§fСледующая страница");
        nextPage.setItemMeta(nextMeta);
        inv.setItem(53, nextPage);

        // Загружаем предметы из конфига
        ConfigurationSection itemsSection = RoyalBattle.getInstance().getMenuConfig()
                .getConfigurationSection("items." + page);
        
        if (itemsSection != null) {
            for (String slot : itemsSection.getKeys(false)) {
                ConfigurationSection itemSection = itemsSection.getConfigurationSection(slot);
                if (itemSection != null) {
                    ItemStack item = itemSection.getItemStack("item");
                    if (item != null) {
                        inv.setItem(Integer.parseInt(slot), item);
                    }
                }
            }
        }

        player.openInventory(inv);
    }

    public static void saveItem(Player player, int slot, ItemStack item) {
        int page = playerPages.get(player);
        String path = "items." + page + "." + slot;
        RoyalBattle.getInstance().getMenuConfig().set(path + ".item", item);
        RoyalBattle.getInstance().saveMenuConfig();
    }

    public static void savePageItems(Player player, Inventory inventory) {
        int page = playerPages.get(player);
        RoyalBattle.getInstance().getMenuConfig().set("items." + page, null);

        for (int i = 0; i < SLOTS; i++) {
            if (i == 45 || i == 53) continue;
            ItemStack item = inventory.getItem(i);
            if (item != null && !item.getType().isAir()) {
                RoyalBattle.getInstance().getMenuConfig().set("items." + page + "." + i + ".item", item);
            }
        }
        RoyalBattle.getInstance().saveMenuConfig();
    }

    public static void nextPage(Player player) {
        isPageTransitioning.put(player, true);
        savePageItems(player, player.getOpenInventory().getTopInventory());
        int currentPage = playerPages.get(player);
        playerPages.put(player, currentPage + 1);
        updateMenu(player);
    }

    public static void previousPage(Player player) {
        isPageTransitioning.put(player, true);
        savePageItems(player, player.getOpenInventory().getTopInventory());
        int currentPage = playerPages.get(player);
        if (currentPage > 0) {
            playerPages.put(player, currentPage - 1);
            updateMenu(player);
        } else {
            player.sendMessage("§cВы уже на первой странице!");
        }
    }

    public static void closeMenu(Player player) {
        if (!isPageTransitioning.getOrDefault(player, false)) {
            playerPages.remove(player);
        }
        isPageTransitioning.remove(player);
    }

    public static boolean isMenu(Inventory inventory) {
        if (inventory.getViewers().isEmpty()) return false;
        return inventory.getViewers().get(0).getOpenInventory().getTitle().startsWith("Меню сундука");
    }

    public static int getCurrentPage(Player player) {
        return playerPages.getOrDefault(player, 0);
    }
} 