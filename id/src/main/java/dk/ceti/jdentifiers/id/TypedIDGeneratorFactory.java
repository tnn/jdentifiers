package dk.ceti.jdentifiers.id;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Creates k-sortable {@link TypedIDGenerator}s with independent counters and locks per entity type.
 *
 * <p>Each entity type gets its own {@link KSortableIDGenerator}, so busy types no longer exhaust the shared
 * 4,096-per-hour LID counter or contend on the same lock as unrelated types. To keep 64-bit identifiers of
 * different types from colliding, each type is assigned a <em>slot</em> that is appended to the node ID:
 *
 * <pre>
 * [42-bit timestamp | node (n bits) | slot (k bits) | counter (22 - n - k bits)]
 * </pre>
 *
 * <p>Within one process every type has a distinct node value, so two {@link ID}s of different types never share a
 * {@code long} value. {@link GID}s remain unique through their random bits. {@link LID} has no node field: each type
 * has its own hourly LID counter, so LID values repeat across types by design.
 *
 * <p>The type bits are taken from the counter: with the default {@code NodeIdStrategies.auto(10)} and
 * {@code typeBits(4)}, each type can mint 256 identifiers per millisecond per node before blocking until the next
 * millisecond. The timestamp bits and epoch are unchanged, so typed identifiers sort by time together with
 * identifiers from any other {@code KSortableIDGenerator}.
 *
 * <p>Slots are assigned 0, 1, 2, … in the order types are first requested. The order may differ between restarts;
 * that is safe because identifiers minted after a restart have later timestamps.
 *
 * <p><strong>Create one factory per process</strong>, typically as a singleton in your IoC container. Two factories
 * with the same node ID hand out the same slots and produce colliding identifiers.
 * Likewise, do not mint {@code ID}s from a plain {@code KSortableIDGenerator} with the same node ID in the same
 * process: its counter values overlap the slot bits, so its identifiers collide with those of the typed generators.
 *
 * <pre>{@code
 * TypedIDGeneratorFactory factory = TypedIDGeneratorFactory.builder(KSortableIDGenerator.builder())
 *         .typeBits(4)
 *         .build();
 * TypedIDGenerator<User> users = factory.forType(User.class);
 * }</pre>
 *
 * <p>This class is thread-safe.
 */
public final class TypedIDGeneratorFactory {

    static final int DEFAULT_TYPE_BITS = 4;
    private static final int MAX_NODE_BITS = KSortableIDGenerator.ID_PAYLOAD_BITS - 1;

    private final KSortableIDGenerator.Builder base;
    private final int typeBits;
    private final int nodeBits;
    private final int nodeId;
    private final int maxTypes;
    private final Map<Class<?>, TypedIDGenerator<?>> generators = new ConcurrentHashMap<>();
    private final Object slotLock = new Object();
    private int nextSlot;

    private TypedIDGeneratorFactory(KSortableIDGenerator.Builder base, int typeBits,
                                    int nodeBits, int nodeId
    ) {
        this.base = base;
        this.typeBits = typeBits;
        this.nodeBits = nodeBits;
        this.nodeId = nodeId;
        this.maxTypes = 1 << typeBits;
    }

    /**
     * Returns a builder that derives its clock, node ID, LID epoch and LID overflow policy from {@code base}.
     *
     * <p>{@code base} is copied immediately; later changes to it do not affect the factory.
     *
     * @param base the generator configuration shared by all types
     * @return a new builder
     */
    public static Builder builder(KSortableIDGenerator.Builder base) {
        return new Builder(Objects.requireNonNull(base, "base").copy());
    }

    /**
     * Returns the generator for {@code type}, creating it on first request.
     *
     * <p>Repeated calls with the same class return the same instance, so every caller minting identifiers for a
     * type shares one counter.
     *
     * @param type the entity type
     * @param <T>  the entity type
     * @return the generator for {@code type}
     * @throws IllegalStateException if all {@code 2^typeBits} slots are already assigned to other types
     */
    @SuppressWarnings("unchecked")
    public <T extends IDAble> TypedIDGenerator<T> forType(Class<T> type) {
        Objects.requireNonNull(type, "type");
        TypedIDGenerator<?> existing = generators.get(type);
        if (existing != null) {
            return (TypedIDGenerator<T>) existing;
        }
        synchronized (slotLock) {
            existing = generators.get(type);
            if (existing != null) {
                return (TypedIDGenerator<T>) existing;
            }
            if (nextSlot >= maxTypes) {
                throw new IllegalStateException(
                    "All " + maxTypes + " type slots are in use (typeBits=" + typeBits + "); cannot add "
                        + type.getName() + ". Increase typeBits.");
            }
            int slot = nextSlot++;
            TypedIDGenerator<T> generator = TypedIDGenerator.of(base.copy()
                .nodeId(NodeIdStrategies.of(nodeBits, (nodeId << typeBits) | slot))
                .build());
            generators.put(type, generator);
            return generator;
        }
    }

    /**
     * Returns the number of bits reserved for the type slot.
     *
     * @return type bits
     */
    public int typeBits() {
        return typeBits;
    }

    /**
     * Returns the total node bits of the generated identifiers: the base node bits plus {@link #typeBits()}.
     *
     * @return node bits including the type slot
     */
    public int nodeBits() {
        return nodeBits;
    }

    /**
     * Builder for {@link TypedIDGeneratorFactory}.
     */
    public static final class Builder {
        private final KSortableIDGenerator.Builder base;
        private int typeBits = DEFAULT_TYPE_BITS;

        private Builder(KSortableIDGenerator.Builder base) {
            this.base = base;
        }

        /**
         * Sets the number of bits reserved for the type slot, allowing {@code 2^typeBits} entity types.
         * Defaults to 4 (16 types).
         *
         * @param typeBits bits for the type slot, in [1, 20]
         * @return this builder
         * @throws IllegalArgumentException if {@code typeBits} is outside [1, 20]
         */
        public Builder typeBits(int typeBits) {
            if (typeBits < 1 || typeBits > MAX_NODE_BITS - 1) {
                throw new IllegalArgumentException(
                    "typeBits must be in [1, " + (MAX_NODE_BITS - 1) + "], got " + typeBits);
            }
            this.typeBits = typeBits;
            return this;
        }

        /**
         * Resolves the base node ID and creates the factory.
         *
         * @return a new factory
         * @throws IllegalArgumentException if the base node ID is out of range for its bits, or the base node bits
         *                                  plus {@code typeBits} exceed 21
         */
        public TypedIDGeneratorFactory build() {
            NodeIdSupplier supplier = base.nodeIdSupplierOrDefault();
            int baseBits = supplier.nodeBits();
            int baseNodeId = supplier.nodeId();
            if (baseBits < 1 || baseBits > MAX_NODE_BITS - 1) {
                throw new IllegalArgumentException(
                    "base node bits must be in [1, " + (MAX_NODE_BITS - 1) + "], got " + baseBits);
            }
            if (baseNodeId < 0 || baseNodeId >= 1 << baseBits) {
                throw new IllegalArgumentException(
                    "base nodeId must be in [0, " + ((1 << baseBits) - 1) + "] for " + baseBits
                        + " node bits, got " + baseNodeId);
            }
            int total = baseBits + typeBits;
            if (total > MAX_NODE_BITS) {
                throw new IllegalArgumentException(
                    "node bits (" + baseBits + ") + typeBits (" + typeBits + ") must be at most "
                        + MAX_NODE_BITS + ", got " + total);
            }
            return new TypedIDGeneratorFactory(base.copy(), typeBits, total, baseNodeId);
        }
    }
}
