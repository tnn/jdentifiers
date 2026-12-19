package dk.ceti.jdentifiers.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplainTest {

    private static final String SPEC_EXAMPLE = """
        ID 0ccc07b81c02a000
          signed 922120511029420032 (BIGINT)   unsigned 922120511029420032   base64 DMwHuBwCoAA
          k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits)
          ├── timestamp  42 bits = 219850662000 ms   2026-12-19T13:37:42.000Z
          ├── node       10 bits = 42
          └── counter    12 bits = 0
        """;

    @Test
    void explains_the_spec_example() {
        Result result = run("explain", "0ccc07b81c02a000");

        assertEquals(0, result.exitCode);
        assertEquals(SPEC_EXAMPLE, result.out);
        assertEquals("", result.err);
    }

    @Test
    void reads_decimal_and_base64_with_from() {
        assertEquals(SPEC_EXAMPLE, run("explain", "--from", "signed", "922120511029420032").out);
        assertEquals(SPEC_EXAMPLE, run("explain", "--from", "unsigned", "922120511029420032").out);
        assertEquals(SPEC_EXAMPLE, run("explain", "--from", "base64", "DMwHuBwCoAA").out);
    }

    @Test
    void uppercase_hex_and_surrounding_punctuation_are_accepted() {
        assertEquals(SPEC_EXAMPLE, run("explain", "<0CCC07B81C02A000>,").out);
    }

    @Test
    void typed_id_with_type_bits() {
        assertEquals("""
            ID 0000003a9802a307
              signed 251658412807 (BIGINT)   unsigned 251658412807   base64 AAAAOpgCowc
              k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits, 4 type bits)
              ├── timestamp  42 bits = 60000 ms   2020-01-01T00:01:00.000Z
              ├── node       10 bits = 42
              ├── slot        4 bits = 3
              └── counter     8 bits = 7
            """, run("explain", "--type-bits", "4", "0000003a9802a307").out);
    }

    @Test
    void lid_with_custom_epoch() {
        assertEquals("""
            LID 0000a000
              signed 40960 (INTEGER)   unsigned 40960
              k-sortable (epoch 2024-01-01T00:00:00Z)
              ├── timestamp  20 bits = 10 hours   2024-01-01T10:00:00.000Z
              └── counter    12 bits = 0
            """, run("explain", "--lid-epoch", "2024-01-01T00:00:00Z", "0000a000").out);
    }

    @Test
    void decimal_lid_with_type() {
        assertTrue(run("explain", "--from", "signed", "--type", "lid", "40960").out.startsWith("LID 0000a000\n"));
    }

    @Test
    void gid_v7_and_dashless_v4() {
        assertEquals("""
            #1 GID 0190a3c4-5e6f-7abc-9def-0123456789ab
              hex 0190a3c45e6f7abc9def0123456789ab   msb 112770054477544124   lsb -7066428039321122389
              version 7   variant 2 (RFC 9562)
              ├── timestamp  48 bits = 1720734473839 ms   2024-07-11T21:47:53.839Z
              ├── counter    12 bits = 2748 (rand_a)
              └── rand_b     62 bits = 0x1def0123456789ab

            #2 GID 1b4e28ba-2fa1-4d2e-883f-0016d3cca427
              hex 1b4e28ba2fa14d2e883f0016d3cca427   msb 1967554867335613742   lsb -8629178262975896537
              version 4   variant 2 (RFC 9562)

            sequence: strictly increasing
            """, run("explain", "0190a3c4-5e6f-7abc-9def-0123456789ab", "1b4e28ba2fa14d2e883f0016d3cca427").out);
    }

    @Test
    void sequence_with_wrapped_counter_and_repeat_from_stdin_exits_1() {
        String ids = String.join("\n", List.of(
            id(60_000, 42, 4095), id(60_000, 42, 0), id(60_000, 42, 0), id(60_001, 42, 0)));

        Result result = runWithStdin(ids, "explain");

        assertEquals(1, result.exitCode);
        assertTrue(result.out.endsWith("""

            sequence: 2 problems
              #1 → #2  not increasing: counter went down from 4095 to 0 at the same timestamp and node \
            (counter wrap or collision)
              #2 → #3  repeated: same timestamp, node and counter (collision)
            """), result.out);
    }

    @Test
    void invalid_identifier_is_reported_and_exits_2() {
        Result result = run("explain", "0ccc07b81c02a000", "xyz", "0ccc07b81c02a00g");

        assertEquals(2, result.exitCode);
        assertEquals(SPEC_EXAMPLE, result.out);
        assertEquals("""
            jdentifiers explain: xyz: cannot tell the type from 3 characters: expected 16 (ID), 8 (LID), \
            32 or 36 (GID); use --from for decimal or Base64
            jdentifiers explain: 0ccc07b81c02a00g: not a valid hex ID
            """, result.err);
    }

    @Test
    void invalid_layout_exits_2() {
        Result result = run("explain", "--node-bits", "20", "--type-bits", "3", "0ccc07b81c02a000");

        assertEquals(2, result.exitCode);
        assertTrue(result.err.startsWith("Invalid layout: node bits (20) and type bits (3)"), result.err);
    }

    @Test
    void base64_lid_is_rejected() {
        Result result = run("explain", "--from", "base64", "--type", "lid", "AAAA");

        assertEquals(2, result.exitCode);
        assertEquals("jdentifiers explain: AAAA: only an ID has a Base64 form\n", result.err);
    }

    private static String id(long timestamp, long node, long counter) {
        return String.format("%016x", (timestamp << 22) | (node << 12) | counter);
    }

    private static Result runWithStdin(String stdin, String... args) {
        InputStream original = System.in;
        System.setIn(new ByteArrayInputStream(stdin.getBytes(StandardCharsets.UTF_8)));
        try {
            return run(args);
        } finally {
            System.setIn(original);
        }
    }

    private static Result run(String... args) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        CommandLine commandLine = Main.commandLine()
            .setOut(new PrintWriter(out))
            .setErr(new PrintWriter(err));
        int exitCode = commandLine.execute(args);
        return new Result(exitCode, out.toString(), err.toString());
    }

    private record Result(int exitCode, String out, String err) {
    }
}
