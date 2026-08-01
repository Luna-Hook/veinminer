package com.veinminer.listener;

import com.veinminer.VeinMinerPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class VeinMineListener implements Listener {

    private static final int[][] DIRECTIONS = {
            {0, 0, 1}, {0, 0, -1},
            {0, 1, 0}, {0, -1, 0},
            {1, 0, 0}, {-1, 0, 0}
    };

    private final VeinMinerPlugin plugin;
    private final Set<UUID> activePlayers = new HashSet<>();
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private boolean enabled;
    private int maxBlocks;
    private boolean requireSneaking;
    private boolean requireSurvival;
    private boolean hungerEnabled;
    private double costPerBlock;
    private double minHunger;
    private boolean extraDurability;
    private boolean soundsEnabled;
    private String activateSound;
    private double activateVolume;
    private double activatePitch;
    private String veinmineSound;
    private double veinmineVolume;
    private double veinminePitch;
    private String failSound;
    private double failVolume;
    private double failPitch;
    private String completeSound;
    private double completeVolume;
    private double completePitch;
    private boolean particlesEnabled;
    private String particleType;
    private int particleCount;
    private double particleOffsetX;
    private double particleOffsetY;
    private double particleOffsetZ;
    private double particleSpeed;
    private boolean actionBar;
    private String actionBarFormat;
    private String noHungerMsg;
    private String noToolMsg;
    private String alreadyActiveMsg;
    private String consoleLog;
    private boolean allBlocks;
    private Set<Material> blockWhitelist;
    private Map<Material, String> toolRequirements;
    private boolean allWorlds;
    private List<String> worldBlacklist;
    private List<String> worldWhitelist;

    public VeinMineListener(VeinMinerPlugin plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    public void loadConfig() {
        plugin.reloadConfig();
        var config = plugin.getConfig();

        this.enabled = config.getBoolean("enabled", true);
        this.maxBlocks = Math.clamp(config.getInt("max-blocks", 64), 1, 1024);

        var activation = config.getConfigurationSection("activation");
        if (activation != null) {
            this.requireSneaking = activation.getBoolean("require-sneaking", true);
            this.requireSurvival = activation.getBoolean("require-survival", false);
        }

        var hunger = config.getConfigurationSection("hunger");
        if (hunger != null) {
            this.hungerEnabled = hunger.getBoolean("enabled", true);
            this.costPerBlock = hunger.getDouble("cost-per-block", 0.01);
            this.minHunger = hunger.getDouble("min-hunger", 3.0);
        }

        var durability = config.getConfigurationSection("durability");
        if (durability != null) {
            this.extraDurability = durability.getBoolean("extra-durability", false);
        }

        var sounds = config.getConfigurationSection("sounds");
        if (sounds != null) {
            this.soundsEnabled = sounds.getBoolean("enabled", true);
            var act = sounds.getConfigurationSection("activate");
            if (act != null) {
                this.activateSound = act.getString("sound", "minecraft:block.stone.break");
                this.activateVolume = act.getDouble("volume", 1.0);
                this.activatePitch = act.getDouble("pitch", 1.0);
            }
            var vn = sounds.getConfigurationSection("veinmine");
            if (vn != null) {
                this.veinmineSound = vn.getString("sound", "minecraft:block.stone.break");
                this.veinmineVolume = vn.getDouble("volume", 0.5);
                this.veinminePitch = vn.getDouble("pitch", 0.8);
            }
            var fail = sounds.getConfigurationSection("fail");
            if (fail != null) {
                this.failSound = fail.getString("sound", "minecraft:block.note_block.bass");
                this.failVolume = fail.getDouble("volume", 0.5);
                this.failPitch = fail.getDouble("pitch", 1.2);
            }
            var complete = sounds.getConfigurationSection("complete");
            if (complete != null) {
                this.completeSound = complete.getString("sound", "minecraft:block.stone.break");
                this.completeVolume = complete.getDouble("volume", 0.6);
                this.completePitch = complete.getDouble("pitch", 1.2);
            }
        }

        var particles = config.getConfigurationSection("particles");
        if (particles != null) {
            this.particlesEnabled = particles.getBoolean("enabled", true);
            this.particleType = particles.getString("type", "BLOCK_CRACK");
            this.particleCount = particles.getInt("count", 8);
            this.particleOffsetX = particles.getDouble("offset-x", 0.3);
            this.particleOffsetY = particles.getDouble("offset-y", 0.3);
            this.particleOffsetZ = particles.getDouble("offset-z", 0.3);
            this.particleSpeed = particles.getDouble("speed", 0.1);
        }

        var messages = config.getConfigurationSection("messages");
        if (messages != null) {
            this.actionBar = messages.getBoolean("action-bar", true);
            this.actionBarFormat = messages.getString("action-bar-format", "&#55ff55⛏ &#aaffaaVeinmined &#ffff55{count} &#55ff55{block}&#aaffaa(s)");
            this.noHungerMsg = messages.getString("no-hunger", "&#ff5555✘ You are too exhausted to veinmine!");
            this.noToolMsg = messages.getString("no-tool", "&#ff5555✘ Your {block} requires a better tool!");
            this.alreadyActiveMsg = messages.getString("already-active", "&#ff5555✘ You are already veinmining!");
            this.consoleLog = messages.getString("console-log", "{player} veinmined {total} {block}(s)");
        }

        var blocks = config.getConfigurationSection("blocks");
        if (blocks != null) {
            this.allBlocks = blocks.getBoolean("all", false);
            List<String> blockNames = blocks.getStringList("list");
            this.blockWhitelist = new HashSet<>();
            for (String name : blockNames) {
                try {
                    Material mat = Material.valueOf(name.toUpperCase(Locale.ROOT));
                    blockWhitelist.add(mat);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid block material in config: " + name);
                }
            }
        }

        var toolReqs = config.getConfigurationSection("tool-requirements");
        this.toolRequirements = new HashMap<>();
        if (toolReqs != null) {
            for (String key : toolReqs.getKeys(false)) {
                try {
                    Material mat = Material.valueOf(key.toUpperCase(Locale.ROOT));
                    String req = toolReqs.getString(key, "").toUpperCase(Locale.ROOT);
                    if (!req.isEmpty()) {
                        toolRequirements.put(mat, req);
                    }
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid material in tool-requirements: " + key);
                }
            }
        }

        var worlds = config.getConfigurationSection("worlds");
        if (worlds != null) {
            this.allWorlds = worlds.getBoolean("all-worlds", true);
            this.worldBlacklist = worlds.getStringList("blacklist");
            this.worldWhitelist = worlds.getStringList("whitelist");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!enabled) return;

        Player player = event.getPlayer();
        Block block = event.getBlock();
        World world = block.getWorld();

        if (!isWorldAllowed(world)) return;
        if (!isBlockVeinminable(block.getType())) return;
        if (activePlayers.contains(player.getUniqueId())) return;

        if (requireSurvival && player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
            return;
        }

        if (requireSneaking && !player.isSneaking()) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        boolean isCreative = player.getGameMode() == GameMode.CREATIVE;

        if (!isCreative && !hasRequiredTool(block, tool)) {
            String msg = noToolMsg.replace("{block}", formatBlockName(block.getType()));
            player.sendActionBar(toComponent(msg));
            playSound(player, block.getLocation(), failSound, failVolume, failPitch);
            return;
        }

        List<Block> connected = findConnectedBlocks(block, maxBlocks - 1);

        if (connected.isEmpty()) return;

        if (!isCreative && hungerEnabled && costPerBlock > 0 && player.getFoodLevel() <= minHunger) {
            player.sendActionBar(toComponent(noHungerMsg));
            playSound(player, block.getLocation(), failSound, failVolume, failPitch);
            return;
        }

        activePlayers.add(player.getUniqueId());

        try {
            event.setCancelled(true);

            processVeinMine(player, block, connected, tool, isCreative);
        } catch (Exception e) {
            plugin.getLogger().severe("Error during veinmine: " + e.getMessage());
            e.printStackTrace();
        } finally {
            activePlayers.remove(player.getUniqueId());
        }
    }

    private void processVeinMine(Player player, Block originalBlock, List<Block> connectedBlocks, ItemStack tool, boolean isCreative) {
        World world = originalBlock.getWorld();
        Location dropLocation = originalBlock.getLocation().add(0.5, 0.5, 0.5);
        int totalBlocks = connectedBlocks.size() + 1;

        originalBlock.breakNaturally(tool);

        if (!isCreative && tool.getType() != Material.AIR) {
            tool.damage(1, player);
        }

        for (Block block : connectedBlocks) {
            Collection<ItemStack> drops = getDrops(block, tool, player);
            block.setType(Material.AIR);

            for (ItemStack drop : drops) {
                world.dropItemNaturally(dropLocation, drop);
            }

            if (!isCreative && extraDurability && tool.getType() != Material.AIR) {
                tool.damage(1, player);
            }

            spawnBreakParticles(player, block);
            playSound(player, block.getLocation(), veinmineSound, veinmineVolume, veinminePitch);
        }

        if (!isCreative && hungerEnabled && costPerBlock > 0) {
            double totalCost = connectedBlocks.size() * costPerBlock;
            consumeFood(player, totalCost);
        }

        playSound(player, originalBlock.getLocation(), activateSound, activateVolume, activatePitch);

        spawnBreakParticles(player, originalBlock);

        if (totalBlocks > 1) {
            String blockName = formatBlockName(originalBlock.getType());
            String message = actionBarFormat
                    .replace("{count}", String.valueOf(connectedBlocks.size()))
                    .replace("{total}", String.valueOf(totalBlocks))
                    .replace("{block}", blockName)
                    .replace("{player}", player.getName());
            if (actionBar) {
                player.sendActionBar(toComponent(message));
            }

            if (consoleLog != null && !consoleLog.isEmpty()) {
                String log = consoleLog
                        .replace("{player}", player.getName())
                        .replace("{count}", String.valueOf(connectedBlocks.size()))
                        .replace("{total}", String.valueOf(totalBlocks))
                        .replace("{block}", blockName);
                plugin.getLogger().info(log);
            }
        }

        if (connectedBlocks.size() >= maxBlocks - 1) {
            playSound(player, player.getLocation(), completeSound, completeVolume, completePitch);
        }
    }

    private List<Block> findConnectedBlocks(Block start, int max) {
        Material targetType = start.getType();
        List<Block> result = new ArrayList<>();
        Set<Block> visited = new HashSet<>();
        Queue<Block> queue = new LinkedList<>();

        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && result.size() < max) {
            Block current = queue.poll();

            for (int[] dir : DIRECTIONS) {
                if (result.size() >= max) break;
                Block neighbor = current.getRelative(dir[0], dir[1], dir[2]);

                if (visited.contains(neighbor)) continue;
                if (neighbor.getType() != targetType) continue;
                if (!isBlockVeinminable(targetType)) continue;

                visited.add(neighbor);
                queue.add(neighbor);
                result.add(neighbor);
            }
        }

        Collections.shuffle(result, ThreadLocalRandom.current());

        if (result.size() > max) {
            result = result.subList(0, max);
        }

        return result;
    }

    @SuppressWarnings("UnstableApiUsage")
    private Collection<ItemStack> getDrops(Block block, ItemStack tool, Player player) {
        try {
            return block.getDrops(tool, player);
        } catch (Exception e) {
            try {
                return block.getDrops(tool);
            } catch (Exception e2) {
                return new ArrayList<>();
            }
        }
    }

    private boolean hasRequiredTool(Block block, ItemStack tool) {
        Material type = block.getType();
        String requirement = toolRequirements.get(type);

        if (requirement == null) {
            return canToolMineBlock(block, tool);
        }

        return switch (requirement) {
            case "ANY" -> true;
            case "HAND" -> tool == null || tool.getType() == Material.AIR;
            default -> {
                String toolCategory = resolveToolCategory(tool);
                yield requirement.equals(toolCategory) && canToolMineBlock(block, tool);
            }
        };
    }

    private String resolveToolCategory(ItemStack tool) {
        if (tool == null || tool.getType() == Material.AIR) return "HAND";
        String name = tool.getType().name();
        if (name.contains("PICKAXE")) return "PICKAXE";
        if (name.contains("AXE")) return "AXE";
        if (name.contains("SHOVEL")) return "SHOVEL";
        if (name.contains("HOE")) return "HOE";
        if (name.contains("SWORD")) return "SWORD";
        return "HAND";
    }

    private boolean canToolMineBlock(Block block, ItemStack tool) {
        if (tool == null || tool.getType() == Material.AIR) return false;
        Collection<ItemStack> drops = block.getDrops(tool);
        return drops != null && !drops.isEmpty();
    }

    private void consumeFood(Player player, double cost) {
        float saturation = player.getSaturation();
        int foodLevel = player.getFoodLevel();

        if (saturation >= cost) {
            player.setSaturation((float) (saturation - cost));
            return;
        }

        double remaining = cost - saturation;
        player.setSaturation(0);

        double newFood = Math.max(minHunger, foodLevel - remaining);
        player.setFoodLevel((int) newFood);
    }

    private void playSound(Player player, Location location, String soundStr, double volume, double pitch) {
        if (!soundsEnabled || soundStr == null || soundStr.isEmpty()) return;
        try {
            Sound sound = Sound.valueOf(soundStr.toUpperCase(Locale.ROOT).replace(":", "_").replace(".", "_"));
            player.playSound(location, sound, (float) volume, (float) pitch);
        } catch (IllegalArgumentException e) {
            try {
                var soundKey = org.bukkit.NamespacedKey.fromString(soundStr.replace("minecraft:", ""));
                if (soundKey != null) {
                    var registry = org.bukkit.Registry.SOUNDS.get(soundKey);
                    if (registry != null) {
                        player.playSound(location, registry, (float) volume, (float) pitch);
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    @SuppressWarnings("unchecked")
    private void spawnBreakParticles(Player player, Block block) {
        if (!particlesEnabled) return;
        try {
            Particle particle = Particle.valueOf(particleType.toUpperCase(Locale.ROOT));
            Location loc = block.getLocation().add(0.5, 0.5, 0.5);

            player.spawnParticle(particle, loc, particleCount, particleOffsetX, particleOffsetY, particleOffsetZ, particleSpeed);
        } catch (Exception ignored) {}
    }

    private boolean isBlockVeinminable(Material material) {
        if (allBlocks) return true;
        return blockWhitelist.contains(material);
    }

    private boolean isWorldAllowed(World world) {
        if (allWorlds) {
            return !worldBlacklist.contains(world.getName());
        } else {
            return worldWhitelist.contains(world.getName());
        }
    }

    private String formatBlockName(Material material) {
        String name = material.name().toLowerCase(Locale.ROOT).replace("_", " ");
        StringBuilder sb = new StringBuilder();
        boolean nextUpper = true;
        for (char c : name.toCharArray()) {
            if (c == ' ') {
                nextUpper = true;
                sb.append(c);
            } else if (nextUpper) {
                sb.append(Character.toUpperCase(c));
                nextUpper = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private Component toComponent(String miniMessageString) {
        if (miniMessageString == null || miniMessageString.isEmpty()) return Component.empty();
        String converted = miniMessageString.replaceAll("&#([0-9a-fA-F]{6})", "<#$1>");
        return miniMessage.deserialize(converted);
    }
}
