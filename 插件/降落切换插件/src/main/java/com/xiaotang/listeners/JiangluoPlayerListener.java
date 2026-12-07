/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.entity.Player
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.EntityDamageEvent
 *  org.bukkit.event.entity.EntityDamageEvent$DamageCause
 *  org.bukkit.event.entity.PlayerDeathEvent
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryType
 *  org.bukkit.event.player.PlayerJoinEvent
 *  org.bukkit.event.player.PlayerMoveEvent
 *  org.bukkit.event.player.PlayerQuitEvent
 *  org.bukkit.event.player.PlayerRespawnEvent
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.potion.PotionEffect
 *  org.bukkit.potion.PotionEffectType
 *  org.bukkit.scheduler.BukkitRunnable
 */
package com.xiaotang.listeners;

import com.xiaotang.Jiangluo;
import com.xiaotang.utils.Respawn;
import com.xiaotang.utils.jiangluoConfig;
import com.xiaotang.utils.jiangluoSpawn;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class JiangluoPlayerListener
implements Listener {
    private final Jiangluo plugin;
    private final jiangluoConfig jiangluoConfig;
    private final Respawn respawn;
    private final Set<UUID> playersWithTempElytra = new HashSet<UUID>();
    private final Map<UUID, ItemStack> replacedChestplates = new HashMap<UUID, ItemStack>();
    private final Map<UUID, BukkitRunnable> playerTasks = new HashMap<UUID, BukkitRunnable>();
    private final Set<UUID> noFallDamagePlayers = new HashSet<UUID>();
    private final Map<UUID, Boolean> isRespawning = new HashMap<UUID, Boolean>();
    private final Map<UUID, Long> deathTime = new HashMap<UUID, Long>();
    private final Map<UUID, Location> respawnLocations = new HashMap<UUID, Location>();
    private final Map<UUID, Boolean> safeZonePlayers = new HashMap<UUID, Boolean>();
    private final Map<UUID, Boolean> waitForManualRespawn = new HashMap<UUID, Boolean>();

    public JiangluoPlayerListener(Jiangluo plugin) {
        this.plugin = plugin;
        this.jiangluoConfig = plugin.getConfigManager();
        this.respawn = plugin.getRespawnManager();
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        if (!player.hasPlayedBefore()) {
            Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, new Runnable(){

                @Override
                public void run() {
                    if (!player.isOnline()) {
                        return;
                    }
                    Location spawnLocation = JiangluoPlayerListener.this.getRandomSpawnLocation(player);
                    if (spawnLocation != null) {
                        player.teleport(spawnLocation);
                    }
                    Bukkit.getScheduler().runTaskLater((Plugin)JiangluoPlayerListener.this.plugin, new Runnable(){

                        @Override
                        public void run() {
                            if (player.isOnline()) {
                                JiangluoPlayerListener.this.giveTemporaryElytra(player);
                                String message = JiangluoPlayerListener.this.jiangluoConfig.getConfigString("\u6d88\u606f.\u9996\u6b21\u6d88\u606f", "\u00a7a\u968f\u673a\u4f4d\u7f6e\u4f20\u9001");
                                player.sendMessage(message);
                            }
                        }
                    }, 5L);
                }
            }, 10L);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        UUID playerId = player.getUniqueId();
        this.removePlayerTask(player);
        this.restoreChestplateOnDeath(event);
        this.playersWithTempElytra.remove(playerId);
        this.noFallDamagePlayers.remove(playerId);
        this.deathTime.put(playerId, System.currentTimeMillis());
        this.isRespawning.put(playerId, false);
        this.waitForManualRespawn.put(playerId, true);
        Location respawnLocation = this.getRandomSpawnLocation(player);
        this.respawnLocations.put(playerId, respawnLocation);
        this.safeZonePlayers.put(playerId, false);
        String deathMessage = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u6b7b\u4ea1\u63d0\u793a", "\u00a7c\u70b9\u51fb\u590d\u6d3b\u6309\u94ae\u5f00\u59cb\u5012\u8ba1\u65f6");
        try {
            player.sendTitle(this.jiangluoConfig.getConfigString("\u6d88\u606f.\u6b7b\u4ea1\u6807\u9898", "\u00a7c\u4f60\u5df2\u6b7b\u4ea1"), deathMessage, 0, 60, 20);
        }
        catch (Exception e) {
            player.sendMessage(deathMessage);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (this.waitForManualRespawn.containsKey(playerId) && this.waitForManualRespawn.get(playerId).booleanValue()) {
            this.waitForManualRespawn.put(playerId, false);
            this.isRespawning.put(playerId, true);
            Location safeZone = this.getSafeZoneLocation();
            event.setRespawnLocation(safeZone);
            this.safeZonePlayers.put(playerId, true);
            this.setInvulnerable(player, true);
            this.giveSafeZoneProtection(player);
            String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u5b89\u5168\u533a\u57df\u63d0\u793a", "\u00a7a\u4f60\u5df2\u8fdb\u5165\u5b89\u5168\u533a\u57df");
            player.sendMessage(message);
            String countdownMessage = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u5012\u8ba1\u65f6\u5f00\u59cb", "\u00a7e\u5012\u8ba1\u65f6\u5f00\u59cb\uff0c{time}\u79d2\u540e\u4f20\u9001");
            player.sendMessage(countdownMessage.replace("{time}", String.valueOf(this.jiangluoConfig.getConfig().getInt("\u590d\u6d3b.\u81ea\u52a8\u590d\u6d3b\u5ef6\u8fdf", 3))));
            Location respawnLocation = this.respawnLocations.get(playerId);
            if (respawnLocation != null) {
                this.respawn.startAutoRespawn(player, respawnLocation);
            }
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player)event.getWhoClicked();
        UUID playerId = player.getUniqueId();
        if (event.getInventory().getType() == InventoryType.PLAYER && player.isDead() && this.waitForManualRespawn.containsKey(playerId) && this.waitForManualRespawn.get(playerId).booleanValue()) {
            String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u70b9\u51fb\u590d\u6d3b\u63d0\u793a", "\u00a7a\u70b9\u51fb\u590d\u6d3b\u6309\u94ae\u5f00\u59cb\u5012\u8ba1\u65f6");
            try {
                player.sendTitle("", message, 0, 20, 10);
            }
            catch (Exception e) {
                player.sendMessage(message);
            }
        }
    }

    private Location getSafeZoneLocation() {
        return this.jiangluoConfig.getSafeZoneLocation();
    }

    private int getSafeZoneRadius() {
        return this.jiangluoConfig.getSafeZoneRadius();
    }

    private void setInvulnerable(Player player, boolean invulnerable) {
        player.setInvulnerable(invulnerable);
        if (invulnerable) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 200, 0, false, false));
        } else {
            player.removePotionEffect(PotionEffectType.INVISIBILITY);
        }
    }

    private void giveSafeZoneProtection(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 200, 4, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 4, false, false));
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getDamager() instanceof Player)) {
            return;
        }
        Player target = (Player)event.getEntity();
        Player attacker = (Player)event.getDamager();
        if (this.safeZonePlayers.containsKey(target.getUniqueId()) && this.safeZonePlayers.get(target.getUniqueId()).booleanValue()) {
            event.setCancelled(true);
            String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u5b89\u5168\u533a\u57df\u4fdd\u62a4", "\u00a7c\u76ee\u6807\u5728\u5b89\u5168\u533a\u57df\u5185\uff0c\u65e0\u6cd5\u653b\u51fb");
            attacker.sendMessage(message);
            return;
        }
        if (this.safeZonePlayers.containsKey(attacker.getUniqueId()) && this.safeZonePlayers.get(attacker.getUniqueId()).booleanValue()) {
            event.setCancelled(true);
            String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u5b89\u5168\u533a\u57df\u653b\u51fb", "\u00a7c\u4f60\u5728\u5b89\u5168\u533a\u57df\u5185\uff0c\u65e0\u6cd5\u653b\u51fb");
            attacker.sendMessage(message);
            return;
        }
        if (this.isRespawning.containsKey(attacker.getUniqueId()) && this.isRespawning.get(attacker.getUniqueId()).booleanValue()) {
            event.setCancelled(true);
            String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u590d\u6d3b\u5012\u8ba1\u65f6\u653b\u51fb", "\u00a7c\u590d\u6d3b\u5012\u8ba1\u65f6\u4e2d\uff0c\u65e0\u6cd5\u653b\u51fb");
            attacker.sendMessage(message);
        }
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Player player = (Player)event.getEntity();
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && this.playersWithTempElytra.contains(player.getUniqueId())) {
            if (player.isGliding()) {
                event.setCancelled(true);
                this.noFallDamagePlayers.add(player.getUniqueId());
            } else if (this.noFallDamagePlayers.contains(player.getUniqueId())) {
                event.setCancelled(false);
                this.noFallDamagePlayers.remove(player.getUniqueId());
            }
        }
        if (this.safeZonePlayers.containsKey(player.getUniqueId()) && this.safeZonePlayers.get(player.getUniqueId()).booleanValue()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (this.playersWithTempElytra.contains(playerId) && event.getFrom().getY() != event.getTo().getY() && player.isOnGround() && !player.isGliding()) {
            this.removeTemporaryElytra(player);
        }
        if (this.safeZonePlayers.containsKey(playerId) && this.safeZonePlayers.get(playerId).booleanValue()) {
            int safeRadius;
            Location safeZoneCenter = this.getSafeZoneLocation();
            double distance = event.getTo().distance(safeZoneCenter);
            if (distance > (double)(safeRadius = this.getSafeZoneRadius())) {
                this.safeZonePlayers.put(playerId, false);
                this.setInvulnerable(player, false);
                String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u79bb\u5f00\u5b89\u5168\u533a\u57df", "\u00a7c\u4f60\u5df2\u79bb\u5f00\u5b89\u5168\u533a\u57df");
                player.sendMessage(message);
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        this.respawn.cancelAutoRespawn(player);
        this.removePlayerTask(player);
        this.restoreReplacedChestplate(player);
        this.playersWithTempElytra.remove(playerId);
        this.noFallDamagePlayers.remove(playerId);
        this.isRespawning.remove(playerId);
        this.deathTime.remove(playerId);
        this.respawnLocations.remove(playerId);
        this.safeZonePlayers.remove(playerId);
        this.waitForManualRespawn.remove(playerId);
        this.setInvulnerable(player, false);
    }

    private Location getRandomSpawnLocation(Player player) {
        Location randomSpawn = this.jiangluoConfig.getRandomSpawnpoint();
        if (randomSpawn != null) {
            String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u590d\u6d3b\u6d88\u606f", "\u00a7a\u968f\u673a\u70b9\u590d\u6d3b");
            player.sendMessage(message);
            return randomSpawn.clone();
        }
        return jiangluoSpawn.getSafeRandomSpawn(player.getWorld(), player);
    }

    public void giveTemporaryElytra(final Player player) {
        boolean speedEffect;
        final UUID playerId = player.getUniqueId();
        if (this.playersWithTempElytra.contains(playerId) || this.replacedChestplates.containsKey(playerId)) {
            return;
        }
        String elytraName = this.jiangluoConfig.getConfigString("\u9798\u7fc5.\u540d\u79f0", "\u00a76\u964d\u843d\u4f1e");
        ItemStack elytra = new ItemStack(Material.ELYTRA, 1);
        ItemMeta meta = elytra.getItemMeta();
        meta.setDisplayName(elytraName);
        meta.setUnbreakable(this.jiangluoConfig.getConfig().getBoolean("\u9798\u7fc5.\u4e0d\u53ef\u7834\u574f", true));
        ArrayList<String> lore = new ArrayList<String>();
        lore.add("\u00a77\u843d\u5730\u6d88\u5931");
        lore.add("\u00a77\u65e0\u6389\u843d\u4f24\u5bb3");
        meta.setLore(lore);
        elytra.setItemMeta(meta);
        ItemStack chestplate = player.getInventory().getChestplate();
        this.replacedChestplates.put(playerId, chestplate == null || chestplate.getType() == Material.AIR ? null : chestplate.clone());
        player.getInventory().setChestplate(elytra);
        boolean slowFall = this.jiangluoConfig.getConfig().getBoolean("\u6548\u679c.\u7f13\u964d", true);
        if (slowFall) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, 200, 2, false, false));
        }
        if (speedEffect = this.jiangluoConfig.getConfig().getBoolean("\u6548\u679c.\u901f\u5ea6", true)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 0, false, false));
        }
        this.noFallDamagePlayers.add(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, new Runnable(){

            @Override
            public void run() {
                if (player.isOnline() && JiangluoPlayerListener.this.replacedChestplates.containsKey(playerId) && JiangluoPlayerListener.this.isTemporaryElytra(player.getInventory().getChestplate())) {
                    try {
                        player.setGliding(true);
                        JiangluoPlayerListener.this.playersWithTempElytra.add(playerId);
                        String message = JiangluoPlayerListener.this.jiangluoConfig.getConfigString("\u6d88\u606f.\u9798\u7fc5\u83b7\u5f97\u6d88\u606f", "\u00a7a\u83b7\u5f97\u964d\u843d\u4f1e");
                        player.sendMessage(message);
                        JiangluoPlayerListener.this.startElytraCheck(player);
                    }
                    catch (Exception e) {
                        JiangluoPlayerListener.this.restoreReplacedChestplate(player);
                        JiangluoPlayerListener.this.plugin.getLogger().warning("\u7ed9\u4e88\u9798\u7fc5\u51fa\u9519");
                    }
                }
            }
        }, 3L);
    }

    private void startElytraCheck(final Player player) {
        this.removePlayerTask(player);
        BukkitRunnable task = new BukkitRunnable(){
            int ticks = 0;
            int maxTicks = JiangluoPlayerListener.this.jiangluoConfig.getConfig().getInt("\u6027\u80fd.\u6700\u5927\u68c0\u67e5\u65f6\u95f4", 600);
            int checkInterval = JiangluoPlayerListener.this.jiangluoConfig.getConfig().getInt("\u6027\u80fd.\u68c0\u67e5\u95f4\u9694", 5);
            String elytraName = JiangluoPlayerListener.this.jiangluoConfig.getConfigString("\u9798\u7fc5.\u540d\u79f0", "\u00a76\u964d\u843d\u4f1e");

            public void run() {
                if (!player.isOnline()) {
                    JiangluoPlayerListener.this.removePlayerTask(player);
                    this.cancel();
                    return;
                }
                if (this.ticks % this.checkInterval == 0) {
                    ItemStack chestplate = player.getInventory().getChestplate();
                    boolean hasElytra = false;
                    if (chestplate != null && chestplate.getType() == Material.ELYTRA && chestplate.hasItemMeta() && chestplate.getItemMeta().hasDisplayName()) {
                        hasElytra = chestplate.getItemMeta().getDisplayName().equals(this.elytraName);
                    }
                    if (!hasElytra) {
                        JiangluoPlayerListener.this.removeTemporaryElytra(player);
                        this.cancel();
                        return;
                    }
                    if (player.isOnGround() && !player.isGliding()) {
                        JiangluoPlayerListener.this.removeTemporaryElytra(player);
                        this.cancel();
                        return;
                    }
                }
                if (this.ticks++ >= this.maxTicks) {
                    JiangluoPlayerListener.this.removeTemporaryElytra(player);
                    this.cancel();
                }
            }
        };
        this.playerTasks.put(player.getUniqueId(), task);
        task.runTaskTimer((Plugin)this.plugin, 0L, 1L);
    }

    private void removePlayerTask(Player player) {
        BukkitRunnable task = this.playerTasks.remove(player.getUniqueId());
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private void removeTemporaryElytra(Player player) {
        UUID playerId = player.getUniqueId();
        boolean active = this.playersWithTempElytra.contains(playerId) || this.replacedChestplates.containsKey(playerId);
        if (!active) {
            return;
        }
        this.removePlayerTask(player);
        this.restoreReplacedChestplate(player);
        this.playersWithTempElytra.remove(playerId);
        this.noFallDamagePlayers.remove(playerId);
        player.setGliding(false);
        String message = this.jiangluoConfig.getConfigString("\u6d88\u606f.\u9798\u7fc5\u79fb\u9664\u6d88\u606f", "\u00a7e\u964d\u843d\u4f1e\u6d88\u5931");
        player.sendMessage(message);
    }

    private boolean isTemporaryElytra(ItemStack item) {
        if (item == null || item.getType() != Material.ELYTRA || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (!meta.hasLore()) {
            return false;
        }
        return meta.getLore().contains("\u00a77\u843d\u5730\u6d88\u5931")
        && meta.getLore().contains("\u00a77\u65e0\u6389\u843d\u4f24\u5bb3");
    }

    private void restoreReplacedChestplate(Player player) {
        UUID playerId = player.getUniqueId();
        if (!this.replacedChestplates.containsKey(playerId)) {
            return;
        }
        ItemStack replacedChestplate = this.replacedChestplates.remove(playerId);
        ItemStack currentChestplate = player.getInventory().getChestplate();
        if (currentChestplate == null || currentChestplate.getType() == Material.AIR || this.isTemporaryElytra(currentChestplate)) {
            player.getInventory().setChestplate(replacedChestplate);
            return;
        }
        this.removeTemporaryElytraFromInventory(player);
        if (replacedChestplate != null) {
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(replacedChestplate);
            for (ItemStack item : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), item);
            }
        }
    }

    private void removeTemporaryElytraFromInventory(Player player) {
        ItemStack cursor = player.getItemOnCursor();
        if (this.isTemporaryElytra(cursor)) {
            player.setItemOnCursor(null);
            return;
        }
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; ++slot) {
            if (this.isTemporaryElytra(contents[slot])) {
                player.getInventory().setItem(slot, null);
                return;
            }
        }
    }

    private void restoreChestplateOnDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        UUID playerId = player.getUniqueId();
        if (!this.replacedChestplates.containsKey(playerId)) {
            return;
        }
        ItemStack replacedChestplate = this.replacedChestplates.remove(playerId);
        Iterator<ItemStack> drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            if (this.isTemporaryElytra(drops.next())) {
                drops.remove();
                break;
            }
        }
        if (event.getKeepInventory()) {
            ItemStack currentChestplate = player.getInventory().getChestplate();
            if (currentChestplate == null || currentChestplate.getType() == Material.AIR || this.isTemporaryElytra(currentChestplate)) {
                player.getInventory().setChestplate(replacedChestplate);
            } else {
                this.removeTemporaryElytraFromInventory(player);
                if (replacedChestplate != null) {
                    Map<Integer, ItemStack> overflow = player.getInventory().addItem(replacedChestplate);
                    for (ItemStack item : overflow.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), item);
                    }
                }
            }
        } else if (replacedChestplate != null) {
            event.getDrops().add(replacedChestplate);
        }
    }

    public void restoreAllTemporaryElytras() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID playerId = player.getUniqueId();
            if (this.playersWithTempElytra.contains(playerId) || this.replacedChestplates.containsKey(playerId)) {
                this.removePlayerTask(player);
                this.restoreReplacedChestplate(player);
                player.setGliding(false);
            }
        }
        this.playersWithTempElytra.clear();
        this.replacedChestplates.clear();
        this.noFallDamagePlayers.clear();
    }

    public void clearRespawnState(Player player) {
        UUID playerId = player.getUniqueId();
        this.isRespawning.remove(playerId);
        this.deathTime.remove(playerId);
        this.respawnLocations.remove(playerId);
        this.safeZonePlayers.remove(playerId);
        this.waitForManualRespawn.remove(playerId);
        this.setInvulnerable(player, false);
    }

    public void teleportOutOfSafeZone(Player player, Location destination) {
        UUID playerId = player.getUniqueId();
        this.safeZonePlayers.remove(playerId);
        this.setInvulnerable(player, false);
        player.teleport(destination);
    }
}
