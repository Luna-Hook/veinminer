package com.veinminer;

import com.veinminer.listener.VeinMineListener;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class VeinMinerPlugin extends JavaPlugin {

    private static VeinMinerPlugin instance;
    private VeinMineListener listener;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        this.listener = new VeinMineListener(this);
        getServer().getPluginManager().registerEvents(listener, this);
        getLogger().info("VeinMiner v" + getPluginMeta().getVersion() + " enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("VeinMiner disabled!");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("veinminer")) return false;
        if (!sender.hasPermission("veinminer.admin")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
            sender.sendMessage("§6VeinMiner §8» §cUsage: /veinminer reload");
            return true;
        }
        listener.loadConfig();
        sender.sendMessage("§6VeinMiner §8» §aConfiguration reloaded!");
        return true;
    }

    public static VeinMinerPlugin getInstance() {
        return instance;
    }
}
