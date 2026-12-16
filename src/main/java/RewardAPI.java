// src/main/java/RewardAPI.java
import org.bukkit.entity.Player;

import java.time.Duration;

public final class RewardAPI {

    private static EasyReward plugin;
    private static RewardStorage storage;
    private static RewardManager manager;

    private RewardAPI() {}

    static void init(EasyReward main, RewardStorage store, RewardManager rewardManager) {
        plugin = main;
        storage = store;
        manager = rewardManager;
    }

    public static int getCurrentStreak(Player player) {
        return manager == null ? 0 : manager.currentStreak(player.getUniqueId());
    }

    public static boolean canClaimDaily(Player player, int day) {
        return manager != null && manager.canClaimDaily(player.getUniqueId(), day);
    }

    public static void claimDaily(Player player, int day, Reward reward) {
        if (manager != null) manager.claimDaily(player, day, reward);
    }

    public static boolean canClaim(Player player, String rewardId, Reward reward) {
        return manager != null && manager.canClaimRank(player.getUniqueId(), rewardId, reward);
    }

    public static void claim(Player player, String rewardId, Reward reward) {
        if (manager != null) manager.claimRank(player, rewardId, reward);
    }

    public static void reset(Player player) {
        if (storage != null) storage.resetAll(player.getUniqueId());
    }

    public static void openMenu(Player player) {
        if (plugin != null) player.performCommand("reward");
    }

    public static void giveReward(Player player, String rewardId) {
        if (manager != null) manager.giveRankReward(player, rewardId);
    }

    public static Duration getDailyCooldownRemaining(Player player) {
        return manager == null
                ? Duration.ZERO
                : manager.getDailyCooldownRemaining(player.getUniqueId());
    }

    public static double getDailyCooldownDiscount(Player player) {
        return manager == null ? 0 : manager.getDailyCooldownDiscount(player.getUniqueId());
    }

    public static double getDailyDustBonus(Player player) {
        return manager == null ? 0 : manager.getDailyDustBonus(player.getUniqueId());
    }

    public static int getRewardDust(Player player, int day) {
        return manager == null ? 0 : manager.getRewardDust(day);
    }

    public static int getRewardDustExtra(Player player, int day) {
        return manager == null ? 0 : manager.getRewardDustExtra(player.getUniqueId(), day);
    }

    public static int getRewardDustTotal(Player player, int day) {
        return manager == null ? 0 : manager.getRewardDustTotal(player.getUniqueId(), day);
    }

    public static Duration getRankCooldownRemaining(Player player, String rewardId, Reward reward) {
        return manager == null
                ? Duration.ZERO
                : manager.getRankCooldownRemaining(player.getUniqueId(), rewardId, reward);
    }
}
