package dk.ceti.jdentifiers.cli;

import dk.ceti.jdentifiers.debug.Decoded;
import dk.ceti.jdentifiers.debug.DecodedGID;
import dk.ceti.jdentifiers.debug.DecodedID;
import dk.ceti.jdentifiers.debug.Layout;
import dk.ceti.jdentifiers.debug.Sequence;
import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.LID;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenerateTest {

    @Test
    void one_id_by_default() {
        Result result = run("generate");

        assertEquals(0, result.exitCode);
        assertTrue(result.out.matches("[0-9a-f]{16}\n"), result.out);
    }

    @Test
    void k_sortable_ids_are_strictly_increasing_and_carry_the_node_id() {
        List<String> ids = lines(run("g", "1000", "--node-id", "42").out);

        List<Decoded> decoded = ids.stream()
            .<Decoded>map(id -> Decoded.of(ID.fromString(id), Layout.DEFAULT))
            .toList();
        assertEquals(1000, decoded.size());
        assertEquals(List.of(), Sequence.check(decoded));
        assertTrue(decoded.stream().allMatch(d -> ((DecodedID) d).node() == 42));
    }

    @Test
    void lids_and_gids() {
        assertTrue(lines(run("generate", "3", "--type", "lid").out).stream().allMatch(l -> l.matches("[0-9a-f]{8}")));

        List<String> gids = lines(run("generate", "3", "-t", "gid").out);
        assertEquals(3, gids.size());
        assertTrue(gids.stream().allMatch(g -> ((DecodedGID) Decoded.of(GID.fromString(g))).version() == 7));
    }

    @Test
    void random_gids_are_version_4() {
        String gid = run("generate", "--type", "gid", "--random").out.strip();

        assertEquals(4, ((DecodedGID) Decoded.of(GID.fromString(gid))).version());
    }

    @Test
    void space_and_tab_delimiters() {
        assertTrue(run("generate", "3", "-d", "space").out.matches("[0-9a-f]{16}( [0-9a-f]{16}){2}\n"));
        assertTrue(run("generate", "3", "--delimiter", "tab").out.matches("[0-9a-f]{16}(\t[0-9a-f]{16}){2}\n"));
    }

    @Test
    void ids_are_distinct() {
        List<String> ids = lines(run("generate", "10000", "--random").out);

        assertEquals(10000, new HashSet<>(ids).size());
    }

    @Test
    void exhausted_lid_counter_exits_1_with_throw_policy() {
        Result result = run("generate", "4097", "--type", "lid", "--lid-overflow", "throw",
            "--clock", repeat(NOW, 4097));

        assertEquals(Generate.GENERATOR_FAILED, result.exitCode);
        assertEquals(4096, lines(result.out).size());
        assertTrue(result.err.startsWith("jdentifiers generate: "), result.err);
        assertTrue(LID.parse(lines(result.out).get(0)).isPresent());
    }

    // Expected values below are jdentifiers-go's testdata/vectors.json, written by its Vectors.java from the
    // published 0.3.1 jar with a scripted clock: `generate --clock` must reproduce them.

    private static final String ID_MILLIS =
        "1577836800000,1577836800000,1577836800001,1797687462123,1797687462123,1797687462123,1797687462124,"
            + "1797687462130";
    private static final long NOW = 1797687462123L;

    @Test
    void clock_reproduces_go_port_id_vectors() {
        assertEquals(List.of("000000000002a000", "000000000002a001", "000000000042a000", "0ccc07b83ac2a000",
                "0ccc07b83ac2a001", "0ccc07b83ac2a002", "0ccc07b83b02a000", "0ccc07b83c82a000"),
            lines(run("generate", "--node-id", "42", "--clock", ID_MILLIS).out));
        assertEquals(List.of("00000000003ff000", "00000000003ff001", "00000000007ff000", "0ccc07b83afff000",
                "0ccc07b83afff001", "0ccc07b83afff002", "0ccc07b83b3ff000", "0ccc07b83cbff000"),
            lines(run("generate", "--node-id", "1023", "--clock", ID_MILLIS).out));
    }

    @Test
    void clock_reproduces_go_port_lid_vectors() {
        assertEquals(List.of("00000000", "00000001", "00000002", "00001000", "0ee8d000", "0ee8d001", "0ee8e000"),
            lines(run("generate", "-t", "lid", "--clock", "1577836800000,1577836800001,1577840399999,1577840400000,"
                + "1797687462123,1797687522123,1797691062123").out));
        assertEquals(List.of("00000000", "00005000", "05755000"),
            lines(run("generate", "-t", "lid", "--lid-epoch", "2024-06-01T00:00:00Z",
                "--clock", "1717200000000,1717218000001,1797687462123").out));
    }

    @Test
    void clock_reproduces_go_port_lid_wrap() {
        List<String> lids = lines(run("generate", "-t", "lid", "--clock", repeat(NOW, 4098)).out);

        assertEquals(List.of("0ee8dffe", "0ee8dfff", "0ee8d000", "0ee8d001"), lids.subList(4094, 4098));
    }

    @Test
    void clock_reproduces_the_timestamp_and_version_of_gids() {
        List<String> gids = lines(run("generate", "-t", "gid", "--node-id", "42",
            "--clock", NOW + "," + NOW + "," + (NOW + 1)).out);

        assertEquals(List.of("01a28e85-c8eb-7", "01a28e85-c8eb-7", "01a28e85-c8ec-7"),
            gids.stream().map(g -> g.substring(0, 15)).toList());
        DecodedGID first = (DecodedGID) Decoded.of(GID.fromString(gids.get(0)));
        DecodedGID second = (DecodedGID) Decoded.of(GID.fromString(gids.get(1)));
        assertEquals(1, second.counter() - first.counter());
    }

    @Test
    void clock_accepts_instants() {
        assertEquals(run("generate", "--node-id", "42", "--clock", "1797687462123").out,
            run("generate", "--node-id", "42", "--clock", "2026-12-19T13:37:42.123Z").out);
    }

    @Test
    void clock_running_out_exits_1() {
        Result result = run("generate", "3", "--node-id", "42", "--clock", NOW + "," + NOW);

        assertEquals(Generate.GENERATOR_FAILED, result.exitCode);
        assertEquals(2, lines(result.out).size());
        assertEquals("jdentifiers generate: the generator read the clock more often than --clock gives values (2)\n",
            result.err);
    }

    @Test
    void clock_with_random_or_bad_value_exits_2() {
        assertEquals(2, run("generate", "--random", "--clock", "1").exitCode);
        assertEquals(2, run("generate", "--clock", "yesterday").exitCode);
    }

    private static String repeat(long millis, int times) {
        return String.join(",", Collections.nCopies(times, Long.toString(millis)));
    }

    @Test
    void invalid_options_exit_2() {
        assertEquals(2, run("generate", "0").exitCode);
        assertEquals(2, run("generate", "--node-bits", "22").exitCode);
        assertEquals(2, run("generate", "--node-id", "1024").exitCode);
        assertEquals(2, run("generate", "--type", "uuid").exitCode);
    }

    private static List<String> lines(String out) {
        return Arrays.stream(out.split("\n")).filter(l -> !l.isEmpty()).toList();
    }

    private static Result run(String... args) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        int exitCode = Main.commandLine()
            .setOut(new PrintWriter(out))
            .setErr(new PrintWriter(err))
            .execute(args);
        return new Result(exitCode, out.toString(), err.toString());
    }

    private record Result(int exitCode, String out, String err) {
    }
}
