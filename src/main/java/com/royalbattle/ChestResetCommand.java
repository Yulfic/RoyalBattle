package com.royalbattle;

import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.boss.BossBar;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class ChestResetCommand implements CommandExecutor {
    private final Random random = new Random();
    private static final ConcurrentHashMap<String, Boolean> chunkCache = new ConcurrentHashMap<>();
    private static final int MAX_CHUNKS_PER_TICK = 6; // Увеличено для ускорения заполнения
    private static final int TICK_DELAY = 2; // Задержка между обработками чанков

    // Для остановки процесса
    private static BukkitRunnable currentSectionTask = null;
    private static BossBar currentBossBar = null;
    private static Player currentPlayer = null;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (label.equalsIgnoreCase("chestresetstop")) {
            if (currentSectionTask != null) {
                currentSectionTask.cancel();
                currentSectionTask = null;
                if (currentBossBar != null) {
                    currentBossBar.removeAll();
                    currentBossBar = null;
                }
                if (currentPlayer != null) {
                    currentPlayer.sendMessage("§cЗаполнение сундуков остановлено!");
                    currentPlayer = null;
                }
                sender.sendMessage("§aПроцесс заполнения сундуков был остановлен.");
            } else {
                sender.sendMessage("§eНет активного процесса заполнения сундуков.");
            }
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cЭта команда может быть использована только игроком!");
            return true;
        }

        Player player = (Player) sender;
        if (!player.hasPermission("royalbattle.chestreset")) {
            player.sendMessage("§cУ вас нет прав на использование этой команды!");
            return true;
        }

        try {
        World world = player.getWorld();
        WorldBorder border = world.getWorldBorder();
        double size = border.getSize();
        double centerX = border.getCenter().getX();
        double centerZ = border.getCenter().getZ();
        double valuableBorder = size * RoyalBattle.getInstance().getConfig()
                .getDouble("chests.valuable-items-border-percentage") / 100.0;

        List<ItemStack> menuItems = new ArrayList<>();
        ConfigurationSection itemsSection = RoyalBattle.getInstance().getMenuConfig()
                .getConfigurationSection("items");
        if (itemsSection != null) {
            for (String page : itemsSection.getKeys(false)) {
                ConfigurationSection pageSection = itemsSection.getConfigurationSection(page);
                if (pageSection != null) {
                    for (String slot : pageSection.getKeys(false)) {
                        ConfigurationSection itemSection = pageSection.getConfigurationSection(slot);
                        if (itemSection != null) {
                            ItemStack item = itemSection.getItemStack("item");
                            if (item != null) {
                                ItemMeta meta = item.getItemMeta();
                                if (meta != null && meta.hasDisplayName()) {
                                    String displayName = meta.getDisplayName();
                                    int rarityStartIndex = displayName.lastIndexOf(" §7[");
                                    if (rarityStartIndex != -1) {
                                        displayName = displayName.substring(0, rarityStartIndex);
                                        if (displayName.equals(item.getType().name())) {
                                            meta.setDisplayName(null);
                                        } else {
                                            meta.setDisplayName(displayName);
                                        }
                                        item.setItemMeta(meta);
                                    }
                                }
                                menuItems.add(item);
                            }
                        }
                    }
                }
            }
        }

        if (menuItems.isEmpty()) {
            player.sendMessage("§cВ меню нет предметов для заполнения сундуков!");
            return true;
        }

            player.sendMessage("§aДелю мир на части 50x50 блоков и начинаю обработку...");
            processWorldInSections(world, centerX, centerZ, size, menuItems, player, valuableBorder);
            
            return true;
        } catch (Exception e) {
            player.sendMessage("§cПроизошла ошибка при выполнении команды!");
            RoyalBattle.getInstance().getLogger().log(Level.SEVERE, "Ошибка при выполнении команды chestreset", e);
            return true;
        }
    }

    // Новый метод: обработка мира по частям 50x50
    private void processWorldInSections(World world, double centerX, double centerZ, double size, List<ItemStack> menuItems, Player player, double valuableBorder) {
        int sectionSize = 100;
        double minX = centerX - size / 2;
        double minZ = centerZ - size / 2;
        double maxX = centerX + size / 2;
        double maxZ = centerZ + size / 2;
        int sectionsX = (int) Math.ceil((maxX - minX) / sectionSize);
        int sectionsZ = (int) Math.ceil((maxZ - minZ) / sectionSize);
        List<int[]> sections = new ArrayList<>();
        for (int sx = 0; sx < sectionsX; sx++) {
            for (int sz = 0; sz < sectionsZ; sz++) {
                sections.add(new int[]{sx, sz});
            }
        }
            BossBar bossBar = RoyalBattle.getInstance().getServer().createBossBar(
                "§aПрогресс обработки частей: §e0% (0/" + sections.size() + ")",
                BarColor.YELLOW,
                BarStyle.SOLID
            );
            bossBar.addPlayer(player);
        // Сохраняем текущие объекты для возможности остановки
        currentBossBar = bossBar;
        currentPlayer = player;
        processNextSection(world, centerX, centerZ, minX, minZ, sectionSize, size, menuItems, player, valuableBorder, sections, 0, bossBar);
    }

    // Новый метод: обработка одной части и переход к следующей
    private void processNextSection(World world, double centerX, double centerZ, double minX, double minZ, int sectionSize, double size, List<ItemStack> menuItems, Player player, double valuableBorder, List<int[]> sections, int sectionIndex, BossBar bossBar) {
        if (sectionIndex >= sections.size()) {
            bossBar.setTitle("§aОбработка завершена! Всего частей: " + sections.size());
            bossBar.removeAll();
            player.sendMessage("§aЗаполнение сундуков завершено по всем частям!");
            // Сброс текущих объектов
            currentBossBar = null;
            currentPlayer = null;
            currentSectionTask = null;
            return;
        }
        int[] section = sections.get(sectionIndex);
        int sx = section[0];
        int sz = section[1];
        double secMinX = minX + sx * sectionSize;
        double secMinZ = minZ + sz * sectionSize;
        double secMaxX = Math.min(secMinX + sectionSize, minX + size);
        double secMaxZ = Math.min(secMinZ + sectionSize, minZ + size);
        // Собираем чанки для этой части
        List<int[]> chunkCoords = new ArrayList<>();
        int minChunkX = (int) Math.floor(secMinX / 16.0);
        int maxChunkX = (int) Math.ceil(secMaxX / 16.0);
        int minChunkZ = (int) Math.floor(secMinZ / 16.0);
        int maxChunkZ = (int) Math.ceil(secMaxZ / 16.0);
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                chunkCoords.add(new int[]{cx, cz});
            }
        }
        // Ищем сундуки в этой части и заполняем их
        BukkitRunnable sectionTask = new BukkitRunnable() {
            boolean started = false;
                @Override
                public void run() {
                if (!started) {
                    started = true;
                    findAllChestsAsync(world, chunkCoords, centerX, centerZ, size, (allChests) -> {
                        fillChestsAsync(allChests, valuableBorder, menuItems, player, centerX, centerZ, size);
                        int done = sectionIndex + 1;
                        int total = sections.size();
                        int percent = (int) (100.0 * done / total);
                        bossBar.setTitle("§aПрогресс обработки частей: §e" + percent + "% (" + done + "/" + total + ")");
                        // После заполнения сундуков в этой части — переходим к следующей
                        processNextSection(world, centerX, centerZ, minX, minZ, sectionSize, size, menuItems, player, valuableBorder, sections, sectionIndex + 1, bossBar);
                        this.cancel();
                    }, player);
                }
            }
        };
        currentSectionTask = sectionTask;
        sectionTask.runTaskTimer(RoyalBattle.getInstance(), 0L, 1L);
    }

    // Новый метод: асинхронный сбор списка всех чанков
    private void collectChunksAsync(World world, double centerX, double centerZ, double size, java.util.function.Consumer<List<int[]>> callback, Player player) {
        new BukkitRunnable() {
            List<int[]> chunkCoords = new ArrayList<>();
            int minChunkX = (int) Math.floor((centerX - size / 2) / 16.0);
            int maxChunkX = (int) Math.ceil((centerX + size / 2) / 16.0);
            int minChunkZ = (int) Math.floor((centerZ - size / 2) / 16.0);
            int maxChunkZ = (int) Math.ceil((centerZ + size / 2) / 16.0);
            int currentChunkX = minChunkX;
            int currentChunkZ = minChunkZ;
            @Override
            public void run() {
                for (int i = 0; i < MAX_CHUNKS_PER_TICK && currentChunkX <= maxChunkX; i++) {
                    chunkCoords.add(new int[]{currentChunkX, currentChunkZ});
                    currentChunkZ++;
                    if (currentChunkZ > maxChunkZ) {
                        currentChunkZ = minChunkZ;
                        currentChunkX++;
                    }
                }
                if (currentChunkX > maxChunkX) {
                    this.cancel();
                    callback.accept(chunkCoords);
                }
            }
        }.runTaskTimer(RoyalBattle.getInstance(), 0L, TICK_DELAY);
    }

    // Новый метод: поиск сундуков по готовому списку чанков
    private void findAllChestsAsync(World world, List<int[]> chunkCoords, double centerX, double centerZ, double size, java.util.function.Consumer<List<Chest>> callback, Player player) {
        new BukkitRunnable() {
            List<Chest> foundChests = new ArrayList<>();
            int currentIndex = 0;
            @Override
            public void run() {
                try {
                    for (int i = 0; i < MAX_CHUNKS_PER_TICK && currentIndex < chunkCoords.size(); i++) {
                        int[] coords = chunkCoords.get(currentIndex);
                        int chunkX = coords[0];
                        int chunkZ = coords[1];
                        org.bukkit.Chunk chunk = world.getChunkAt(chunkX, chunkZ);
                                for (BlockState blockState : chunk.getTileEntities()) {
                                    if (blockState instanceof Chest) {
                                Chest chest = (Chest) blockState;
                                double blockX = chest.getX();
                                double blockZ = chest.getZ();
                                if (blockX >= (centerX - size/2) && blockX <= (centerX + size/2) &&
                                    blockZ >= (centerZ - size/2) && blockZ <= (centerZ + size/2)) {
                                    foundChests.add(chest);
                                }
                            }
                        }
                        currentIndex++;
                    }
                    if (currentIndex >= chunkCoords.size()) {
                        this.cancel();
                        callback.accept(foundChests);
                    }
                } catch (Exception e) {
                    player.sendMessage("§cОшибка при поиске сундуков!");
                    RoyalBattle.getInstance().getLogger().log(Level.SEVERE, "Ошибка при поиске сундуков", e);
                    this.cancel();
                }
            }
        }.runTaskTimer(RoyalBattle.getInstance(), 0L, TICK_DELAY);
    }

    // Новый метод для заполнения найденных сундуков
    private void fillChestsAsync(List<Chest> chests, double valuableBorder, List<ItemStack> menuItems, Player player, double centerX, double centerZ, double size) {
        final int[] chestsFilled = {0};
        final int totalChests = chests.size();
        BossBar bossBar = RoyalBattle.getInstance().getServer().createBossBar(
                "§aЗаполнение сундуков: §e0%",
                BarColor.GREEN,
                BarStyle.SOLID
        );
        bossBar.addPlayer(player);
        new BukkitRunnable() {
            int currentIndex = 0;
            @Override
            public void run() {
                try {
                    for (int i = 0; i < MAX_CHUNKS_PER_TICK && currentIndex < chests.size(); i++) {
                        Chest chest = chests.get(currentIndex);
                        double blockX = chest.getX();
                        double blockZ = chest.getZ();
                            double distanceFromCenter = Math.sqrt(
                                Math.pow(blockX - centerX, 2) + 
                                Math.pow(blockZ - centerZ, 2)
                            );
                            chest.getInventory().clear();
                            List<ItemStack> itemsForThisChest = new ArrayList<>();
                            for (ItemStack item : menuItems) {
                                boolean shouldAddItem = false;
                                int itemRarity = 0;
                                ItemMeta meta = item.getItemMeta();
                                if (meta != null) {
                                    itemRarity = meta.getPersistentDataContainer().getOrDefault(ChestMenuListener.RARITY_KEY, org.bukkit.persistence.PersistentDataType.INTEGER, 0);
                                }
                                // Ограничение только для центра
                                if (distanceFromCenter <= valuableBorder) {
                                    int maxRarity = RoyalBattle.getInstance().getConfig().getInt("chests.valuable-items-max-rarity", 100);
                                    if (itemRarity > maxRarity) continue;
                                }
                                if (random.nextInt(100) < RoyalBattle.getInstance().getConfig().getInt("chests.valuable-items-center-chance")) {
                                    shouldAddItem = true;
                                } else if (distanceFromCenter > valuableBorder) {
                                    if (random.nextInt(100) < 70) {
                                        shouldAddItem = true;
                                    }
                                } else {
                                    if (random.nextInt(100) < 30) {
                                        shouldAddItem = true;
                                    }
                                }
                                if (shouldAddItem) {
                                    ItemMeta itemMeta = item.getItemMeta();
                                    int rarity = 0;
                                    if (itemMeta != null) {
                                        rarity = itemMeta.getPersistentDataContainer().getOrDefault(ChestMenuListener.RARITY_KEY, org.bukkit.persistence.PersistentDataType.INTEGER, 0);
                                    }
                                                        int copiesToAdd = 1;
                                    if (rarity <= 20) {
                                        copiesToAdd = 3;
                                    } else if (rarity <= 40) {
                                        copiesToAdd = 2;
                                    }
                                                        for (int j = 0; j < copiesToAdd; j++) {
                                        ItemStack itemToPlace = item.clone();
                                                            ItemMeta newMeta = itemToPlace.getItemMeta();
                                                            if (newMeta != null) {
                                        ItemMeta originalMeta = item.getItemMeta();
                                                                if (originalMeta != null) {
                                            if (originalMeta.hasEnchants()) {
                                                originalMeta.getEnchants().forEach((enchant, level) -> newMeta.addEnchant(enchant, level, true));
                                            }
                                            if (originalMeta.hasCustomModelData()) {
                                                newMeta.setCustomModelData(originalMeta.getCustomModelData());
                                            }
                                            newMeta.setDisplayName(null);
                                        }
                                        itemToPlace.setItemMeta(newMeta);
                                                            }
                                        int amount = 1;
                                        int maxStack = itemToPlace.getMaxStackSize();
                                        if (maxStack > 1) {
                                            if (rarity <= 20) {
                                                amount = random.nextInt(33) + 32;
                                            } else {
                                                amount = 1;
                                            }
                                            if (amount > maxStack) amount = maxStack;
                                        }
                                        itemToPlace.setAmount(amount);
                                        itemsForThisChest.add(itemToPlace);
                                    }
                                }
                            }
                            int fillPercentage = random.nextInt(
                                RoyalBattle.getInstance().getConfig().getInt("chests.default-fill-percentage.max") -
                                RoyalBattle.getInstance().getConfig().getInt("chests.default-fill-percentage.min") + 1
                            ) + RoyalBattle.getInstance().getConfig().getInt("chests.default-fill-percentage.min");
                            int slotsToFill = (int) (chest.getInventory().getSize() * fillPercentage / 100.0);
                            if (!itemsForThisChest.isEmpty()) {
                                                    for (int j = 0; j < slotsToFill && !itemsForThisChest.isEmpty(); j++) {
                                    int slot = random.nextInt(chest.getInventory().getSize());
                                    int itemIndex = random.nextInt(itemsForThisChest.size());
                                    chest.getInventory().setItem(slot, itemsForThisChest.get(itemIndex));
                                    itemsForThisChest.remove(itemIndex);
                            }
                        }
                        chestsFilled[0]++;
                        currentIndex++;
                    }
                    bossBar.setTitle(String.format("§aЗаполнение сундуков: §e%d%% §7(%d/%d)",
                            (int) (100.0 * chestsFilled[0] / totalChests), chestsFilled[0], totalChests));
                    if (currentIndex >= chests.size()) {
                        bossBar.removeAll();
                        player.sendMessage(String.format("§aЗаполнение сундуков завершено! Заполнено %d из %d сундуков.",
                                chestsFilled[0], totalChests));
                        this.cancel();
                    }
                } catch (Exception e) {
                    bossBar.removeAll();
                    player.sendMessage("§cПроизошла ошибка при заполнении сундуков!");
                    RoyalBattle.getInstance().getLogger().log(Level.SEVERE, "Ошибка при заполнении сундуков", e);
                    this.cancel();
                }
            }
        }.runTaskTimer(RoyalBattle.getInstance(), 0L, TICK_DELAY);
    }
} 