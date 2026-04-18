package com.demyasha.electionvote.listener;

import com.demyasha.electionvote.ElectionVotePlugin;
import com.demyasha.electionvote.gui.VoteMenuHolder;
import com.demyasha.electionvote.service.Candidate;
import com.demyasha.electionvote.util.TextUtil;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public final class VoteListener implements Listener {
    private final ElectionVotePlugin plugin;

    public VoteListener(ElectionVotePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (!plugin.isVotingBlockItem(item)) {
            return;
        }

        String ownerName = plugin.getTextureOwner(item);
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.markVotingBlock(event.getBlockPlaced(), ownerName));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null || !plugin.isVotingBlock(block) || !event.getAction().isRightClick()) {
            return;
        }

        event.setCancelled(true);
        plugin.ensureVotingNametag(block);
        plugin.getVoteMenu().open(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!plugin.isVotingBlock(block)) {
            return;
        }

        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(TextUtil.colorize(plugin.getConfig().getString("messages.block-break-denied", "&cЭтот блок можно сломать только в креативе.")));
            return;
        }

        plugin.removeVotingNametag(block);
        event.setDropItems(false);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof VoteMenuHolder)) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        ItemStack item = event.getCurrentItem();
        if (item == null || !item.hasItemMeta()) {
            return;
        }

        String candidateName = item.getItemMeta().getPersistentDataContainer().get(plugin.getCandidateItemKey(), PersistentDataType.STRING);
        if (candidateName == null || candidateName.isBlank()) {
            return;
        }

        if (plugin.getVoteService().hasVoted(player.getUniqueId())) {
            player.sendMessage(TextUtil.colorize(plugin.getConfig().getString("messages.already-voted", "&cВы уже проголосовали в этом раунде.")));
            player.closeInventory();
            return;
        }

        boolean success = plugin.getVoteService().castVote(player, candidateName);
        if (!success) {
            player.sendMessage(TextUtil.colorize(plugin.getConfig().getString("messages.vote-failed", "&cНе удалось сохранить голос.")));
            player.closeInventory();
            return;
        }

        String displayName = plugin.getVoteService().findCandidate(candidateName)
                .map(Candidate::displayName)
                .orElse(candidateName);

        player.sendMessage(TextUtil.colorize(plugin.getConfig().getString("messages.vote-success", "&aВаш голос за &f%candidate% &aуспешно сохранён.")
                .replace("%candidate%", displayName)));
        player.closeInventory();
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (plugin.isVotingNametag(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(plugin::isVotingBlock);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(plugin::isVotingBlock);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (containsVotingBlock(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (containsVotingBlock(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    private boolean containsVotingBlock(List<Block> blocks) {
        for (Block block : blocks) {
            if (plugin.isVotingBlock(block)) {
                return true;
            }
        }
        return false;
    }
}
