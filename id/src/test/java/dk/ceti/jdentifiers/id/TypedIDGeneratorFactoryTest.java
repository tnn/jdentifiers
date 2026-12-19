package dk.ceti.jdentifiers.id;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static dk.ceti.jdentifiers.id.KSortableIDGenerator.DEFAULT_EPOCH_MS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TypedIDGeneratorFactoryTest {

    private static final long FIRST_TYPE_FIRST_ID = 0x3a9802a000L;
    private static final long SECOND_TYPE_FIRST_ID = 0x3a9802a100L;

    private static Clock fixedAt(long offsetMs) {
        return Clock.fixed(Instant.ofEpochMilli(DEFAULT_EPOCH_MS + offsetMs), ZoneOffset.UTC);
    }

    private static KSortableIDGenerator.Builder base() {
        return KSortableIDGenerator.builder()
            .clock(fixedAt(60_000))
            .nodeId(NodeIdStrategies.of(10, 42));
    }

    private static TypedIDGeneratorFactory factory() {
        return TypedIDGeneratorFactory.builder(base()).typeBits(4).build();
    }

    @Test
    void first_type_first_id_literal() {
        assertEquals(FIRST_TYPE_FIRST_ID, factory().forType(User.class).identifier().asLong());
    }

    @Test
    void second_type_gets_slot_one_literal() {
        TypedIDGeneratorFactory factory = factory();
        factory.forType(User.class);

        assertEquals(SECOND_TYPE_FIRST_ID, factory.forType(Organization.class).identifier().asLong());
    }

    @Test
    void types_never_collide_in_same_ms() {
        TypedIDGeneratorFactory factory = factory();
        TypedIDGenerator<User> users = factory.forType(User.class);
        TypedIDGenerator<Organization> orgs = factory.forType(Organization.class);

        Set<Long> values = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            values.add(users.identifier().asLong());
            values.add(orgs.identifier().asLong());
        }

        assertEquals(400, values.size());
    }

    @Test
    void forType_returns_same_instance() {
        TypedIDGeneratorFactory factory = factory();

        assertSame(factory.forType(User.class), factory.forType(User.class));
    }

    @Test
    void forType_same_instance_across_threads() throws Exception {
        TypedIDGeneratorFactory factory = factory();
        int threads = 32;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<CompletableFuture<TypedIDGenerator<User>>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(CompletableFuture.supplyAsync(() -> {
                    awaitUninterruptibly(start);
                    return factory.forType(User.class);
                }, pool));
            }
            start.countDown();

            Set<TypedIDGenerator<User>> instances = new HashSet<>();
            for (var f : futures) {
                instances.add(f.get(10, TimeUnit.SECONDS));
            }
            assertEquals(1, instances.size());
        } finally {
            pool.shutdownNow();
        }

        assertEquals(SECOND_TYPE_FIRST_ID, factory.forType(Organization.class).identifier().asLong());
    }

    @Test
    void slot_exhaustion_throws() {
        TypedIDGeneratorFactory factory = TypedIDGeneratorFactory.builder(base()).typeBits(1).build();
        factory.forType(User.class);
        factory.forType(Organization.class);

        var e = assertThrows(IllegalStateException.class, () -> factory.forType(Third.class));
        assertTrue(e.getMessage().contains("typeBits"), e.getMessage());
    }

    @Test
    void build_rejects_too_many_bits() {
        var tooWide = TypedIDGeneratorFactory.builder(base().nodeId(NodeIdStrategies.of(18, 0))).typeBits(4);
        assertThrows(IllegalArgumentException.class, tooWide::build);

        var widest = TypedIDGeneratorFactory.builder(base().nodeId(NodeIdStrategies.of(17, 0))).typeBits(4).build();
        assertEquals(21, widest.nodeBits());
        widest.forType(User.class).identifier();
    }

    @Test
    void build_rejects_zero_type_bits() {
        assertThrows(IllegalArgumentException.class,
            () -> TypedIDGeneratorFactory.builder(base()).typeBits(0).build());
    }

    @Test
    void build_rejects_type_bits_that_overflow_node_bits() {
        assertThrows(IllegalArgumentException.class,
            () -> TypedIDGeneratorFactory.builder(base()).typeBits(Integer.MAX_VALUE).build());
    }

    @Test
    void build_rejects_node_id_out_of_range_for_base_bits() {
        var builder = TypedIDGeneratorFactory.builder(base().nodeId(customSupplier(10, 1 << 28)));

        assertThrows(IllegalArgumentException.class, builder::build);
    }

    @Test
    void build_rejects_zero_base_node_bits() {
        var builder = TypedIDGeneratorFactory.builder(base().nodeId(customSupplier(0, 0)));

        assertThrows(IllegalArgumentException.class, builder::build);
    }

    @Test
    void lids_of_different_types_repeat_by_design() {
        TypedIDGeneratorFactory factory = factory();

        assertEquals(
            factory.forType(User.class).localIdentifier().asInt(),
            factory.forType(Organization.class).localIdentifier().asInt());
    }

    private static NodeIdSupplier customSupplier(int nodeBits, int nodeId) {
        return new NodeIdSupplier() {
            @Override
            public int nodeBits() {
                return nodeBits;
            }

            @Override
            public int nodeId() {
                return nodeId;
            }
        };
    }

    @Test
    void base_mutation_after_builder_is_ignored() {
        KSortableIDGenerator.Builder base = base();
        TypedIDGeneratorFactory.Builder builder = TypedIDGeneratorFactory.builder(base).typeBits(4);
        base.nodeId(NodeIdStrategies.of(10, 7));

        assertEquals(FIRST_TYPE_FIRST_ID, builder.build().forType(User.class).identifier().asLong());
    }

    @Test
    void lid_counters_are_independent() {
        TypedIDGeneratorFactory factory = TypedIDGeneratorFactory
            .builder(base().lidOverflowPolicy(LidOverflowPolicy.THROW))
            .build();
        TypedIDGenerator<User> users = factory.forType(User.class);
        for (int i = 0; i < 4096; i++) {
            users.localIdentifier();
        }
        assertThrows(IllegalStateException.class, users::localIdentifier);

        factory.forType(Organization.class).localIdentifier();
    }

    @Test
    void typed_ids_interleave_with_plain_generator() {
        ID<User> plain = KSortableIDGenerator.builder()
            .clock(fixedAt(60_000))
            .nodeId(NodeIdStrategies.of(10, 1023))
            .build()
            .identifier();
        ID<User> typed = TypedIDGeneratorFactory.builder(base().clock(fixedAt(60_001)))
            .build()
            .forType(User.class)
            .identifier();

        assertTrue(typed.compareTo(plain) > 0);
    }

    @Test
    void default_type_bits_is_four() {
        TypedIDGeneratorFactory factory = TypedIDGeneratorFactory.builder(base()).build();

        assertEquals(4, factory.typeBits());
        assertEquals(14, factory.nodeBits());
    }

    @Test
    void forType_rejects_null() {
        assertThrows(NullPointerException.class, () -> factory().forType(null));
    }

    @Test
    void debugger_decodes_typed_id() {
        TypedIDGeneratorFactory factory = factory();
        ID<User> id = factory.forType(User.class).identifier();

        String debug = KSortableIDDebugger.debugId(id, factory.nodeBits(), DEFAULT_EPOCH_MS);

        assertTrue(debug.contains("Node:      14 bits = 672"), debug);
        assertTrue(debug.contains("Counter:   8 bits = 0"), debug);
    }

    private static void awaitUninterruptibly(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private interface Third extends IDAble {
    }
}
