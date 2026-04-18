package com.demyasha.electionvote.placeholder;

import com.demyasha.electionvote.ElectionVotePlugin;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public final class VotePlaceholderExpansion extends PlaceholderExpansion {
    private final ElectionVotePlugin plugin;

    public VotePlaceholderExpansion(ElectionVotePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "electionvote";
    }

    @Override
    public @NotNull String getAuthor() {
        return "DemyashaYuuki";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null || player.getUniqueId() == null) {
            return "✘";
        }

        return switch (params.toLowerCase()) {
            case "status" -> plugin.getVoteService().hasVoted(player.getUniqueId()) ? "✔" : "✘";
            case "candidate" -> plugin.getVoteService().getPlayerVote(player.getUniqueId()).orElse("none");
            case "round" -> String.valueOf(plugin.getVoteService().getCurrentRound());
            default -> null;
        };
    }
}
