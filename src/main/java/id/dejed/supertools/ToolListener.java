package id.dejed.supertools;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class ToolListener implements Listener {

    private final SuperTools plugin;
    // Prevent recursive calls when we break blocks programmatically
    private final Set<Location> processing = new HashSet<>();

    public ToolListener(SuperTools plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        ToolManager tm = plugin.getToolManager();

        if (!tm.isSuperTool(item)) return;
        if (tm.isExpired(item)) return;
        if (!player.hasPermission("supertools.use")) return;

        // Prevent recursive trigger
        if (processing.contains(event.getBlock().getLocation())) return;

        String type = tm.getToolType(item);
        Block center = event.getBlock();

        if (ToolManager.TYPE_PICKAXE.equals(type)) {
            handle3x3Break(event, player, center, item, true);
        } else if (ToolManager.TYPE_SHOVEL.equals(type)) {
            handle3x3Break(event, player, center, item, false);
        } else if (ToolManager.TYPE_HOE.equals(type)) {
            handleAutoCrops(event, player, center);
        }
    }

    private void handle3x3Break(BlockBreakEvent event, Player player, Block center, ItemStack tool, boolean isPickaxe) {
        // Determine the face the player is looking at
        BlockFace face = getPlayerFacingFace(player);

        List<Block> toBreak = get3x3Blocks(center, face);

        // Cancel original event — we'll handle drops ourselves
        // Actually we let original stand, just break the surrounding ones
        for (Block block : toBreak) {
            if (block.equals(center)) continue;
            if (block.getType().isAir()) continue;
            if (processing.contains(block.getLocation())) continue;

            // Check if tool is right type for block
            if (isPickaxe && !isPickaxeBlock(block.getType())) continue;
            if (!isPickaxe && !isShovelBlock(block.getType())) continue;

            processing.add(block.getLocation());
            try {
                BlockBreakEvent fakeEvent = new BlockBreakEvent(block, player);
                plugin.getServer().getPluginManager().callEvent(fakeEvent);
                if (!fakeEvent.isCancelled()) {
                    block.breakNaturally(tool);
                    // give exp
                    if (fakeEvent.getExpToDrop() > 0) {
                        block.getWorld().spawn(block.getLocation(), org.bukkit.entity.ExperienceOrb.class)
                                .setExperience(fakeEvent.getExpToDrop());
                    }
                }
            } finally {
                processing.remove(block.getLocation());
            }
        }
    }

    private void handleAutoCrops(BlockBreakEvent event, Player player, Block center) {
        FileConfiguration cfg = plugin.getConfig();
        int radius = cfg.getInt("crops-radius", 2);
        Map<String, String> cropsMap = new HashMap<>();

        // Load crops map from config
        if (cfg.isConfigurationSection("crops")) {
            for (String key : cfg.getConfigurationSection("crops").getKeys(false)) {
                cropsMap.put(key, cfg.getString("crops." + key));
            }
        }

        // Check if center block is a crop
        if (!isCropBlock(center.getType(), cropsMap)) return;

        // Collect all crops in radius
        List<Block> crops = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                Block relative = center.getRelative(x, 0, z);
                if (isCropBlock(relative.getType(), cropsMap)) {
                    crops.add(relative);
                }
            }
        }

        // Break crops and replant
        for (Block crop : crops) {
            if (processing.contains(crop.getLocation())) continue;

            Material cropType = crop.getType();
            String seedMatStr = cropsMap.get(cropType.name());
            if (seedMatStr == null) continue;
            Material seedMat;
            try {
                seedMat = Material.valueOf(seedMatStr);
            } catch (IllegalArgumentException e) {
                continue;
            }

            // Only break fully grown crops
            if (crop.getBlockData() instanceof Ageable ageable) {
                if (ageable.getAge() < ageable.getMaximumAge()) continue;
            } else {
                continue;
            }

            processing.add(crop.getLocation());
            try {
                if (!crop.equals(center)) {
                    BlockBreakEvent fakeEvent = new BlockBreakEvent(crop, player);
                    plugin.getServer().getPluginManager().callEvent(fakeEvent);
                    if (fakeEvent.isCancelled()) {
                        processing.remove(crop.getLocation());
                        continue;
                    }
                }

                Location cropLoc = crop.getLocation().clone();
                // Drop items
                crop.breakNaturally(player.getInventory().getItemInMainHand());

                // Replant after 1 tick
                final Material finalSeedMat = seedMat;
                final Material finalCropType = cropType;
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    Block replantBlock = cropLoc.getBlock();
                    // Check farmland still there
                    Block farmland = replantBlock.getRelative(BlockFace.DOWN);
                    if (farmland.getType() == Material.FARMLAND || farmland.getType() == Material.SOUL_SAND) {
                        replantBlock.setType(finalCropType);
                        // Reset age to 0
                        if (replantBlock.getBlockData() instanceof Ageable ageable2) {
                            ageable2.setAge(0);
                            replantBlock.setBlockData(ageable2);
                        }
                    }
                    processing.remove(cropLoc);
                }, 1L);

            } catch (Exception e) {
                processing.remove(crop.getLocation());
            }
        }
    }

    private List<Block> get3x3Blocks(Block center, BlockFace face) {
        List<Block> blocks = new ArrayList<>();
        // Based on the face player is looking at, determine the 3x3 plane
        switch (face) {
            case NORTH, SOUTH -> {
                for (int x = -1; x <= 1; x++) {
                    for (int y = -1; y <= 1; y++) {
                        blocks.add(center.getRelative(x, y, 0));
                    }
                }
            }
            case EAST, WEST -> {
                for (int z = -1; z <= 1; z++) {
                    for (int y = -1; y <= 1; y++) {
                        blocks.add(center.getRelative(0, y, z));
                    }
                }
            }
            case UP, DOWN -> {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        blocks.add(center.getRelative(x, 0, z));
                    }
                }
            }
            default -> {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        blocks.add(center.getRelative(x, 0, z));
                    }
                }
            }
        }
        return blocks;
    }

    private BlockFace getPlayerFacingFace(Player player) {
        float pitch = player.getLocation().getPitch();
        float yaw = player.getLocation().getYaw();

        // Looking up/down
        if (pitch < -45) return BlockFace.UP;
        if (pitch > 45) return BlockFace.DOWN;

        // Normalize yaw
        yaw = ((yaw % 360) + 360) % 360;
        if (yaw >= 315 || yaw < 45) return BlockFace.SOUTH;
        if (yaw < 135) return BlockFace.WEST;
        if (yaw < 225) return BlockFace.NORTH;
        return BlockFace.EAST;
    }

    private boolean isPickaxeBlock(Material mat) {
        String name = mat.name();
        return name.contains("STONE") || name.contains("ORE") || name.contains("ROCK")
                || name.contains("DEEPSLATE") || name.contains("GRANITE") || name.contains("DIORITE")
                || name.contains("ANDESITE") || name.contains("COBBLESTONE") || name.contains("BASALT")
                || name.contains("NETHERRACK") || name.contains("BLACKSTONE") || name.contains("BRICK")
                || name.contains("SANDSTONE") || name.contains("QUARTZ") || name.contains("TERRACOTTA")
                || name.contains("CONCRETE") || name.contains("METAL") || name.contains("IRON")
                || name.contains("GOLD") || name.contains("COPPER") || name.contains("OBSIDIAN")
                || name.contains("END_STONE") || mat == Material.COAL_BLOCK || mat == Material.DIAMOND_BLOCK
                || mat == Material.EMERALD_BLOCK || mat == Material.LAPIS_BLOCK || mat == Material.REDSTONE_BLOCK
                || mat == Material.GLOWSTONE;
    }

    private boolean isShovelBlock(Material mat) {
        return mat == Material.DIRT || mat == Material.GRASS_BLOCK || mat == Material.GRAVEL
                || mat == Material.SAND || mat == Material.RED_SAND || mat == Material.SOUL_SAND
                || mat == Material.SOUL_SOIL || mat == Material.CLAY || mat == Material.MUD
                || mat == Material.MUDDY_MANGROVE_ROOTS || mat == Material.COARSE_DIRT
                || mat == Material.ROOTED_DIRT || mat == Material.FARMLAND || mat == Material.MYCELIUM
                || mat == Material.PODZOL || mat == Material.SNOW || mat == Material.SNOW_BLOCK
                || mat == Material.POWDER_SNOW;
    }

    private boolean isCropBlock(Material mat, Map<String, String> cropsMap) {
        return cropsMap.containsKey(mat.name());
    }
}
