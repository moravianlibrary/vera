package cz.mzk.vera.watchlists;

import cz.mzk.vera.account.NotificationWatchlists;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
final class WatchlistNotificationLinks implements NotificationWatchlists {
    private final WatchlistQueries queries;

    WatchlistNotificationLinks(WatchlistQueries queries) {
        this.queries = queries;
    }

    @Override
    public String visibleName(String userId, String watchlistId) {
        Map<String, Object> watchlist = queries.find(userId, watchlistId, false);
        return watchlist == null ? null : (String) watchlist.get("name");
    }

    @Override
    public void stopDelivery(String userId, String watchlistId) {
        queries.stopDelivery(userId, watchlistId);
    }
}
