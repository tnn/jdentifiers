package dk.ceti.jdentifiers.cli;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Returns the given instants in turn, one per read, so a generator's output can be reproduced in another
 * implementation. A generator reads the clock once per identifier, and again while it waits for the next millisecond
 * after its counter runs out.
 */
final class ScriptedClock extends Clock {

    private final long[] millis;
    private int next;

    ScriptedClock(List<Long> millis) {
        this.millis = millis.stream().mapToLong(Long::longValue).toArray();
    }

    @Override
    public long millis() {
        if (next >= millis.length) {
            throw new IllegalStateException("the generator read the clock more often than --clock gives values ("
                + millis.length + ")");
        }
        return millis[next++];
    }

    @Override
    public Instant instant() {
        return Instant.ofEpochMilli(millis());
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        throw new UnsupportedOperationException();
    }
}
