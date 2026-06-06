package id.dejed.supertools;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class SuperTools extends JavaPlugin {

    private static SuperTools instance;
    private ToolManager toolManager;
    private TimerTask timerTask;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        toolManager = new ToolManager(this);

        // Start timer countdown task (runs every second)
        timerTask = new TimerTask(this);
        timerTask.runTaskTimer(this, 20L, 20L);

        getCommand("supertools").setExecutor(new CommandHandler(this));

        getServer().getPluginManager().registerEvents(new ToolListener(this), this);

        getLogger().info("SuperTools enabled! by DejedGanteng");
    }

    @Override
    public void onDisable() {
        if (timerTask != null) timerTask.cancel();
        getLogger().info("SuperTools disabled.");
    }

    public static SuperTools getInstance() {
        return instance;
    }

    public ToolManager getToolManager() {
        return toolManager;
    }

    public void reload() {
        reloadConfig();
        toolManager = new ToolManager(this);
    }
}
