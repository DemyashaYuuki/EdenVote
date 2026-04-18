package com.demyasha.electionvote.service;

import java.util.List;
import java.util.Map;

public record VoteStats(int round, int totalVotes, Map<String, List<String>> votersByCandidate) {
}
