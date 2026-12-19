package dk.ceti.jdentifiers.debug;

import dk.ceti.jdentifiers.id.KSortableIDGenerator;
import dk.ceti.jdentifiers.id.TypedIDGeneratorFactory;

import java.time.Instant;
import java.util.Objects;

/**
 * The generator configuration needed to decode a k-sortable identifier, which the identifier itself does not carry
 * (ADR-004).
 *
 * <p>An {@code ID} is laid out as {@code [42-bit timestamp | node | slot | counter]}, where the node, slot and counter
 * share the low 22 bits. The slot is only present for identifiers from a {@link TypedIDGeneratorFactory}. A
 * {@code LID} is {@code [20-bit hours since lidEpoch | 12-bit counter]}.
 *
 * @param nodeBits bits for the node ID
 * @param typeBits bits for the type slot, 0 when the identifier is not from a typed generator
 * @param lidEpoch the epoch LID hours are counted from
 */
public record Layout(int nodeBits, int typeBits, Instant lidEpoch) {

    /** The fixed epoch of 64-bit IDs (ADR-005), also the default LID epoch. */
    public static final Instant EPOCH = Instant.ofEpochMilli(1_577_836_800_000L);

    /** The layout of a {@link KSortableIDGenerator} built with its defaults. */
    public static final Layout DEFAULT = new Layout(10, 0, EPOCH);

    static final int ID_TIMESTAMP_BITS = 42;
    static final int ID_PAYLOAD_BITS = 22;
    static final int LID_TIMESTAMP_BITS = 20;
    static final int LID_COUNTER_BITS = 12;
    static final int GID_TIMESTAMP_BITS = 48;
    static final int GID_RAND_A_BITS = 12;
    static final int GID_RAND_B_BITS = 62;

    /**
     * Validates the layout.
     *
     * @throws IllegalArgumentException if a bit count is negative or node and type bits exceed 22
     */
    public Layout {
        Objects.requireNonNull(lidEpoch, "lidEpoch");
        if (nodeBits < 0 || typeBits < 0 || nodeBits + typeBits > ID_PAYLOAD_BITS) {
            throw new IllegalArgumentException("node bits (" + nodeBits + ") and type bits (" + typeBits
                + ") must be non-negative and add up to at most " + ID_PAYLOAD_BITS);
        }
    }

    /**
     * Returns the layout of the identifiers a generator mints.
     *
     * @param generator the generator
     * @return its node bits and LID epoch, with no type slot
     */
    public static Layout of(KSortableIDGenerator generator) {
        return new Layout(generator.nodeBits(), 0, Instant.ofEpochMilli(generator.lidEpochMs()));
    }

    /**
     * Returns the layout of the IDs a typed generator factory mints, assuming the default LID epoch.
     *
     * @param factory the factory
     * @return its base node bits and type bits
     */
    public static Layout of(TypedIDGeneratorFactory factory) {
        return new Layout(factory.nodeBits() - factory.typeBits(), factory.typeBits(), EPOCH);
    }

    /**
     * Returns the counter bits of an ID: what is left of the 22 payload bits after the node and slot.
     *
     * @return the counter bits
     */
    public int counterBits() {
        return ID_PAYLOAD_BITS - nodeBits - typeBits;
    }
}
