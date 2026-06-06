package id.dejed.supertools;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

public class TimerTask extends BukkitRunnable {

    private final SuperTools plugin;

    public TimerTask(SuperTools plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        ToolManager tm = plugin.getToolManager();

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            // Check all inventory slots
            for (ItemStack item : player.getInventory().getContents()) {
                if (item == null) continue;
                if (!tm.isSuperTool(item)) continue;

                if (tm.isExpired(item)) {
                    // Get display name before removing
                    String name = "Super Tool";
                    if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                        name = LegacyComponentSerializer.legacyAmpersand()
                                .serialize(item.getItemMeta().displayName());
                    }

                    // Remove item
                    if (plugin.getConfig().getBoolean("delete-on-expire", true)) {
                        player.getInventory().remove(item);
                    }

                    // Notify player
                    String msg = plugin.getConfig().getString("expire-message",
                            "&cAlat &e{name} &ckamu sudah kedaluwarsa!");
                    msg = msg.replace("{name}", name);
                    player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(msg));
                } else {
                    // Update lore timer (only in main hand + offhand for performance)
                    // We update all slots but only refresh the display
                    tm.updateLore(item);
                }
            }
        }
    }
}
