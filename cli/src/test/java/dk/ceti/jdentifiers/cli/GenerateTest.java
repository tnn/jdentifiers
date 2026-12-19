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
    void exhausted_lid_counter_exits_1() {
        Result result = run("generate", "4097", "--type", "lid");

        assertEquals(Generate.GENERATOR_FAILED, result.exitCode);
        assertEquals(4096, lines(result.out).size());
        assertTrue(result.err.startsWith("jdentifiers generate: "), result.err);
        assertTrue(LID.parse(lines(result.out).get(0)).isPresent());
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
