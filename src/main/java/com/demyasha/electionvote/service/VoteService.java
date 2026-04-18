package com.demyasha.electionvote.service;

import com.demyasha.electionvote.data.VoteDatabase;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class VoteService {
    private final JavaPlugin plugin;
    private final VoteDatabase database;
    private final File stateFile;
    private YamlConfiguration stateConfig;
    private int currentRound;
    private List<Candidate> configuredCandidates;
    private List<Candidate> activeCandidates;

    public VoteService(JavaPlugin plugin, VoteDatabase database) {
        this.plugin = plugin;
        this.database = database;
        this.stateFile = new File(plugin.getDataFolder(), "state.yml");
    }

    public void initialize() {
        this.configuredCandidates = loadConfiguredCandidates();
        loadState();
    }

    public synchronized List<Candidate> getConfiguredCandidates() {
        return List.copyOf(configuredCandidates);
    }

    public synchronized List<Candidate> getActiveCandidates() {
        return List.copyOf(activeCandidates);
    }

    public synchronized int getCurrentRound() {
        return currentRound;
    }

    public synchronized boolean hasVoted(UUID uuid) {
        return database.hasVoted(uuid, currentRound);
    }

    public synchronized Optional<String> getPlayerVote(UUID uuid) {
        return database.getVoteCandidate(uuid, currentRound);
    }

    public synchronized boolean castVote(Player player, String candidateName) {
        if (hasVoted(player.getUniqueId())) {
            return false;
        }
        boolean active = activeCandidates.stream().anyMatch(candidate -> candidate.name().equalsIgnoreCase(candidateName));
        if (!active) {
            return false;
        }
        return database.castVote(player, candidateName, currentRound);
    }

    public synchronized VoteStats getStats() {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        for (Candidate candidate : configuredCandidates) {
            raw.put(candidate.name(), new ArrayList<>());
        }

        Map<String, List<String>> databaseMap = database.getVotersByCandidate(currentRound);
        for (Map.Entry<String, List<String>> entry : databaseMap.entrySet()) {
            raw.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }

        int total = database.countVotes(currentRound);
        return new VoteStats(currentRound, total, raw);
    }

    public synchronized Optional<Candidate> findCandidate(String name) {
        return configuredCandidates.stream()
                .filter(candidate -> candidate.name().equalsIgnoreCase(name))
                .findFirst();
    }

    public synchronized RunoffResult startAutomaticRunoff() {
        if (activeCandidates.size() <= 2) {
            return new RunoffResult(false, "Сейчас уже активны только два кандидата.", List.of());
        }

        VoteStats stats = getStats();
        List<Candidate> selected = configuredCandidates.stream()
                .sorted(Comparator
                        .<Candidate>comparingInt(candidate -> stats.votersByCandidate().getOrDefault(candidate.name(), List.of()).size())
                        .reversed()
                        .thenComparingInt(candidate -> configuredCandidates.indexOf(candidate)))
                .limit(2)
                .toList();

        if (selected.size() < 2) {
            return new RunoffResult(false, "Для второго тура нужно минимум два кандидата.", List.of());
        }

        currentRound++;
        activeCandidates = new ArrayList<>(selected);
        database.clearCurrentVotes();
        saveState();

        return new RunoffResult(true,
                "Запущен второй тур. Активные кандидаты: " + selected.stream().map(Candidate::name).collect(Collectors.joining(", ")),
                selected);
    }

    public synchronized void reloadFromConfig() {
        configuredCandidates = loadConfiguredCandidates();
        Set<String> validNames = configuredCandidates.stream().map(Candidate::name).collect(Collectors.toCollection(LinkedHashSet::new));
        List<Candidate> revalidatedActive = activeCandidates.stream()
                .filter(candidate -> validNames.contains(candidate.name()))
                .map(candidate -> findCandidate(candidate.name()).orElse(candidate))
                .toList();

        if (revalidatedActive.isEmpty()) {
            activeCandidates = new ArrayList<>(configuredCandidates);
        } else {
            activeCandidates = new ArrayList<>(revalidatedActive);
        }
        saveState();
    }

    private List<Candidate> loadConfiguredCandidates() {
        List<Candidate> candidates = new ArrayList<>();
        List<Map<?, ?>> list = plugin.getConfig().getMapList("candidates");
        for (Map<?, ?> rawCandidate : list) {
            Object nameObj = rawCandidate.get("name");
            if (nameObj == null) {
                continue;
            }
            String name = String.valueOf(nameObj).trim();
            if (name.isEmpty()) {
                continue;
            }
            Object displayObj = rawCandidate.containsKey("display") ? rawCandidate.get("display") : name;
            String displayName = String.valueOf(displayObj);
            candidates.add(new Candidate(name, displayName));
        }
        return candidates;
    }

    private void loadState() {
        if (!stateFile.exists()) {
            stateConfig = new YamlConfiguration();
            currentRound = 1;
            activeCandidates = new ArrayList<>(configuredCandidates);
            saveState();
            return;
        }

        stateConfig = YamlConfiguration.loadConfiguration(stateFile);
        currentRound = Math.max(1, stateConfig.getInt("round", 1));
        List<String> activeNames = stateConfig.getStringList("active-candidates");
        activeCandidates = activeNames.stream()
                .map(this::findCandidate)
                .flatMap(Optional::stream)
                .collect(Collectors.toCollection(ArrayList::new));

        if (activeCandidates.isEmpty()) {
            activeCandidates = new ArrayList<>(configuredCandidates);
            saveState();
        }
    }

    private void saveState() {
        if (stateConfig == null) {
            stateConfig = new YamlConfiguration();
        }
        stateConfig.set("round", currentRound);
        stateConfig.set("active-candidates", activeCandidates.stream().map(Candidate::name).toList());
        try {
            stateConfig.save(stateFile);
        } catch (IOException exception) {
            plugin.getLogger().severe("Failed to save election state: " + exception.getMessage());
        }
    }
}
