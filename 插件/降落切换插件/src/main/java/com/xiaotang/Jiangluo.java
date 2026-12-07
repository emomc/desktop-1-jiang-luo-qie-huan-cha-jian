/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.event.Listener
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.java.JavaPlugin
 */
package com.xiaotang;

import com.xiaotang.commands.JiangluoCommand;
import com.xiaotang.listeners.JiangluoPlayerListener;
import com.xiaotang.utils.Respawn;
import com.xiaotang.utils.jiangluoConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public class Jiangluo
extends JavaPlugin {
    private static Jiangluo instance;
    private jiangluoConfig jiangluoConfig;
    private Respawn respawn;
    private JiangluoPlayerListener jiangluoPlayerListener;

    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();
        this.jiangluoConfig = new jiangluoConfig(this);
        this.respawn = new Respawn(this, this.jiangluoConfig);
        this.jiangluoPlayerListener = new JiangluoPlayerListener(this);
        this.getCommand("jiangluo").setExecutor((CommandExecutor)new JiangluoCommand(this));
        this.getServer().getPluginManager().registerEvents((Listener)this.jiangluoPlayerListener, (Plugin)this);
        this.getLogger().info("\u00a7a[Jiangluo] \u63d2\u4ef6\u5df2\u542f\u7528");
        this.getLogger().info("\u00a7a[Jiangluo] \u91cd\u751f\u70b9: " + this.jiangluoConfig.getSpawnpoints().size());
    }

    public void onDisable() {
        if (this.jiangluoPlayerListener != null) {
            this.jiangluoPlayerListener.restoreAllTemporaryElytras();
        }
        this.jiangluoConfig.saveSpawnpoints();
        this.respawn.getRespawnTasks().values().forEach(task -> {
            if (task != null && !task.isCancelled()) {
                task.cancel();
            }
        });
        this.getLogger().info("\u00a7c[Jiangluo] \u63d2\u4ef6\u5df2\u7981\u7528");
    }

    public static Jiangluo getInstance() {
        return instance;
    }

    public jiangluoConfig getConfigManager() {
        return this.jiangluoConfig;
    }

    public Respawn getRespawnManager() {
        return this.respawn;
    }

    public JiangluoPlayerListener getListenerManager() {
        return this.jiangluoPlayerListener;
    }
}
