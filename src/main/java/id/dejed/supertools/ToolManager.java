package id.dejed.supertools;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public class ToolManager {

    private final SuperTools plugin;

    public static final NamespacedKey KEY_TYPE = new NamespacedKey("supertools", "tool_type");
    public static final NamespacedKey KEY_EXPIRE = new NamespacedKey("supertools", "expire_time");

    // tool types
    public static final String TYPE_PICKAXE = "pickaxe";
    public static final String TYPE_SHOVEL = "shovel";
    public static final String TYPE_HOE = "hoe";

    public ToolManager(SuperTools plugin) {
        this.plugin = plugin;
    }

    public ItemStack createTool(String type) {
        FileConfiguration cfg = plugin.getConfig();
        String path = type + ".";

        Material mat = Material.valueOf(cfg.getString(path + "material", "DIAMOND_PICKAXE"));
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();

        // Name
        String rawName = cfg.getString(path + "name", "&fSuper Tool");
        meta.displayName(legacyToComponent(rawName));

        // Duration from config (seconds)
        long duration = cfg.getLong("tool-duration", 172800);
        long expireAt = System.currentTimeMillis() + (duration * 1000L);

        // Lore with time
        List<String> loreConfig = cfg.getStringList(path + "lore");
        List<Component> lore = new ArrayList<>();
        for (String line : loreConfig) {
            String replaced = line.replace("{time}", formatTime(duration));
            lore.add(legacyToComponent(replaced));
        }
        meta.lore(lore);

        // Unbreakable
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);

        // Silent enchant glow
        meta.addEnchant(Enchantment.EFFICIENCY, 5, true);

        // NBT
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(KEY_TYPE, PersistentDataType.STRING, type);
        pdc.set(KEY_EXPIRE, PersistentDataType.LONG, expireAt);

        item.setItemMeta(meta);
        return item;
    }

    // Update lore only — does NOT change NBT expire time, does NOT replace item
    public void updateLore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        if (!pdc.has(KEY_TYPE, PersistentDataType.STRING)) return;
        if (!pdc.has(KEY_EXPIRE, PersistentDataType.LONG)) return;

        String type = pdc.get(KEY_TYPE, PersistentDataType.STRING);
        long expireAt = pdc.get(KEY_EXPIRE, PersistentDataType.LONG);
        long remaining = (expireAt - System.currentTimeMillis()) / 1000L;
        if (remaining < 0) remaining = 0;

        FileConfiguration cfg = plugin.getConfig();
        String path = type + ".";
        List<String> loreConfig = cfg.getStringList(path + "lore");
        List<Component> lore = new ArrayList<>();
        for (String line : loreConfig) {
            String replaced = line.replace("{time}", formatTime(remaining));
            lore.add(legacyToComponent(replaced));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    public boolean isSuperTool(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(KEY_TYPE, PersistentDataType.STRING);
    }

    public String getToolType(ItemStack item) {
        if (!isSuperTool(item)) return null;
        return item.getItemMeta().getPersistentDataContainer()
                .get(KEY_TYPE, PersistentDataType.STRING);
    }

    public boolean isExpired(ItemStack item) {
        if (!isSuperTool(item)) return false;
        Long expireAt = item.getItemMeta().getPersistentDataContainer()
                .get(KEY_EXPIRE, PersistentDataType.LONG);
        if (expireAt == null) return true;
        return System.currentTimeMillis() >= expireAt;
    }

    public long getRemainingSeconds(ItemStack item) {
        if (!isSuperTool(item)) return 0;
        Long expireAt = item.getItemMeta().getPersistentDataContainer()
                .get(KEY_EXPIRE, PersistentDataType.LONG);
        if (expireAt == null) return 0;
        long remaining = (expireAt - System.currentTimeMillis()) / 1000L;
        return Math.max(0, remaining);
    }

    public static String formatTime(long totalSeconds) {
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (days > 0) {
            return days + "d " + hours + "h " + minutes + "m " + seconds + "s";
        } else if (hours > 0) {
            return hours + "h " + minutes + "m " + seconds + "s";
        } else if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        } else {
            return seconds + "s";
        }
    }

    private Component legacyToComponent(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }
}
