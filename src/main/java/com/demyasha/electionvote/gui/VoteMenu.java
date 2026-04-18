package com.demyasha.electionvote.gui;

import com.demyasha.electionvote.ElectionVotePlugin;
import com.demyasha.electionvote.service.Candidate;
import com.demyasha.electionvote.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public final class VoteMenu {
    private final ElectionVotePlugin plugin;

    public VoteMenu(ElectionVotePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        String title = TextUtil.colorize(plugin.getConfig().getString("menu.title", "&8Голосование"));
        Inventory inventory = Bukkit.createInventory(new VoteMenuHolder(), 27, title);

        fillBackground(inventory);

        if (plugin.getVoteService().hasVoted(player.getUniqueId())) {
            ItemStack info = new ItemStack(Material.BARRIER);
            ItemMeta meta = info.getItemMeta();
            meta.setDisplayName(TextUtil.colorize(plugin.getConfig().getString("menu.already-voted-item-name", "&cВы уже проголосовали")));
            String votedFor = plugin.getVoteService().getPlayerVote(player.getUniqueId()).orElse("-");
            meta.setLore(List.of(TextUtil.colorize(plugin.getConfig().getString("menu.already-voted-item-lore", "&7Ваш голос уже сохранён: &f%candidate%"))
                    .replace("%candidate%", votedFor)));
            info.setItemMeta(meta);
            inventory.setItem(13, info);
            player.openInventory(inventory);
            return;
        }

        List<Candidate> candidates = plugin.getVoteService().getActiveCandidates();
        int[] slots = getSlots(candidates.size());
        for (int i = 0; i < candidates.size() && i < slots.length; i++) {
            inventory.setItem(slots[i], createCandidateItem(candidates.get(i)));
        }

        player.openInventory(inventory);
    }

    private void fillBackground(Inventory inventory) {
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = filler.getItemMeta();
        meta.setDisplayName(" ");
        filler.setItemMeta(meta);
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }
    }

    private int[] getSlots(int count) {
        return switch (count) {
            case 1 -> new int[]{13};
            case 2 -> new int[]{11, 15};
            case 3 -> new int[]{10, 13, 16};
            default -> new int[]{10, 12, 14, 16};
        };
    }

    private ItemStack createCandidateItem(Candidate candidate) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(candidate.name());
        meta.setOwningPlayer(offlinePlayer);
        meta.setDisplayName(TextUtil.colorize(candidate.displayName()));
        meta.setLore(TextUtil.colorize(plugin.getConfig().getStringList("menu.candidate-lore")));
        meta.getPersistentDataContainer().set(getCandidateItemKey(), PersistentDataType.STRING, candidate.name());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private NamespacedKey getCandidateItemKey() {
        return plugin.getCandidateItemKey();
    }
}
