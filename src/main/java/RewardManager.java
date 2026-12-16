import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public final class RewardManager {

    private final EasyReward plugin;
    private final RewardStorage storage;
    private YamlConfiguration rewardsCfg;
    private final File rewardsFile;

    public RewardManager(EasyReward plugin, RewardStorage storage) {
        this.plugin = plugin;
        this.storage = storage;
        this.rewardsFile = new File(plugin.getDataFolder(), "rewards.yml");
        reload();
    }

    public void reload() {
        this.rewardsCfg = YamlConfiguration.loadConfiguration(rewardsFile);
    }

    public Reward getDailyReward(int day) {
        ConfigurationSection sec = rewardsCfg.getConfigurationSection("daily.rewards." + day);
        if (sec == null) return null;
        Reward reward = readReward(sec);
        reward.id = "daily-" + day;
        return reward;
    }

    public Reward getRankReward(String id) {
        ConfigurationSection sec = rewardsCfg.getConfigurationSection("rank.rewards." + id);
        if (sec == null) return null;
        Reward reward = readReward(sec);
        reward.id = id;
        return reward;
    }

    public List<String> getRankIds() {
        ConfigurationSection sec = rewardsCfg.getConfigurationSection("rank.rewards");
        if (sec == null) return List.of();
        return new ArrayList<>(sec.getKeys(false));
    }

    public int getDailyLimit() {
        ConfigurationSection section = rewardsCfg.getConfigurationSection("daily.rewards");
        int configured = plugin.getConfig().getInt("daily.max-days", 7);
        if (configured >= 1) return configured;
        if (section == null) return 0;
        return section.getKeys(false).stream()
                .mapToInt(key -> {
                    try {
                        return Integer.parseInt(key);
                    } catch (NumberFormatException ignored) {
                        return 0;
                    }
                })
                .max()
                .orElse(0);
    }

    /** Expired streaks and completed cycles restart on day one after the cooldown. */
    public int currentStreak(UUID uuid) {
        int streak = storage.getStreak(uuid);
        if (streak <= 0) return 0;
        long last = storage.getLastClaim(uuid);
        long reset = plugin.getConfig().getInt("daily.reset-offline-hours", 48) * 3_600_000L;
        long elapsed = System.currentTimeMillis() - last;
        if (last > 0 && reset > 0 && elapsed >= reset) return 0;
        if (streak >= getDailyLimit() && elapsed >= dailyCooldownMillis(uuid)) return 0;
        return streak;
    }

    public boolean canClaimDaily(UUID uuid, int day) {
        return day >= 1
                && day <= getDailyLimit()
                && day == currentStreak(uuid) + 1
                && getDailyCooldownRemaining(uuid).isZero();
    }

    public void claimDaily(Player p, int day, Reward reward) {
        UUID uuid = p.getUniqueId();
        if (!p.isOnline() || reward == null || day < 1 || day > getDailyLimit()) return;
        boolean claimed =
                storage.recordClaim(
                        uuid,
                        () ->
                                canClaimDaily(uuid, day)
                                        || (p.hasPermission("EasyReward.bypass.cooldown")
                                                && day == currentStreak(uuid) + 1),
                        () -> {
                            long now = System.currentTimeMillis();
                            if (day == 1) storage.resetDailyCycle(uuid);
                            storage.setStreak(uuid, day);
                            storage.setLastClaim(uuid, now);
                            storage.setDailyClaim(uuid, day, now);
                        });
        if (!claimed) {
            p.sendMessage(color("&cDaily reward is still on cooldown or not available."));
            return;
        }

        runActions(p, reward.actions, "daily", String.valueOf(day));
        p.sendMessage(color("&aClaimed daily reward &fDay " + day));
    }

    public boolean canClaimRank(UUID uuid, String id, Reward reward) {
        long last = storage.getRankClaim(uuid, id);
        if (reward.oneTime && last > 0) return false;
        if (reward.cooldownHours <= 0 || last <= 0) return true;
        return System.currentTimeMillis() >= (last + (reward.cooldownHours * 3600_000L));
    }

    public void claimRank(Player p, String id, Reward reward) {
        if (reward.permission != null
                && !reward.permission.isBlank()
                && !p.hasPermission(reward.permission)) {
            p.sendMessage(color("&cYou do not have permission for this reward."));
            return;
        }

        UUID uuid = p.getUniqueId();
        if (!p.isOnline()) return;
        boolean claimed =
                storage.recordClaim(
                        uuid,
                        () ->
                                canClaimRank(uuid, id, reward)
                                        || (!reward.oneTime
                                                && p.hasPermission("EasyReward.bypass.cooldown")),
                        () -> storage.setRankClaim(uuid, id, System.currentTimeMillis()));
        if (!claimed) {
            p.sendMessage(color("&cThis rank reward is on cooldown or already claimed."));
            return;
        }

        runActions(p, reward.actions, "rank", id);
        p.sendMessage(color("&aClaimed rank reward &f" + id));
    }

    /** Time until the next daily reward can be claimed; zero means available. */
    public Duration getDailyCooldownRemaining(UUID uuid) {
        long last = storage.getLastClaim(uuid);
        if (last <= 0) return Duration.ZERO;
        long reset = plugin.getConfig().getInt("daily.reset-offline-hours", 48) * 3_600_000L;
        long cooldown = dailyCooldownMillis(uuid);
        long elapsed = System.currentTimeMillis() - last;
        if (reset > 0 && elapsed >= reset) return Duration.ZERO;
        return Duration.ofMillis(Math.max(0, cooldown - elapsed));
    }

    /** The configured daily cooldown after the player's best rank discount. */
    public long dailyCooldownMillis(UUID uuid) {
        double discount = getDailyCooldownDiscount(uuid);
        long base = plugin.getConfig().getLong("daily.cooldown-hours", 24) * 3_600_000L;
        return Math.round(base * (1D - discount / 100D));
    }

    /** Highest eligible rank benefit wins; it does not stack by default. */
    public double getDailyCooldownDiscount(UUID uuid) {
        return dailyBenefit(uuid).dailyCooldownDiscountPercent;
    }

    public double getDailyDustBonus(UUID uuid) {
        return dailyBenefit(uuid).dailyDustBonusPercent;
    }

    public int getRewardDust(int day) {
        Reward reward = getDailyReward(day);
        return reward == null ? 0 : reward.dust;
    }

    public int getRewardDustExtra(UUID uuid, int day) {
        return (int) Math.round(getRewardDust(day) * getDailyDustBonus(uuid) / 100D);
    }

    public int getRewardDustTotal(UUID uuid, int day) {
        return getRewardDust(day) + getRewardDustExtra(uuid, day);
    }

    private Reward dailyBenefit(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        Reward best = null;
        for (String id : getRankIds()) {
            Reward rank = getRankReward(id);
            if (rank == null
                    || player == null
                    || rank.permission == null
                    || rank.permission.isBlank()
                    || !player.hasPermission(rank.permission)) continue;
            if (best == null || rank.benefitPriority > best.benefitPriority) best = rank;
        }
        return best == null ? new Reward() : best;
    }

    /** Time until a rank reward can be claimed; zero means available or one-time claimed. */
    public Duration getRankCooldownRemaining(UUID uuid, String id, Reward reward) {
        long last = storage.getRankClaim(uuid, id);
        if (last <= 0 || reward.cooldownHours <= 0) return Duration.ZERO;
        return Duration.ofMillis(
                Math.max(0, last + reward.cooldownHours * 3_600_000L - System.currentTimeMillis()));
    }

    /** Administrative/API grant: deliberately ignores permission and cooldown checks. */
    public boolean forceClaimRank(Player player, String id) {
        Reward reward = getRankReward(id);
        if (reward == null) return false;
        storage.setRankClaim(player.getUniqueId(), id, System.currentTimeMillis());
        runActions(player, reward.actions, "rank", id);
        return true;
    }

    /** Administrative grant: runs actions but intentionally does not alter cooldown/claim history. */
    public boolean giveRankReward(Player player, String id) {
        Reward reward = getRankReward(id);
        if (reward == null) return false;
        runActions(player, reward.actions, "rank", id);
        return true;
    }

    private Reward readReward(ConfigurationSection sec) {
        Reward r = new Reward();
        r.material = mat(sec.getString("material", "STONE"));
        r.name = sec.getString("name", "&fReward");
        r.lore = sec.getStringList("lore");
        r.actions = sec.getStringList("actions");
        r.permission = sec.getString("permission", "");
        r.slot = sec.getInt("slot", -1);
        r.cooldownHours = sec.getInt("cooldown-hours", 24);
        r.oneTime = sec.getBoolean("one-time", false);
        r.dust = Math.max(0, sec.getInt("dust", 0));
        r.dailyCooldownDiscountPercent =
                boundedPercent(sec.getDouble("daily-benefits.cooldown-discount-percent", 0));
        r.dailyDustBonusPercent =
                boundedPercent(sec.getDouble("daily-benefits.dust-bonus-percent", 0));
        r.benefitPriority = sec.getInt("daily-benefits.priority", 0);
        return r;
    }

    private void runActions(Player p, List<String> actions, String type, String value) {
        runActions0(p, actions, type, value, 0);
    }

    private void runActions0(Player p, List<String> actions, String type, String value, int index) {
        if (index >= actions.size()) return;

        String line = replacePlaceholders(p, actions.get(index), type, value);
        if (!line.startsWith("[")) {
            runActions0(p, actions, type, value, index + 1);
            return;
        }

        int end = line.indexOf(']');
        if (end <= 0) {
            runActions0(p, actions, type, value, index + 1);
            return;
        }

        String action = line.substring(1, end).trim().toUpperCase(Locale.ROOT);
        String actionValue = line.substring(end + 1).trim();

        switch (action) {
            case "MESSAGE" -> p.sendMessage(color(actionValue));
            case "BROADCAST" -> Bukkit.broadcastMessage(color(actionValue));
            case "ACTIONBAR" -> p.sendActionBar(Component.text(color(actionValue)));
            case "TITLE" -> {
                String[] parts = actionValue.split(";", 5);
                String title = parts.length > 0 ? parts[0] : "";
                String sub = parts.length > 1 ? parts[1] : "";
                int fadeIn = parts.length > 2 ? parseInt(parts[2], 10) : 10;
                int stay = parts.length > 3 ? parseInt(parts[3], 40) : 40;
                int fadeOut = parts.length > 4 ? parseInt(parts[4], 10) : 10;
                p.showTitle(
                        Title.title(
                                Component.text(color(title)),
                                Component.text(color(sub)),
                                Title.Times.times(
                                        java.time.Duration.ofMillis(fadeIn * 50L),
                                        java.time.Duration.ofMillis(stay * 50L),
                                        java.time.Duration.ofMillis(fadeOut * 50L))));
            }
            case "SOUND" -> {
                try {
                    p.playSound(
                            p.getLocation(),
                            Sound.valueOf(actionValue.toUpperCase(Locale.ROOT)),
                            1f,
                            1f);
                } catch (Exception ignored) {
                }
            }
            case "COMMAND" ->
                    p.performCommand(
                            actionValue.startsWith("/") ? actionValue.substring(1) : actionValue);
            case "CONSOLE" -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), actionValue);
            case "EXP" -> p.giveExp(parseInt(actionValue, 0));
            case "MONEY" -> depositMoney(p, actionValue);
            case "GAMEMODE" -> {
                try {
                    p.setGameMode(
                            org.bukkit.GameMode.valueOf(actionValue.toUpperCase(Locale.ROOT)));
                } catch (Exception ignored) {
                }
            }
            case "CLEAR" -> p.getInventory().clear();
            case "CLOSE" -> p.closeInventory();
            case "HEAL" ->
                    p.setHealth(
                            Objects.requireNonNull(p.getAttribute(Attribute.MAX_HEALTH))
                                    .getValue());
            case "HUNGER" -> {
                p.setFoodLevel(20);
                p.setSaturation(20f);
            }
            case "ITEM" -> {
                String[] a = actionValue.split("\\s+");
                if (a.length >= 1) {
                    Material m = Material.matchMaterial(a[0]);
                    int amount = a.length >= 2 ? parseInt(a[1], 1) : 1;
                    if (m != null && m.isItem() && !m.isAir() && amount > 0) {
                        for (int left = amount; left > 0; left -= m.getMaxStackSize()) {
                            ItemStack stack = new ItemStack(m, Math.min(left, m.getMaxStackSize()));
                            for (ItemStack extra : p.getInventory().addItem(stack).values()) {
                                p.getWorld()
                                        .dropItem(
                                                p.getLocation(),
                                                extra,
                                                drop -> drop.setOwner(p.getUniqueId()));
                            }
                        }
                    }
                }
            }
            case "WAIT" -> {
                int ticks = parseInt(actionValue, 20);
                new BukkitRunnable() {
                    @Override
                    public void run() {
                        runActions0(p, actions, type, value, index + 1);
                    }
                }.runTaskLater(plugin, ticks);
                return;
            }
            case "FIREWORK" -> p.getWorld().strikeLightningEffect(p.getLocation());
        }

        runActions0(p, actions, type, value, index + 1);
    }

    /** Vault is optional; absence does not stop other actions in a reward. */
    private void depositMoney(Player player, String value) {
        try {
            Class<?> economy = Class.forName("net.milkbowl.vault.economy.Economy");
            Object registration = Bukkit.getServicesManager().getRegistration(economy);
            if (registration == null) {
                plugin.getLogger().warning("[MONEY] requires Vault with an economy provider.");
                return;
            }
            Object provider = registration.getClass().getMethod("getProvider").invoke(registration);
            economy.getMethod("depositPlayer", org.bukkit.OfflinePlayer.class, double.class)
                    .invoke(provider, player, Double.parseDouble(value));
        } catch (ClassNotFoundException ignored) {
            plugin.getLogger().warning("[MONEY] ignored because Vault is not installed.");
        } catch (ReflectiveOperationException | NumberFormatException exception) {
            plugin.getLogger().warning("Invalid [MONEY] action: " + value);
        }
    }

    private String replacePlaceholders(Player p, String text, String type, String value) {
        int baseDust = 0;
        if (type.equalsIgnoreCase("daily")) {
            try {
                Reward reward = getDailyReward(Integer.parseInt(value));
                baseDust = reward == null ? 0 : reward.dust;
            } catch (NumberFormatException ignored) {
            }
        }
        int dustExtra = (int) Math.round(baseDust * getDailyDustBonus(p.getUniqueId()) / 100D);
        int dustTotal = baseDust + dustExtra;
        String out =
                text.replace("%player%", p.getName())
                        .replace("%player_name%", p.getName())
                        .replace("%uuid%", p.getUniqueId().toString())
                        .replace("%world%", p.getWorld().getName())
                        .replace("%server%", Bukkit.getServer().getName())
                        .replace("%streak%", String.valueOf(currentStreak(p.getUniqueId())))
                        .replace(
                                "%next_reward%", String.valueOf(currentStreak(p.getUniqueId()) + 1))
                        .replace("%reward_day%", value)
                        .replace("%rank%", value)
                        .replace(
                                "%easyreward_streak%",
                                String.valueOf(currentStreak(p.getUniqueId())))
                        .replace(
                                "%easyreward_next_claim%",
                                String.valueOf(currentStreak(p.getUniqueId()) + 1))
                        .replace(
                                "%easyreward_last_claim%",
                                formatTime(storage.getLastClaim(p.getUniqueId())));

        Duration remaining =
                type.equalsIgnoreCase("daily")
                        ? getDailyCooldownRemaining(p.getUniqueId())
                        : getRankCooldownRemaining(p.getUniqueId(), value, getRankReward(value));
        return color(
                out.replace("%cooldown%", formatDuration(remaining))
                        .replace(
                                "%cooldown_discount%",
                                formatPercent(getDailyCooldownDiscount(p.getUniqueId())))
                        .replace("%rewarddust%", String.valueOf(baseDust))
                        .replace("%rewarddustextra%", String.valueOf(dustExtra))
                        .replace("%rewarddust_total%", String.valueOf(dustTotal))
                        .replace(
                                "%rewarddust_bonus_percent%",
                                formatPercent(getDailyDustBonus(p.getUniqueId()))));
    }

    private String color(String s) {
        return s == null ? "" : ChatColor.translateAlternateColorCodes('&', s);
    }

    private String formatTime(long time) {
        if (time <= 0) return "-";
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(time));
    }

    public String formatDuration(Duration duration) {
        long seconds = Math.max(0, duration.getSeconds());
        long days = seconds / 86_400;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long remainingSeconds = seconds % 60;
        if (days > 0) return days + "d " + (hours % 24) + "h " + minutes + "m";
        if (hours > 0) return hours + "h " + minutes + "m " + remainingSeconds + "s";
        if (minutes > 0) return minutes + "m " + remainingSeconds + "s";
        return remainingSeconds + "s";
    }

    private double boundedPercent(double value) {
        return Math.max(0, Math.min(100, value));
    }

    private String formatPercent(double value) {
        return value == Math.rint(value) ? ((int) value) + "%" : value + "%";
    }

    private int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception ignored) {
            return def;
        }
    }

    private Material mat(String name) {
        Material m = Material.matchMaterial(name);
        return m == null ? Material.STONE : m;
    }
}
