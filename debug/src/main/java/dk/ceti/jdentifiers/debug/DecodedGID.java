package dk.ceti.jdentifiers.debug;

import dk.ceti.jdentifiers.id.GID;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A 128-bit GID split into the UUID version and variant and, for version 7, timestamp, counter and random bits.
 *
 * @param gid the identifier
 */
public record DecodedGID(GID<?> gid) implements Decoded {

    private static final int VERSION_7 = 7;
    private static final int RFC_VARIANT = 2;

    /**
     * Checks the argument.
     *
     * @throws NullPointerException if {@code gid} is null
     */
    public DecodedGID {
        Objects.requireNonNull(gid, "gid");
    }

    /**
     * Returns the UUID version.
     *
     * @return the version, 7 for time-ordered and 4 for random GIDs
     */
    public int version() {
        return gid.asUUID().version();
    }

    /**
     * Returns whether the GID is a time-ordered UUIDv7, the only version with timestamp and counter fields.
     *
     * @return true for version 7
     */
    public boolean timeOrdered() {
        return version() == VERSION_7;
    }

    /**
     * Returns the Unix milliseconds of a version 7 GID.
     *
     * @return the 48-bit timestamp
     */
    public long timestamp() {
        return gid.asUUID().getMostSignificantBits() >>> (Long.SIZE - Layout.GID_TIMESTAMP_BITS);
    }

    /**
     * Returns the instant the timestamp of a version 7 GID stands for.
     *
     * @return the timestamp as an instant
     */
    public Instant instant() {
        return Instant.ofEpochMilli(timestamp());
    }

    /**
     * Returns {@code rand_a} of a version 7 GID, which {@code KSortableIDGenerator} uses as a counter.
     *
     * @return the 12-bit counter
     */
    public int counter() {
        return (int) (gid.asUUID().getMostSignificantBits() & ((1 << Layout.GID_RAND_A_BITS) - 1));
    }

    /**
     * Returns {@code rand_b} of a version 7 GID.
     *
     * @return the 62 random bits
     */
    public long randB() {
        return gid.asUUID().getLeastSignificantBits() & ((1L << Layout.GID_RAND_B_BITS) - 1);
    }

    @Override
    public String explain() {
        UUID uuid = gid.asUUID();
        StringBuilder sb = new StringBuilder()
            .append("GID ").append(gid).append('\n')
            .append("  hex ").append(gid.toHexString())
            .append("   msb ").append(uuid.getMostSignificantBits())
            .append("   lsb ").append(uuid.getLeastSignificantBits()).append('\n')
            .append("  version ").append(version())
            .append("   variant ").append(uuid.variant());
        if (uuid.variant() == RFC_VARIANT) {
            sb.append(" (RFC 9562)");
        }
        if (timeOrdered()) {
            new Fields()
                .add("timestamp", Layout.GID_TIMESTAMP_BITS, timestamp() + " ms   " + Fields.format(instant()))
                .add("counter", Layout.GID_RAND_A_BITS, counter() + " (rand_a)")
                .add("rand_b", Layout.GID_RAND_B_BITS, String.format("0x%016x", randB()))
                .appendTo(sb);
        }
        return sb.toString();
    }
}
