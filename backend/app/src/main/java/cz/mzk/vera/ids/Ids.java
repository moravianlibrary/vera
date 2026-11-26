package cz.mzk.vera.ids;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public final class Ids {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static Clock clock = Clock.systemUTC();
    private static long lastMillis = -1;
    private static int randA;
    private static long randB;

    public Ids(Clock clock) {
        Ids.clock = clock;
    }

    public static synchronized String next() {
        long now = clock.millis();
        if (now > lastMillis) {
            lastMillis = now;
            randA = RANDOM.nextInt(1 << 12);
            randB = RANDOM.nextLong() & 0x3fffffffffffffffL;
        } else if (++randA >= 1 << 12) {
            randA = 0;
            randB = (randB + 1) & 0x3fffffffffffffffL;
            if (randB == 0) lastMillis++;
        }
        long most = ((lastMillis & 0xffffffffffffL) << 16) | 0x7000L | randA;
        long least = 0x8000000000000000L | randB;
        return new UUID(most, least).toString();
    }
}
