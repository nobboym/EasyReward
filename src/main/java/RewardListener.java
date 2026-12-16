import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public final class RewardListener implements Listener {
    private final EasyReward plugin;

    public RewardListener(EasyReward plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getStorage().setLastJoin(player.getUniqueId(), System.currentTimeMillis());
        if (plugin.getConfig().getBoolean("daily.auto-claim", false)) {
            plugin.getServer()
                    .getScheduler()
                    .runTask(
                            plugin,
                            () -> {
                                if (!player.isOnline()) return;
                                RewardManager manager = plugin.getRewardManager();
                                int day = manager.currentStreak(player.getUniqueId()) + 1;
                                Reward reward = manager.getDailyReward(day);
                                if (reward != null
                                        && manager.canClaimDaily(player.getUniqueId(), day)) {
                                    manager.claimDaily(player, day, reward);
                                }
                            });
        }
        if (plugin.getConfig().getBoolean("daily.auto-open-on-join", false)) {
            plugin.getServer()
                    .getScheduler()
                    .runTaskLater(
                            plugin,
                            () -> {
                                if (player.isOnline() && player.hasPermission("EasyReward.open"))
                                    plugin.openMain(player);
                            },
                            20L);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        var top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof RewardGui.Holder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();
        if (slot < 0
                || slot >= top.getSize()
                || (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT))
            return;

        // Open a replacement inventory only once the initial click finishes.
        plugin.getServer()
                .getScheduler()
                .runTask(
                        plugin,
                        () -> {
                            if (player.isOnline()
                                    && player.getOpenInventory().getTopInventory().getHolder(false)
                                            == holder) {
                                plugin.getRewardGui().handleClick(player, top, slot);
                            }
                        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        var top = event.getView().getTopInventory();
        if (top.getHolder(false) instanceof RewardGui.Holder
                && event.getRawSlots().stream().anyMatch(slot -> slot < top.getSize())) {
            event.setCancelled(true);
        }
    }
}
