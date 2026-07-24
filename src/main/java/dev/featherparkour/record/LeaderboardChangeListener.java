package dev.featherparkour.record;

import java.util.List;
import java.util.UUID;

/** Receives main-thread leaderboard cache changes. */
@FunctionalInterface
public interface LeaderboardChangeListener {
    /** Called after one course's cached top entries have been replaced. */
    void leaderboardChanged(UUID courseId, List<LeaderboardEntry> entries);
}
