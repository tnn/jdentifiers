package dk.ceti.jdentifiers.debug;

import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.IDAble;
import dk.ceti.jdentifiers.id.KSortableIDGenerator;
import dk.ceti.jdentifiers.id.LID;
import dk.ceti.jdentifiers.id.NodeIdStrategies;
import dk.ceti.jdentifiers.id.TypedIDGeneratorFactory;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DecodedTest {

    private interface User extends IDAble {
    }

    @Test
    void id_with_default_layout() {
        assertEquals("""
            ID 0ccc07b81c02a000
              signed 922120511029420032 (BIGINT)   unsigned 922120511029420032   base64 DMwHuBwCoAA
              k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits)
              ├── timestamp  42 bits = 219850662000 ms   2026-12-19T13:37:42.000Z
              ├── node       10 bits = 42
              └── counter    12 bits = 0""",
            Decoded.of(ID.fromLong(0x0ccc07b81c02a000L), Layout.DEFAULT).explain());
    }

    @Test
    void id_without_node_bits_has_no_node_row() {
        assertEquals("""
            ID 0000003a98000005
              signed 251658240005 (BIGINT)   unsigned 251658240005   base64 AAAAOpgAAAU
              k-sortable (epoch 2020-01-01T00:00:00Z, 0 node bits)
              ├── timestamp  42 bits = 60000 ms   2020-01-01T00:01:00.000Z
              └── counter    22 bits = 5""",
            Decoded.of(ID.fromLong(0x0000003A98000005L), new Layout(0, 0, Layout.EPOCH)).explain());
    }

    @Test
    void id_with_layout_of_generator() {
        KSortableIDGenerator generator = KSortableIDGenerator.builder()
            .clock(clockAt(60_000L))
            .nodeId(NodeIdStrategies.of(10, 42))
            .build();
        ID<User> id = generator.identifier();

        assertEquals("""
            ID 0000003a9802a000
              signed 251658412032 (BIGINT)   unsigned 251658412032   base64 AAAAOpgCoAA
              k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits)
              ├── timestamp  42 bits = 60000 ms   2020-01-01T00:01:00.000Z
              ├── node       10 bits = 42
              └── counter    12 bits = 0""",
            Decoded.of(id, Layout.of(generator)).explain());
    }

    @Test
    void typed_id_shows_node_and_slot() {
        assertEquals("""
            ID 0000003a9802a307
              signed 251658412807 (BIGINT)   unsigned 251658412807   base64 AAAAOpgCowc
              k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits, 4 type bits)
              ├── timestamp  42 bits = 60000 ms   2020-01-01T00:01:00.000Z
              ├── node       10 bits = 42
              ├── slot        4 bits = 3
              └── counter     8 bits = 7""",
            Decoded.of(ID.fromLong(0x0000003A9802A307L), new Layout(10, 4, Layout.EPOCH)).explain());
    }

    @Test
    void typed_id_with_layout_of_factory() {
        TypedIDGeneratorFactory factory = TypedIDGeneratorFactory.builder(KSortableIDGenerator.builder()
                .clock(clockAt(60_000L))
                .nodeId(NodeIdStrategies.of(10, 42)))
            .typeBits(4)
            .build();
        DecodedID decoded = Decoded.of(factory.forType(User.class).identifier(), Layout.of(factory));

        assertEquals(new Layout(10, 4, Layout.EPOCH), decoded.layout());
        assertEquals(42, decoded.node());
        assertEquals(0, decoded.slot());
        assertEquals(0, decoded.counter());
    }

    @Test
    void lid_with_default_epoch() {
        assertEquals("""
            LID 00005003
              signed 20483 (INTEGER)   unsigned 20483
              k-sortable (epoch 2020-01-01T00:00:00Z)
              ├── timestamp  20 bits = 5 hours   2020-01-01T05:00:00.000Z
              └── counter    12 bits = 3""",
            Decoded.of(LID.fromInt(0x00005003), Layout.DEFAULT).explain());
    }

    @Test
    void lid_with_custom_epoch_of_generator() {
        KSortableIDGenerator generator = KSortableIDGenerator.builder()
            .clock(clockAt(0L))
            .lidEpoch(Instant.parse("2024-01-01T00:00:00Z"))
            .build();

        assertEquals("""
            LID 0000a000
              signed 40960 (INTEGER)   unsigned 40960
              k-sortable (epoch 2024-01-01T00:00:00Z)
              ├── timestamp  20 bits = 10 hours   2024-01-01T10:00:00.000Z
              └── counter    12 bits = 0""",
            Decoded.of(LID.fromInt(0x0000A000), Layout.of(generator)).explain());
    }

    @Test
    void lid_with_high_bit_set_is_unsigned() {
        assertEquals("""
            LID fffff123
              signed -3805 (INTEGER)   unsigned 4294963491
              k-sortable (epoch 2020-01-01T00:00:00Z)
              ├── timestamp  20 bits = 1048575 hours   2139-08-15T15:00:00.000Z
              └── counter    12 bits = 291""",
            Decoded.of(LID.fromInt(0xFFFFF123), Layout.DEFAULT).explain());
    }

    @Test
    void gid_version_7() {
        assertEquals("""
            GID 00000000-03e8-702a-8123-456789abcdef
              hex 0000000003e8702a8123456789abcdef   msb 65564714   lsb -9141386507638288913
              version 7   variant 2 (RFC 9562)
              ├── timestamp  48 bits = 1000 ms   1970-01-01T00:00:01.000Z
              ├── counter    12 bits = 42 (rand_a)
              └── rand_b     62 bits = 0x0123456789abcdef""",
            Decoded.of(GID.fromString("00000000-03e8-702a-8123-456789abcdef")).explain());
    }

    @Test
    void gid_version_7_recent() {
        assertEquals("""
            GID 0190a3c4-5e6f-7abc-9def-0123456789ab
              hex 0190a3c45e6f7abc9def0123456789ab   msb 112770054477544124   lsb -7066428039321122389
              version 7   variant 2 (RFC 9562)
              ├── timestamp  48 bits = 1720734473839 ms   2024-07-11T21:47:53.839Z
              ├── counter    12 bits = 2748 (rand_a)
              └── rand_b     62 bits = 0x1def0123456789ab""",
            Decoded.of(GID.fromString("0190a3c4-5e6f-7abc-9def-0123456789ab")).explain());
    }

    @Test
    void gid_version_4_has_no_fields() {
        assertEquals("""
            GID 1b4e28ba-2fa1-4d2e-883f-0016d3cca427
              hex 1b4e28ba2fa14d2e883f0016d3cca427   msb 1967554867335613742   lsb -8629178262975896537
              version 4   variant 2 (RFC 9562)""",
            Decoded.of(GID.fromString("1b4e28ba-2fa1-4d2e-883f-0016d3cca427")).explain());
    }

    @Test
    void layout_rejects_more_than_22_node_and_type_bits() {
        assertThrows(IllegalArgumentException.class, () -> new Layout(20, 3, Layout.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new Layout(-1, 0, Layout.EPOCH));
    }

    private static Clock clockAt(long msSinceEpoch) {
        return Clock.fixed(Layout.EPOCH.plusMillis(msSinceEpoch), ZoneOffset.UTC);
    }
}
