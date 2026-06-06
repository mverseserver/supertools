package id.dejed.supertools;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class CommandHandler implements CommandExecutor {

    private final SuperTools plugin;

    public CommandHandler(SuperTools plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "give" -> {
                if (!sender.hasPermission("supertools.give")) {
                    sender.sendMessage(color("&cKamu tidak punya izin!"));
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(color("&cUsage: /st give <player> <pickaxe|shovel|hoe>"));
                    return true;
                }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(color("&cPlayer &e" + args[1] + " &ctidak ditemukan!"));
                    return true;
                }
                String type = args[2].toLowerCase();
                if (!type.equals(ToolManager.TYPE_PICKAXE) && !type.equals(ToolManager.TYPE_SHOVEL) && !type.equals(ToolManager.TYPE_HOE)) {
                    sender.sendMessage(color("&cTipe tidak valid! Gunakan: pickaxe, shovel, hoe"));
                    return true;
                }
                ItemStack tool = plugin.getToolManager().createTool(type);
                target.getInventory().addItem(tool);
                sender.sendMessage(color("&aSuccessfully gave &e" + type + " &ato &b" + target.getName()));
                target.sendMessage(color("&aKamu mendapat &eSuper " + capitalize(type) + "&a!"));
            }
            case "reload" -> {
                if (!sender.hasPermission("supertools.reload")) {
                    sender.sendMessage(color("&cKamu tidak punya izin!"));
                    return true;
                }
                plugin.reload();
                sender.sendMessage(color("&aSuperTools config reloaded!"));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(color("&8&m-----&r &bSuperTools &8&m-----"));
        sender.sendMessage(color("&e/st give <player> <pickaxe|shovel|hoe> &7- Give a super tool"));
        sender.sendMessage(color("&e/st reload &7- Reload config"));
        sender.sendMessage(color("&8&m---------------------"));
    }

    private net.kyori.adventure.text.Component color(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }
}
