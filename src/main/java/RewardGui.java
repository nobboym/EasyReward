import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Builds every GUI item from config.yml; reward definitions remain in rewards.yml. */
public final class RewardGui {
    private final EasyReward plugin;
    private final RewardStorage storage;
    private final RewardManager manager;

    public RewardGui(EasyReward plugin, RewardStorage storage, RewardManager manager) {
        this.plugin = plugin;
        this.storage = storage;
        this.manager = manager;
    }

    public void openMain(Player player) {
        Inventory inventory = menu("main");
        put(
                inventory,
                slot("gui.main.items.daily", 11),
                configuredItem(
                        "gui.main.items.daily",
                        Material.CHEST,
                        "&aDaily Rewards",
                        List.of("&7Open daily rewards."),
                        player,
                        null,
                        ""));
        put(
                inventory,
                slot("gui.main.items.rank", 15),
                configuredItem(
                        "gui.main.items.rank",
                        Material.NETHER_STAR,
                        "&dRank Rewards",
                        List.of("&7Open rank rewards."),
                        player,
                        null,
                        ""));
        put(
                inventory,
                slot("gui.main.items.statistics", 13),
                configuredItem(
                        "gui.main.items.statistics",
                        Material.PAPER,
                        "&bStatistics",
                        List.of(),
                        player,
                        null,
                        ""));
        fill(inventory, "gui.main.filler", player);
        player.openInventory(inventory);
    }

    public void openDaily(Player player) {
        Inventory inventory = menu("daily");
        int streak = manager.currentStreak(player.getUniqueId());
        int nextDay = Math.min(streak + 1, manager.getDailyLimit());
        for (int day = 1; day <= manager.getDailyLimit(); day++) {
            Reward reward = manager.getDailyReward(day);
            if (reward == null) continue;
            String state =
                    day <= streak
                            ? "claimed"
                            : day == nextDay && manager.canClaimDaily(player.getUniqueId(), day)
                                    ? "available"
                                    : day > nextDay ? "locked" : "cooldown";
            put(
                    inventory,
                    reward.slot >= 0 ? reward.slot : 8 + day,
                    stateItem("daily", state, player, reward, day, ""));
        }
        fill(inventory, "gui.daily.filler", player);
        player.openInventory(inventory);
    }

    public void openRank(Player player) {
        Inventory inventory = menu("rank");
        for (String id : manager.getRankIds()) {
            Reward reward = manager.getRankReward(id);
            if (reward == null) continue;
            boolean hasPermission =
                    reward.permission == null
                            || reward.permission.isBlank()
                            || player.hasPermission(reward.permission);
            boolean claimed = reward.oneTime && storage.hasRankClaim(player.getUniqueId(), id);
            boolean cooldown = !manager.canClaimRank(player.getUniqueId(), id, reward);
            String state =
                    !hasPermission
                            ? "locked"
                            : claimed ? "claimed" : cooldown ? "cooldown" : "available";
            put(
                    inventory,
                    reward.slot >= 0 ? reward.slot : 13,
                    stateItem("rank", state, player, reward, 0, id));
        }
        fill(inventory, "gui.rank.filler", player);
        player.openInventory(inventory);
    }

    public void handleClick(Player player, Inventory inventory, int clicked) {
        if (clicked < 0 || clicked >= inventory.getSize()) return;
        Holder holder = (Holder) inventory.getHolder(false);
        if (holder.type == Type.MAIN) {
            if (clicked == slot("gui.main.items.daily", 11)) openDaily(player);
            else if (clicked == slot("gui.main.items.rank", 15)) openRank(player);
            return;
        }
        if (holder.type == Type.DAILY)
            for (int day = 1; day <= manager.getDailyLimit(); day++) {
                Reward r = manager.getDailyReward(day);
                if (r != null && clicked == (r.slot >= 0 ? r.slot : 8 + day)) {
                    int next =
                            Math.min(
                                    manager.currentStreak(player.getUniqueId()) + 1,
                                    manager.getDailyLimit());
                    String state =
                            day <= manager.currentStreak(player.getUniqueId())
                                    ? "claimed"
                                    : day == next
                                                    && manager.canClaimDaily(
                                                            player.getUniqueId(), day)
                                            ? "available"
                                            : day > next ? "locked" : "cooldown";
                    if (!state.equals("available")) {
                        feedback(player, inventory, clicked, "daily", state, r, day, "");
                        return;
                    }
                    manager.claimDaily(player, day, r);
                    if (player.getOpenInventory().getTopInventory().getHolder(false) == holder)
                        openDaily(player);
                    return;
                }
            }
        if (holder.type == Type.RANK)
            for (String id : manager.getRankIds()) {
                Reward r = manager.getRankReward(id);
                if (r != null && clicked == (r.slot >= 0 ? r.slot : 13)) {
                    String state =
                            !(r.permission == null
                                            || r.permission.isBlank()
                                            || player.hasPermission(r.permission))
                                    ? "locked"
                                    : r.oneTime && storage.hasRankClaim(player.getUniqueId(), id)
                                            ? "claimed"
                                            : !manager.canClaimRank(player.getUniqueId(), id, r)
                                                    ? "cooldown"
                                                    : "available";
                    if (!state.equals("available")) {
                        feedback(player, inventory, clicked, "rank", state, r, 0, id);
                        return;
                    }
                    manager.claimRank(player, id, r);
                    if (player.getOpenInventory().getTopInventory().getHolder(false) == holder)
                        openRank(player);
                    return;
                }
            }
    }

