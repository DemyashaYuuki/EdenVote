package com.demyasha.electionvote;

import com.demyasha.electionvote.command.VoteCommand;
import com.demyasha.electionvote.data.VoteDatabase;
import com.demyasha.electionvote.gui.VoteMenu;
import com.demyasha.electionvote.listener.VoteListener;
import com.demyasha.electionvote.placeholder.VotePlaceholderExpansion;
import com.demyasha.electionvote.service.VoteService;
import com.demyasha.electionvote.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.block.Skull;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

public final class ElectionVotePlugin extends JavaPlugin {
    private VoteDatabase voteDatabase;
    private VoteService voteService;
    private VoteMenu voteMenu;

    private NamespacedKey candidateItemKey;
    private NamespacedKey votingBlockItemKey;
    private NamespacedKey placedVotingBlockKey;
    private NamespacedKey nametagMarkerKey;
    private NamespacedKey nametagUuidKey;
    private NamespacedKey textureOwnerKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        candidateItemKey = new NamespacedKey(this, "candidate_item");
        votingBlockItemKey = new NamespacedKey(this, "voting_block_item");
        placedVotingBlockKey = new NamespacedKey(this, "placed_voting_block");
        nametagMarkerKey = new NamespacedKey(this, "voting_nametag_marker");
        nametagUuidKey = new NamespacedKey(this, "voting_nametag_uuid");
        textureOwnerKey = new NamespacedKey(this, "voting_texture_owner");

        voteDatabase = new VoteDatabase(this);
        try {
            voteDatabase.initialize();
        } catch (SQLException exception) {
            getLogger().severe("Could not initialize SQLite database: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        voteService = new VoteService(this, voteDatabase);
        voteService.initialize();
        voteMenu = new VoteMenu(this);

        VoteListener listener = new VoteListener(this);
        getServer().getPluginManager().registerEvents(listener, this);

        PluginCommand voteCommand = getCommand("vote");
        if (voteCommand != null) {
            VoteCommand executor = new VoteCommand(this);
            voteCommand.setExecutor(executor);
            voteCommand.setTabCompleter(executor);
        }

        Plugin placeholderApi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (placeholderApi != null && placeholderApi.isEnabled()) {
            new VotePlaceholderExpansion(this).register();
        }

        getLogger().info("ElectionVote enabled.");
    }

    public VoteService getVoteService() {
        return voteService;
    }

    public VoteMenu getVoteMenu() {
        return voteMenu;
    }

    public VoteDatabase getVoteDatabase() {
        return voteDatabase;
    }

    public NamespacedKey getCandidateItemKey() {
        return candidateItemKey;
    }

    public ItemStack createVotingBlockItem(String ownerName) {
        String resolvedOwner = (ownerName == null || ownerName.isBlank())
                ? getConfig().getString("voting-block.default-head-owner", "deadfier")
                : ownerName;

        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(resolvedOwner);
        meta.setOwningPlayer(offlinePlayer);
        meta.setDisplayName(TextUtil.colorize(getConfig().getString("voting-block.item-name", "&6Блок голосования")));
        List<String> lore = getConfig().getStringList("voting-block.item-lore");
        meta.setLore(TextUtil.colorize(lore));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(votingBlockItemKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(textureOwnerKey, PersistentDataType.STRING, resolvedOwner);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isVotingBlockItem(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType() != Material.PLAYER_HEAD || !itemStack.hasItemMeta()) {
            return false;
        }
        return itemStack.getItemMeta().getPersistentDataContainer().has(votingBlockItemKey, PersistentDataType.BYTE);
    }

    public String getTextureOwner(ItemStack itemStack) {
        if (itemStack == null || !itemStack.hasItemMeta()) {
            return getConfig().getString("voting-block.default-head-owner", "deadfier");
        }
        return itemStack.getItemMeta().getPersistentDataContainer().getOrDefault(
                textureOwnerKey,
                PersistentDataType.STRING,
                getConfig().getString("voting-block.default-head-owner", "deadfier")
        );
    }

    public boolean isVotingBlock(Block block) {
        if (block == null || (block.getType() != Material.PLAYER_HEAD && block.getType() != Material.PLAYER_WALL_HEAD)) {
            return false;
        }
        if (!(block.getState() instanceof Skull skull)) {
            return false;
        }
        return skull.getPersistentDataContainer().has(placedVotingBlockKey, PersistentDataType.BYTE);
    }

    public void markVotingBlock(Block block, String ownerName) {
        if (!(block.getState() instanceof Skull skull)) {
            return;
        }

        String resolvedOwner = (ownerName == null || ownerName.isBlank())
                ? getConfig().getString("voting-block.default-head-owner", "deadfier")
                : ownerName;

        skull.getPersistentDataContainer().set(placedVotingBlockKey, PersistentDataType.BYTE, (byte) 1);
        skull.getPersistentDataContainer().set(textureOwnerKey, PersistentDataType.STRING, resolvedOwner);
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(resolvedOwner);
        skull.setOwningPlayer(offlinePlayer);
        skull.update(true, false);
        ensureVotingNametag(block);
    }

    public void ensureVotingNametag(Block block) {
        if (!(block.getState() instanceof Skull skull)) {
            return;
        }

        String existingUuid = skull.getPersistentDataContainer().get(nametagUuidKey, PersistentDataType.STRING);
        if (existingUuid != null) {
            Entity existing = findEntity(block, existingUuid);
            if (existing instanceof ArmorStand armorStand && !armorStand.isDead()) {
                return;
            }
        }

        Location location = block.getLocation().add(0.5, getConfig().getDouble("voting-block.name-tag-height", 1.35), 0.5);
        ArmorStand armorStand = (ArmorStand) block.getWorld().spawnEntity(location, EntityType.ARMOR_STAND);
        armorStand.setVisible(false);
        armorStand.setGravity(false);
        armorStand.setMarker(true);
        armorStand.setSmall(true);
        armorStand.setInvulnerable(true);
        armorStand.setPersistent(true);
        armorStand.setCustomNameVisible(true);
        armorStand.setCustomName(TextUtil.colorize(getConfig().getString("voting-block.name-tag", "&eВыбери главу")));
        armorStand.getPersistentDataContainer().set(nametagMarkerKey, PersistentDataType.BYTE, (byte) 1);

        skull.getPersistentDataContainer().set(nametagUuidKey, PersistentDataType.STRING, armorStand.getUniqueId().toString());
        skull.update(true, false);
    }

    public void removeVotingNametag(Block block) {
        if (!(block.getState() instanceof Skull skull)) {
            return;
        }

        String uuid = skull.getPersistentDataContainer().get(nametagUuidKey, PersistentDataType.STRING);
        if (uuid == null) {
            return;
        }

        Entity entity = findEntity(block, uuid);
        if (entity != null) {
            entity.remove();
        }
        skull.getPersistentDataContainer().remove(nametagUuidKey);
        skull.update(true, false);
    }

    private Entity findEntity(Block block, String uuidString) {
        try {
            UUID uuid = UUID.fromString(uuidString);
            for (Entity entity : block.getWorld().getNearbyEntities(block.getLocation().add(0.5, 0.5, 0.5), 2, 3, 2)) {
                if (entity.getUniqueId().equals(uuid)) {
                    return entity;
                }
            }
        } catch (IllegalArgumentException ignored) {
        }
        return null;
    }

    public boolean isVotingNametag(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(nametagMarkerKey, PersistentDataType.BYTE);
    }
}
