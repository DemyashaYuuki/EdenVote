package com.demyasha.electionvote.service;

import java.util.List;

public record RunoffResult(boolean success, String message, List<Candidate> selectedCandidates) {
}