    private Inventory menu(String type) {
        Holder holder = new Holder(Type.valueOf(type.toUpperCase(java.util.Locale.ROOT)));
        holder.inventory =
                Bukkit.createInventory(
                        holder,
                        size("gui." + type + ".size", 27),
                        color(
                                plugin.getConfig()
                                        .getString("gui." + type + ".title", "&8EasyReward")));
        return holder.inventory;
    }

    private void put(Inventory menu, int slot, ItemStack icon) {
        if (slot >= 0 && slot < menu.getSize()) menu.setItem(slot, icon);
        else
            plugin.getLogger()
                    .warning(
                            "Skipped invalid reward slot "
                                    + slot
                                    + " for "
                                    + menu.getSize()
                                    + " slots");
    }

    private int size(String path, int fallback) {
        int n = plugin.getConfig().getInt(path, fallback);
        return n >= 9 && n <= 54 && n % 9 == 0 ? n : fallback;
    }

    private int slot(String path, int fallback) {
        int n = plugin.getConfig().getInt(path, fallback);
        return n >= 0 && n < 54 ? n : fallback;
    }

    private ItemStack stateItem(
            String menu, String state, Player player, Reward reward, int day, String rank) {
        String path = "gui." + menu + ".states." + state;
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(path);
        Material material =
                material(section == null ? null : section.getString("material"), reward.material);
        if (section != null && section.getBoolean("use-reward-icon", false))
            material = reward.material;
        List<String> fallback = List.of("&7" + state);
        ItemStack item =
                configuredItem(
                        path,
                        material,
                        reward.name,
                        fallback,
                        player,
                        reward,
                        menu.equals("daily") ? String.valueOf(day) : rank);
        if (section != null && section.getBoolean("append-reward-lore", true)) {
            ItemMeta meta = item.getItemMeta();
            List<String> lore = new ArrayList<>(meta.hasLore() ? meta.getLore() : List.of());
            reward.lore.stream().map(this::color).forEach(lore::add);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack configuredItem(
            String path,
            Material fallback,
            String fallbackName,
            List<String> fallbackLore,
            Player player,
            Reward reward,
            String rewardId) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(path);
        Material material =
                material(section == null ? null : section.getString("material"), fallback);
        String name = section == null ? fallbackName : section.getString("name", fallbackName);
        List<String> lore = section == null ? fallbackLore : section.getStringList("lore");
        ItemStack item =
                new ItemStack(
                        material,
                        Math.max(
                                1,
                                Math.min(64, section == null ? 1 : section.getInt("amount", 1))));
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(color(replace(name, player, reward, rewardId)));
        meta.setLore(
                lore.stream().map(line -> color(replace(line, player, reward, rewardId))).toList());
        if (section != null && section.getBoolean("glow", false)) {
            meta.setEnchantmentGlintOverride(true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        if (section != null && section.getInt("custom-model-data", 0) > 0)
            meta.setCustomModelData(section.getInt("custom-model-data"));
        item.setItemMeta(meta);
        return item;
    }

    private void fill(Inventory inventory, String path, Player player) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(path);
        if (section == null || !section.getBoolean("enabled", true)) return;
        List<Integer> slots = section.getIntegerList("slots");
        boolean all = slots.contains(-1);
        ItemStack filler =
                configuredItem(
                        path, Material.GRAY_STAINED_GLASS_PANE, " ", List.of(), player, null, "");
        for (int i = 0; i < inventory.getSize(); i++)
            if (inventory.getItem(i) == null && (all || slots.contains(i)))
                put(inventory, i, filler);
    }

    private void feedback(
            Player player,
            Inventory inventory,
            int slot,
            String menu,
            String state,
            Reward reward,
            int day,
            String rank) {
        ConfigurationSection section =
                plugin.getConfig()
                        .getConfigurationSection(
                                "gui." + menu + ".states." + state + ".click-feedback");
        if (section == null) return;
        try {
            player.playSound(
                    player.getLocation(),
                    Sound.valueOf(section.getString("sound", "BLOCK_NOTE_BLOCK_BASS")),
                    (float) section.getDouble("volume", 1),
                    (float) section.getDouble("pitch", 1));
        } catch (IllegalArgumentException ignored) {
        }
        ConfigurationSection flash = section.getConfigurationSection("flash-item");
        if (flash == null) return;
        put(
                inventory,
                slot,
                configuredItem(
                        "gui." + menu + ".states." + state + ".click-feedback.flash-item",
                        Material.RED_STAINED_GLASS_PANE,
                        "&cUnavailable",
                        List.of(),
                        player,
                        reward,
                        menu.equals("daily") ? String.valueOf(day) : rank));
        long ticks = Math.max(1, section.getLong("ticks", 10));
        plugin.getServer()
                .getScheduler()
                .runTaskLater(
                        plugin,
                        () -> {
                            if (player.isOnline()
                                    && player.getOpenInventory().getTopInventory().getHolder(false)
                                            == inventory.getHolder(false))
                                put(
                                        inventory,
                                        slot,
                                        stateItem(menu, state, player, reward, day, rank));
                        },
                        ticks);
    }

    private Material material(String input, Material fallback) {
        if (input == null) return fallback;
        if (input.equalsIgnoreCase("%reward_material%")) return fallback;
        Material m = Material.matchMaterial(input);
        return m == null || !m.isItem() || m.isAir() ? fallback : m;
    }

    private String replace(String text, Player player, Reward reward, String rewardId) {
        if (!text.contains("%")) return text;
        int day;
        try {
            day = Integer.parseInt(rewardId);
        } catch (NumberFormatException ignored) {
            day = 0;
        }
        var uuid = player.getUniqueId();
        if (text.contains("%streak%"))
            text = text.replace("%streak%", String.valueOf(manager.currentStreak(uuid)));
        if (text.contains("%last_claim%"))
            text = text.replace("%last_claim%", formatTime(storage.getLastClaim(uuid)));
        if (text.contains("%cooldown%")) {
            var remaining =
                    reward != null && day == 0
                            ? manager.getRankCooldownRemaining(uuid, rewardId, reward)
                            : manager.getDailyCooldownRemaining(uuid);
            text = text.replace("%cooldown%", manager.formatDuration(remaining));
        }
        if (text.contains("%cooldown_discount%"))
            text =
                    text.replace(
                            "%cooldown_discount%", manager.getDailyCooldownDiscount(uuid) + "%");
        if (text.contains("%rewarddust%"))
            text = text.replace("%rewarddust%", String.valueOf(manager.getRewardDust(day)));
        if (text.contains("%rewarddustextra%"))
            text =
                    text.replace(
                            "%rewarddustextra%",
                            String.valueOf(manager.getRewardDustExtra(uuid, day)));
        if (text.contains("%rewarddust_total%"))
            text =
                    text.replace(
                            "%rewarddust_total%",
                            String.valueOf(manager.getRewardDustTotal(uuid, day)));
        return text.replace("%reward_name%", reward == null ? "" : reward.name)
                .replace("%reward_material%", reward == null ? "" : reward.material.name())
                .replace("%rank%", rewardId)
                .replace("%reward_day%", rewardId);
    }

    private String formatTime(long time) {
        return time <= 0
                ? "-"
                : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                        .format(new java.util.Date(time));
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    public static final class Holder implements InventoryHolder {
        public final Type type;
        private Inventory inventory;

        public Holder(Type type) {
            this.type = type;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public enum Type {
        MAIN,
        DAILY,
        RANK
    }
}
