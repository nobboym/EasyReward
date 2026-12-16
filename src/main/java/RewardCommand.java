// src/main/java/RewardCommand.java
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RewardCommand implements CommandExecutor, TabCompleter {

    private final EasyReward plugin;

    public RewardCommand(EasyReward plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }

        if (args.length == 0) {
            if (player.hasPermission("EasyReward.open")) plugin.openMain(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "open" -> {
                if (!sender.hasPermission("EasyReward.open")) return true;
                Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : player;
                if (target != null
                        && (player.equals(target)
                                || player.hasPermission("EasyReward.open.others")))
                    plugin.openMain(target);
            }
            case "reload" -> {
                if (!sender.hasPermission("EasyReward.reload")) return true;
                plugin.reloadRewards();
                sender.sendMessage(color("&aEasyReward reloaded."));
            }
            case "reset" -> {
                if (!sender.hasPermission("EasyReward.reset")) return true;
                if (args.length < 2) return true;
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) return true;
                plugin.getStorage().resetAll(target.getUniqueId());
                sender.sendMessage(color("&aReset data for &f" + target.getName()));
            }
            case "streak" -> {
                if (!sender.hasPermission("EasyReward.streak")) return true;
                if (args.length < 2) return true;
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) return true;
                sender.sendMessage(
                        color(
                                "&eStreak: &f"
                                        + plugin.getRewardManager()
                                                .currentStreak(target.getUniqueId())));
            }
            case "give", "forceclaim" -> {
                String node =
                        args[0].equalsIgnoreCase("forceclaim")
                                ? "EasyReward.forceclaim"
                                : "EasyReward.give";
                if (!sender.hasPermission(node)) return true;
                if (args.length < 3) return true;
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) return true;

                Reward reward = plugin.getRewardManager().getRankReward(args[2]);
                if (reward == null) {
                    sender.sendMessage(color("&cUnknown reward."));
                    return true;
                }

                boolean recorded = args[0].equalsIgnoreCase("forceclaim");
                if (recorded) plugin.getRewardManager().forceClaimRank(target, reward.id);
                else plugin.getRewardManager().giveRankReward(target, reward.id);
                sender.sendMessage(
                        color(
                                recorded
                                        ? "&aForced claim for &f"
                                                + target.getName()
                                                + " &a-> &f"
                                                + reward.id
                                        : "&aGranted &f"
                                                + reward.id
                                                + " &ato &f"
                                                + target.getName()
                                                + " &awithout changing their claim data."));
            }
            default -> {
                if (player.hasPermission("EasyReward.open")) plugin.openMain(player);
            }
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return startsWith(
                    args[0], List.of("open", "reload", "reset", "streak", "give", "forceclaim"));
        }
        if (args.length == 2
                && List.of("open", "reset", "streak", "give", "forceclaim")
                        .contains(args[0].toLowerCase(Locale.ROOT))) {
            return startsWith(
                    args[1], Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
        }
        if (args.length == 3
                && List.of("give", "forceclaim").contains(args[0].toLowerCase(Locale.ROOT))) {
            return startsWith(args[2], plugin.getRewardManager().getRankIds());
        }
        return new ArrayList<>();
    }

    private List<String> startsWith(String input, List<String> values) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String v : values) {
            if (v.toLowerCase(Locale.ROOT).startsWith(lower)) out.add(v);
        }
        return out;
    }

    private String color(String text) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', text);
    }
}
