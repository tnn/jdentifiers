package dk.ceti.jdentifiers.debug;

import dk.ceti.jdentifiers.id.ID;

import java.time.Instant;
import java.util.Objects;

/**
 * A 64-bit k-sortable ID split into timestamp, node, type slot and counter.
 *
 * @param id     the identifier
 * @param layout the configuration of the generator that minted it
 */
public record DecodedID(ID<?> id, Layout layout) implements Decoded {

    /**
     * Checks the arguments.
     *
     * @throws NullPointerException if an argument is null
     */
    public DecodedID {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(layout, "layout");
    }

    /**
     * Returns the milliseconds since the ID epoch.
     *
     * @return the 42-bit timestamp
     */
    public long timestamp() {
        return id.asLong() >>> Layout.ID_PAYLOAD_BITS;
    }

    /**
     * Returns the instant the timestamp stands for.
     *
     * @return the timestamp as an instant
     */
    public Instant instant() {
        return Layout.EPOCH.plusMillis(timestamp());
    }

    /**
     * Returns the node ID.
     *
     * @return the node field
     */
    public long node() {
        return field(layout.counterBits() + layout.typeBits(), layout.nodeBits());
    }

    /**
     * Returns the type slot, 0 when the layout has no type bits.
     *
     * @return the slot field
     */
    public long slot() {
        return field(layout.counterBits(), layout.typeBits());
    }

    /**
     * Returns the per-millisecond counter.
     *
     * @return the counter field
     */
    public long counter() {
        return field(0, layout.counterBits());
    }

    private long field(int shift, int bits) {
        return (id.asLong() >>> shift) & ((1L << bits) - 1);
    }

    @Override
    public String explain() {
        long bits = id.asLong();
        StringBuilder sb = new StringBuilder()
            .append("ID ").append(id).append('\n')
            .append("  signed ").append(bits).append(" (BIGINT)")
            .append("   unsigned ").append(Long.toUnsignedString(bits))
            .append("   base64 ").append(id.toBase64String()).append('\n')
            .append("  k-sortable (epoch ").append(Layout.EPOCH)
            .append(", ").append(layout.nodeBits()).append(" node bits");
        if (layout.typeBits() > 0) {
            sb.append(", ").append(layout.typeBits()).append(" type bits");
        }
        sb.append(')');

        Fields fields = new Fields()
            .add("timestamp", Layout.ID_TIMESTAMP_BITS,
                timestamp() + " ms   " + Fields.format(instant()));
        if (layout.nodeBits() > 0) {
            fields.add("node", layout.nodeBits(), Long.toString(node()));
        }
        if (layout.typeBits() > 0) {
            fields.add("slot", layout.typeBits(), Long.toString(slot()));
        }
        fields.add("counter", layout.counterBits(), Long.toString(counter()));
        fields.appendTo(sb);
        return sb.toString();
    }
}
