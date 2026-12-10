package cz.mzk.vera.watchlists;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import cz.mzk.vera.events.EventInput;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// WATCH-audience: resolve recipients in bulk and keep the result briefly between match jobs.
@Component
public final class WatchlistAudiences {
    private static final Duration MAX_AGE = Duration.ofSeconds(60);
    private final WatchlistQueries watchlists;
    private final Clock clock;
    private Instant loadedAt;
    private Map<String, Audience> audiences = Map.of();
    private Map<String, String> accessFingerprints = Map.of();

    public WatchlistAudiences(WatchlistQueries watchlists, Clock clock) {
        this.watchlists = watchlists;
        this.clock = clock;
    }

    public synchronized Map<String, Audience> byWatchlist() {
        if (loadedAt == null || loadedAt.plus(MAX_AGE).isBefore(clock.instant())) {
            Map<String, Set<String>> resolved = new HashMap<>();
            Map<String, Map<String, Object>> summaryById = new HashMap<>();
            WatchlistQueries.OpenableSnapshot snapshot = watchlists.openableSnapshot();
            snapshot.byUser().forEach((userId, userWatchlists) -> userWatchlists.forEach(summary -> {
                        String id = (String) summary.get("id");
                        resolved.computeIfAbsent(id, ignored -> new HashSet<>()).add(userId);
                        summaryById.putIfAbsent(id, summary);
                    }));
            Map<String, Audience> immutable = new HashMap<>();
            resolved.forEach((id, users) -> immutable.put(id,
                    new Audience(summaryById.get(id), Set.copyOf(users), snapshot.fingerprints())));
            audiences = Map.copyOf(immutable);
            accessFingerprints = snapshot.fingerprints();
            loadedAt = clock.instant();
        }
        return audiences;
    }

    public synchronized void invalidate() {
        loadedAt = null;
        audiences = Map.of();
        accessFingerprints = Map.of();
    }

    @EventListener
    public void invalidateForAccessChange(EventInput event) {
        if (Set.of("user", "group", "role", "custody", "category", "project").contains(event.subjectKind())) {
            invalidate();
        }
    }

    public synchronized Map<String, String> accessFingerprints() {
        byWatchlist();
        return accessFingerprints;
    }

    public record Audience(Map<String, Object> summary, Set<String> userIds,
            Map<String, String> fingerprints) { }
}
