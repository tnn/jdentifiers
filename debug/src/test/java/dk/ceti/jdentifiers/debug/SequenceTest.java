package dk.ceti.jdentifiers.debug;

import dk.ceti.jdentifiers.debug.Sequence.Finding;
import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.LID;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SequenceTest {

    private static final long MS = 60_000L;
    private static final long NODE = 42L;

    @Test
    void strictly_increasing_ids_have_no_findings() {
        assertEquals(List.of(), Sequence.check(ids(id(MS, NODE, 0), id(MS, NODE, 1), id(MS + 1, NODE, 0))));
    }

    @Test
    void wrapped_counter_and_repeated_triple_are_flagged() {
        List<Finding> findings = Sequence.check(ids(
            id(MS, NODE, 4094),
            id(MS, NODE, 4095),
            id(MS, NODE, 0),
            id(MS, NODE, 0)));

        assertEquals(List.of(
            new Finding(1, 2, "not increasing: counter went down from 4095 to 0 at the same timestamp and node"
                + " (counter wrap or collision)"),
            new Finding(2, 3, "repeated: same timestamp, node and counter (collision)")), findings);
    }

    @Test
    void clock_regression_is_flagged() {
        assertEquals(List.of(new Finding(0, 1, "not increasing: timestamp went back 5 ms (clock regression)")),
            Sequence.check(ids(id(MS, NODE, 0), id(MS - 5, NODE, 1))));
    }

    @Test
    void lower_node_in_same_millisecond_is_flagged() {
        assertEquals(List.of(new Finding(0, 1, "not increasing: lower node or slot in the same millisecond")),
            Sequence.check(ids(id(MS, NODE, 0), id(MS, NODE - 1, 5))));
    }

    @Test
    void ids_compare_unsigned() {
        assertEquals(List.of(), Sequence.check(ids(id(MS, NODE, 0), id(1L << 41, NODE, 0))));
    }

    @Test
    void wrapped_lid_counter_is_flagged() {
        List<Decoded> lids = List.of(
            Decoded.of(LID.fromInt((5 << 12) | 4095), Layout.DEFAULT),
            Decoded.of(LID.fromInt(5 << 12), Layout.DEFAULT));

        assertEquals(List.of(new Finding(0, 1,
            "not increasing: counter went down from 4095 to 0 at the same hour (counter wrap or collision)")),
            Sequence.check(lids));
    }

    @Test
    void repeated_gid_v7_counter_is_flagged_and_v4_is_ignored() {
        List<Decoded> gids = List.of(
            Decoded.of(GID.fromString("0190a3c4-5e6f-7abc-9def-0123456789ab")),
            Decoded.of(GID.fromString("0190a3c4-5e6f-7abc-8000-000000000000")),
            Decoded.of(GID.fromString("ffffffff-2fa1-4d2e-883f-0016d3cca427")),
            Decoded.of(GID.fromString("1b4e28ba-2fa1-4d2e-883f-0016d3cca427")));

        assertEquals(List.of(new Finding(0, 1, "repeated: same timestamp and counter (collision)")),
            Sequence.check(gids));
    }

    @Test
    void different_kinds_are_not_compared() {
        assertEquals(List.of(), Sequence.check(List.of(
            Decoded.of(ID.fromLong(id(MS, NODE, 5)), Layout.DEFAULT),
            Decoded.of(LID.fromInt(0), Layout.DEFAULT))));
    }

    private static long id(long timestamp, long node, long counter) {
        return (timestamp << 22) | (node << 12) | counter;
    }

    private static List<Decoded> ids(long... bits) {
        return Arrays.stream(bits)
            .<Decoded>mapToObj(b -> Decoded.of(ID.fromLong(b), Layout.DEFAULT))
            .toList();
    }
}
