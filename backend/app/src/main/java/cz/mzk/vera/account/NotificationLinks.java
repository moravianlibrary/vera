package cz.mzk.vera.account;

import static cz.mzk.vera.db.tables.Tables.NOTIFICATION_TOKENS;

import cz.mzk.vera.session.SessionFilter;
import cz.mzk.vera.web.PublicUrl;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.UUID;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

@Component
public final class NotificationLinks {
    private final Clock clock;
    private final PublicUrl publicUrl;

    public NotificationLinks(Clock clock, PublicUrl publicUrl) {
        this.clock = clock;
        this.publicUrl = publicUrl;
    }

    public String issue(DSLContext tx, String userId, String hookId, String watchlistId) {
        String token = newToken();
        store(tx, token, userId, hookId, watchlistId);
        return url(token);
    }

    public String newToken() {
        return UUID.randomUUID().toString();
    }

    public void store(DSLContext tx, String token, String userId, String hookId, String watchlistId) {
        var now = clock.instant();
        tx.insertInto(NOTIFICATION_TOKENS).set(NOTIFICATION_TOKENS.TOKEN_HASH, SessionFilter.hashOf(token))
                .set(NOTIFICATION_TOKENS.USER_ID, userId).set(NOTIFICATION_TOKENS.HOOK_ID, hookId)
                .set(NOTIFICATION_TOKENS.WATCHLIST_ID, watchlistId)
                .set(NOTIFICATION_TOKENS.CREATED_AT, now.atOffset(ZoneOffset.UTC))
                .set(NOTIFICATION_TOKENS.EXPIRES_AT, now.plus(Duration.ofDays(30)).atOffset(ZoneOffset.UTC))
                .execute();
    }

    public String url(String token) {
        return publicUrl.value().replaceAll("/+$", "") + "/email-notifications/" + token;
    }
}
