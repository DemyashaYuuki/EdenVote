package com.demyasha.electionvote.command;

import com.demyasha.electionvote.ElectionVotePlugin;
import com.demyasha.electionvote.service.Candidate;
import com.demyasha.electionvote.service.RunoffResult;
import com.demyasha.electionvote.service.VoteStats;
import com.demyasha.electionvote.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class VoteCommand implements CommandExecutor, TabCompleter {
    private static final String PERMISSION_STATS = "electionvote.stats";
    private static final String PERMISSION_GIVEBLOCK = "electionvote.giveblock";
    private static final String PERMISSION_RUNOFF = "electionvote.runoff";
    private static final String PERMISSION_RELOAD = "electionvote.reload";

    private final ElectionVotePlugin plugin;

    public VoteCommand(ElectionVotePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(TextUtil.colorize("&cЭту команду из консоли использовать нельзя без аргументов."));
                return true;
            }
            plugin.getVoteMenu().open(player);
            return true;
        }

        String subCommand = args[0].toLowerCase(Locale.ROOT);
        return switch (subCommand) {
            case "stats" -> handleStats(sender);
            case "giveblock" -> handleGiveBlock(sender, args);
            case "runoff" -> handleRunoff(sender);
            case "reload" -> handleReload(sender);
            case "help" -> {
                sendHelp(sender);
                yield true;
            }
            default -> {
                sendHelp(sender);
                yield true;
            }
        };
    }

    private boolean handleStats(CommandSender sender) {
        if (!sender.hasPermission(PERMISSION_STATS)) {
            sender.sendMessage(TextUtil.colorize("&cУ вас нет прав на просмотр статистики."));
            return true;
        }

        VoteStats stats = plugin.getVoteService().getStats();
        sender.sendMessage(TextUtil.colorize("&6=== Статистика голосования ==="));
        sender.sendMessage(TextUtil.colorize("&eРаунд: &f" + stats.round()));
        sender.sendMessage(TextUtil.colorize("&eВсего голосов: &f" + stats.totalVotes()));
        sender.sendMessage(TextUtil.colorize("&eАктивные кандидаты: &f" + plugin.getVoteService().getActiveCandidates().stream().map(Candidate::name).collect(Collectors.joining(", "))));

        for (Candidate candidate : plugin.getVoteService().getConfiguredCandidates()) {
            List<String> voters = stats.votersByCandidate().getOrDefault(candidate.name(), List.of());
            int count = voters.size();
            double percent = stats.totalVotes() == 0 ? 0.0D : (count * 100.0D / stats.totalVotes());
            sender.sendMessage(TextUtil.colorize("&7- &f" + candidate.name() + " &7— &a" + count + " голос(ов) &7(" + String.format(Locale.US, "%.2f", percent) + "%)"));
            sender.sendMessage(TextUtil.colorize("  &8↳ &7Игроки: &f" + (voters.isEmpty() ? "никто" : String.join(", ", voters))));
        }
        return true;
    }

    private boolean handleGiveBlock(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERMISSION_GIVEBLOCK)) {
            sender.sendMessage(TextUtil.colorize("&cУ вас нет прав на выдачу блока голосования."));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(TextUtil.colorize("&cЭту команду нужно выполнять от игрока."));
            return true;
        }

        String owner = args.length >= 2 ? args[1] : plugin.getConfig().getString("voting-block.default-head-owner", "deadfier");
        player.getInventory().addItem(plugin.createVotingBlockItem(owner));
        player.sendMessage(TextUtil.colorize("&aВы получили блок голосования с текстурой: &f" + owner));
        return true;
    }

    private boolean handleRunoff(CommandSender sender) {
        if (!sender.hasPermission(PERMISSION_RUNOFF)) {
            sender.sendMessage(TextUtil.colorize("&cУ вас нет прав на запуск второго тура."));
            return true;
        }

        RunoffResult result = plugin.getVoteService().startAutomaticRunoff();
        sender.sendMessage(TextUtil.colorize(result.success() ? "&a" + result.message() : "&c" + result.message()));
        return true;
    }

    private boolean handleReload(CommandSender sender) {
        if (!sender.hasPermission(PERMISSION_RELOAD)) {
            sender.sendMessage(TextUtil.colorize("&cУ вас нет прав на перезагрузку конфига."));
            return true;
        }

        plugin.reloadConfig();
        plugin.getVoteService().reloadFromConfig();
        sender.sendMessage(TextUtil.colorize("&aКонфиг и список кандидатов перезагружены."));
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(TextUtil.colorize("&6/vote &7- открыть меню голосования"));
        if (sender.hasPermission(PERMISSION_STATS)) {
            sender.sendMessage(TextUtil.colorize("&6/vote stats &7- статистика голосов"));
        }
        if (sender.hasPermission(PERMISSION_GIVEBLOCK)) {
            sender.sendMessage(TextUtil.colorize("&6/vote giveblock [ник] &7- выдать блок голосования"));
        }
        if (sender.hasPermission(PERMISSION_RUNOFF)) {
            sender.sendMessage(TextUtil.colorize("&6/vote runoff &7- начать второй тур"));
        }
        if (sender.hasPermission(PERMISSION_RELOAD)) {
            sender.sendMessage(TextUtil.colorize("&6/vote reload &7- перезагрузить конфиг"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            if (sender.hasPermission(PERMISSION_STATS)) completions.add("stats");
            if (sender.hasPermission(PERMISSION_GIVEBLOCK)) completions.add("giveblock");
            if (sender.hasPermission(PERMISSION_RUNOFF)) completions.add("runoff");
            if (sender.hasPermission(PERMISSION_RELOAD)) completions.add("reload");
            completions.add("help");
            return filter(completions, args[0]);
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("giveblock")) {
            List<String> completions = plugin.getVoteService().getConfiguredCandidates().stream()
                    .map(Candidate::name)
                    .collect(Collectors.toCollection(ArrayList::new));
            return filter(completions, args[1]);
        }

        return List.of();
    }

    private List<String> filter(List<String> source, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return source.stream()
                .filter(entry -> entry.toLowerCase(Locale.ROOT).startsWith(lower))
                .toList();
    }
}
