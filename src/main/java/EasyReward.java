import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** EasyReward bootstrap. Feature logic deliberately lives in the manager, GUI and storage classes. */
public final class EasyReward extends JavaPlugin {
    private RewardStorage storage;
    private RewardManager rewardManager;
    private RewardGui rewardGui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new java.io.File(getDataFolder(), "rewards.yml").isFile())
            saveResource("rewards.yml", false);
        try {
            storage = new RewardStorage(this);
            if (!storage.init())
                throw new IllegalStateException("Could not initialise the configured database");
        } catch (RuntimeException exception) {
            getLogger().severe("EasyReward could not start: " + exception.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        rewardManager = new RewardManager(this, storage);
        rewardGui = new RewardGui(this, storage, rewardManager);
        RewardCommand command = new RewardCommand(this);
        PluginCommand reward = getCommand("reward");
        if (reward != null) {
            reward.setExecutor(command);
            reward.setTabCompleter(command);
        }
        Bukkit.getPluginManager().registerEvents(new RewardListener(this), this);
        RewardAPI.init(this, storage, rewardManager);
        getLogger()
                .info(
                        "EasyReward enabled using "
                                + getConfig().getString("storage.type", "sqlite")
                                + " storage.");
    }

    @Override
    public void onDisable() {
        if (storage != null) storage.close();
    }

    public RewardStorage getStorage() {
        return storage;
    }

    public RewardManager getRewardManager() {
        return rewardManager;
    }

    public RewardGui getRewardGui() {
        return rewardGui;
    }

    public void openMain(Player player) {
        rewardGui.openMain(player);
    }

    public void reloadRewards() {
        reloadConfig();
        rewardManager.reload();
    }
}
