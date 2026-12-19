package dk.ceti.jdentifiers.debug;

import dk.ceti.jdentifiers.id.LID;

import java.time.Instant;
import java.util.Objects;

/**
 * A 32-bit k-sortable LID split into hours since the LID epoch and counter.
 *
 * @param lid      the identifier
 * @param lidEpoch the epoch of the generator that minted it
 */
public record DecodedLID(LID<?> lid, Instant lidEpoch) implements Decoded {

    private static final long HOUR_MS = 3_600_000L;

    /**
     * Checks the arguments.
     *
     * @throws NullPointerException if an argument is null
     */
    public DecodedLID {
        Objects.requireNonNull(lid, "lid");
        Objects.requireNonNull(lidEpoch, "lidEpoch");
    }

    /**
     * Returns the whole hours since the LID epoch.
     *
     * @return the 20-bit timestamp
     */
    public long hours() {
        return Integer.toUnsignedLong(lid.asInt()) >>> Layout.LID_COUNTER_BITS;
    }

    /**
     * Returns the start of the hour the timestamp stands for.
     *
     * @return the timestamp as an instant
     */
    public Instant instant() {
        return lidEpoch.plusMillis(hours() * HOUR_MS);
    }

    /**
     * Returns the per-hour counter.
     *
     * @return the 12-bit counter
     */
    public int counter() {
        return lid.asInt() & ((1 << Layout.LID_COUNTER_BITS) - 1);
    }

    @Override
    public String explain() {
        int bits = lid.asInt();
        StringBuilder sb = new StringBuilder()
            .append("LID ").append(lid).append('\n')
            .append("  signed ").append(bits).append(" (INTEGER)")
            .append("   unsigned ").append(Integer.toUnsignedString(bits)).append('\n')
            .append("  k-sortable (epoch ").append(lidEpoch).append(')');
        new Fields()
            .add("timestamp", Layout.LID_TIMESTAMP_BITS, hours() + " hours   " + Fields.format(instant()))
            .add("counter", Layout.LID_COUNTER_BITS, Integer.toString(counter()))
            .appendTo(sb);
        return sb.toString();
    }
}
