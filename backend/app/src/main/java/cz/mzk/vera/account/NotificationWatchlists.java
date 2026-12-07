package cz.mzk.vera.account;

// WATCH-manage-link: what a watchlist's manage link may read and change, provided by the watchlists
// module so that account does not depend on it.
public interface NotificationWatchlists {
    // The watchlist's name, or null when the person no longer sees it.
    String visibleName(String userId, String watchlistId);

    // Turns the person's notifications for that watchlist off on every channel and browser push.
    void stopDelivery(String userId, String watchlistId);
}
