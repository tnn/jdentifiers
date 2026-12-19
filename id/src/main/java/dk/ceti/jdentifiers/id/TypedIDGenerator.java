package dk.ceti.jdentifiers.id;

import java.util.Objects;

/**
 * Generates identifiers for a single entity type {@code T}.
 *
 * <p>Unlike {@link IDGenerator}, whose methods are generic and can mint identifiers for any entity type,
 * a {@code TypedIDGenerator<User>} can only produce {@code ID<User>}, {@code LID<User>} and {@code GID<User>}.
 * Inject one per entity type to make minting the wrong type a compile error.
 *
 * <p>Use {@link TypedIDGeneratorFactory} for k-sortable generators with per-type counters, or
 * {@link #of(IDGenerator)} to bind an existing generator to a type.
 *
 * @param <T> the entity type
 * @see TypedIDGeneratorFactory
 */
public interface TypedIDGenerator<T extends IDAble> {

    /**
     * Generates a new 64-bit identifier.
     *
     * @return a new ID
     */
    ID<T> identifier();

    /**
     * Generates a new 32-bit local identifier.
     *
     * @return a new LID
     */
    LID<T> localIdentifier();

    /**
     * Generates a new 128-bit global identifier.
     *
     * @return a new GID
     */
    GID<T> globalIdentifier();

    /**
     * Binds an existing generator to entity type {@code T}.
     *
     * <p>This only adds the compile-time type binding. The returned generator shares the delegate's counters and
     * locks with every other user of the delegate. Typical uses are {@code of(new RandomIDGenerator())} for types
     * whose identifiers must not be predictable, and {@code of(new KSortableIDGenerator())} in tests.
     *
     * @param delegate the generator to delegate to
     * @param <T>      the entity type
     * @return a generator producing only {@code T}-typed identifiers
     */
    static <T extends IDAble> TypedIDGenerator<T> of(IDGenerator delegate) {
        Objects.requireNonNull(delegate, "delegate");
        return new TypedIDGenerator<>() {
            @Override
            public ID<T> identifier() {
                return delegate.identifier();
            }

            @Override
            public LID<T> localIdentifier() {
                return delegate.localIdentifier();
            }

            @Override
            public GID<T> globalIdentifier() {
                return delegate.globalIdentifier();
            }

            @Override
            public String toString() {
                return "TypedIDGenerator[" + delegate + "]";
            }
        };
    }
}
