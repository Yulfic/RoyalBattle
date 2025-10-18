package com.royalbattle;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.plugin.java.JavaPlugin;

public class ImmortalityTotemListener implements Listener {

    private final JavaPlugin plugin;
    private final NamespacedKey immortalityTotemKey;
    private final NamespacedKey totemDisabledKey;
    private final PvPManager pvpManager;

    public ImmortalityTotemListener(JavaPlugin plugin) {
        this.plugin = plugin;
        this.immortalityTotemKey = new NamespacedKey(plugin, "immortality_totem");
        this.totemDisabledKey = new NamespacedKey(plugin, "totem_disabled");
        this.pvpManager = PvPManager.getInstance(plugin);
    }

    private boolean isCustomTotem(ItemStack item) {
        if (item == null || item.getType() != Material.TOTEM_OF_UNDYING) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && 
               meta.getPersistentDataContainer().has(immortalityTotemKey, PersistentDataType.BYTE) &&
               meta.getPersistentDataContainer().has(totemDisabledKey, PersistentDataType.BYTE);
    }

    private void playTotemAnimation(Player player) {
        // Проигрываем звук активации тотема
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
        
        // Создаем частицы вокруг игрока
        for (int i = 0; i < 360; i += 10) {
            double angle = Math.toRadians(i);
            double x = Math.cos(angle) * 0.5;
            double z = Math.sin(angle) * 0.5;
            player.getWorld().spawnParticle(
                Particle.TOTEM,
                player.getLocation().add(x, 1, z),
                1, 0, 0, 0, 0
            );
        }

        // Создаем эффект золотых частиц
        player.getWorld().spawnParticle(
            Particle.TOTEM,
            player.getLocation().add(0, 1, 0),
            50, 0.5, 0.5, 0.5, 0.1
        );
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getEntity();
        if (player.getHealth() - event.getFinalDamage() <= 0) {
            // Проверяем, держит ли игрок наш тотем
            if (isCustomTotem(player.getInventory().getItemInMainHand()) || 
                isCustomTotem(player.getInventory().getItemInOffHand())) {
                // Если игрок держит наш тотем, отменяем стандартное поведение тотема
                event.setCancelled(false); // Позволяем урону пройти
                
                // Удаляем тотем из инвентаря
                if (isCustomTotem(player.getInventory().getItemInMainHand())) {
                    player.getInventory().setItemInMainHand(null);
                }
                if (isCustomTotem(player.getInventory().getItemInOffHand())) {
                    player.getInventory().setItemInOffHand(null);
                }
            }
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        // ОБНОВЛЯЕМ alive-статус
        GameManager.getInstance().setAlive(player, false);
        // ПРОВЕРЯЕМ ПОБЕДИТЕЛЯ
        GameManager.getInstance().checkWinner();
        
        // Создаем новый тотем бессмертия из конфига
        ItemStack totemDrop = CustomItems.getImmortalityTotem();
        
        // Выбрасываем тотем на месте смерти
        player.getWorld().dropItemNaturally(player.getLocation(), totemDrop);

        // Перемещаем игрока в режим наблюдателя через 1 тик после смерти
        new BukkitRunnable() {
            @Override
            public void run() {
                player.setGameMode(GameMode.SPECTATOR);
                player.sendMessage("§cВы погибли и перешли в режим наблюдателя!");
            }
        }.runTaskLater(plugin, 1L);
    }

    @EventHandler
    public void onPlayerRightClick(PlayerInteractEvent event) {
        if (!event.hasItem() || event.getItem() == null) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack clickedItem = event.getItem();

        if (event.getAction().name().contains("RIGHT_CLICK")) {
            if (isCustomTotem(clickedItem)) {
                // Если игра не активна, отменяем использование тотема
                if (!GameManager.getInstance().isGameActive()) {
                    event.setCancelled(true);
                    return;
                }

                // Это наш тотем, обрабатываем правый клик
                event.setCancelled(true); // Отменяем стандартное действие

                // Уменьшаем количество тотемов в руке
                if (clickedItem.getAmount() > 1) {
                    clickedItem.setAmount(clickedItem.getAmount() - 1);
                } else {
                    player.getInventory().setItemInMainHand(null); // Если один, удаляем полностью
                }

                // Добавляем одно сердечко (2 здоровья)
                double currentMaxHealth = player.getMaxHealth();
                player.setMaxHealth(currentMaxHealth + 2.0);
                player.sendMessage("§aВы использовали Тотем Бессмертия и получили одно сердечко!");

                // Проигрываем анимацию активации тотема
                playTotemAnimation(player);
            }
        }
    }
} 