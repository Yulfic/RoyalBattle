package com.royalbattle;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.event.player.PlayerJoinEvent;

public class ChestMenuListener implements Listener {
    public static final NamespacedKey RARITY_KEY = new NamespacedKey(RoyalBattle.getInstance(), "rarity");

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!ChestMenu.isMenu(event.getView().getTopInventory())) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        ItemStack clickedItem = event.getCurrentItem();
        ItemStack cursorItem = event.getCursor();

        // Обработка кликов в нашем меню
        if (event.getClickedInventory().equals(event.getView().getTopInventory())) {
            // Клик по стрелкам навигации
            if (clickedItem != null && clickedItem.getType().name().equals("ARROW")) {
                event.setCancelled(true);
                if (event.getSlot() == 45) {
                    ChestMenu.previousPage(player);
                } else if (event.getSlot() == 53) {
                    ChestMenu.nextPage(player);
                }
                return;
            }

            // Клик по предмету для изменения редкости
            if (clickedItem != null && (event.isRightClick() || event.isLeftClick())) {
                event.setCancelled(true);
                if (event.isRightClick()) {
                    modifyRarity(clickedItem, event.isShiftClick() ? 10 : 1);
                } else if (event.isLeftClick()) {
                    modifyRarity(clickedItem, event.isShiftClick() ? -10 : -1);
                }
                // После изменения редкости, сохраняем предмет в его текущем слоте
                ChestMenu.saveItem(player, event.getSlot(), clickedItem);
                return;
            }
            
            // Если предмет перемещается внутри меню или из инвентаря в меню, позволяем ему переместиться.
            // Сохранение произойдет при закрытии/перелистывании.
            event.setCancelled(false);

        } else if (event.getClickedInventory().equals(event.getView().getBottomInventory())) {
            // Клик в инвентаре игрока для перемещения в меню. Позволяем перемещение.
            event.setCancelled(false);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (ChestMenu.isMenu(event.getView().getTopInventory())) {
            Player player = (Player) event.getPlayer();
            // Сохраняем все предметы текущей страницы при закрытии
            ChestMenu.savePageItems(player, event.getView().getTopInventory());
            ChestMenu.closeMenu(player);
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        if (ChestMenu.isMenu(event.getPlayer().getOpenInventory().getTopInventory())) {
            event.setCancelled(true);
            event.getPlayer().getInventory().addItem(event.getItemDrop().getItemStack());
            // Так как предмет выкинут из меню, его нужно удалить из данных меню
            // Но это потребует информации о слоте, из которого он был выкинут, что сложно получить здесь.
            // Лучше обрабатывать это в InventoryClickEvent, если предмет перемещается через Q.
            // Пока просто перемещаем в инвентарь.
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        GameManager.getInstance().onPlayerJoin(event.getPlayer());
    }

    private void modifyRarity(ItemStack item, int amount) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        int currentRarity = meta.getPersistentDataContainer().getOrDefault(RARITY_KEY, PersistentDataType.INTEGER, 0);
        int newRarity = Math.max(0, Math.min(100, currentRarity + amount));
        
        meta.getPersistentDataContainer().set(RARITY_KEY, PersistentDataType.INTEGER, newRarity);
        
        // Обновляем название предмета с учетом редкости
        String displayName = meta.getDisplayName();
        if (displayName == null || displayName.isEmpty()) {
            displayName = item.getType().name();
        }
        
        // Удаляем старую информацию о редкости из названия
        int rarityTagIndex = displayName.lastIndexOf(" §7[");
        if (rarityTagIndex != -1) {
            displayName = displayName.substring(0, rarityTagIndex);
        }
        
        // Добавляем новую информацию о редкости
        String rarityColor = getRarityColor(newRarity);
        displayName = displayName + " §7[" + rarityColor + newRarity + "%§7]";
        
        meta.setDisplayName(displayName);
        item.setItemMeta(meta);
    }

    private String getRarityColor(int rarity) {
        if (rarity >= 80) return "§4"; // Красный
        if (rarity >= 60) return "§6"; // Золотой
        if (rarity >= 40) return "§b"; // Голубой
        if (rarity >= 20) return "§a"; // Зеленый
        return "§7"; // Серый
    }
} 