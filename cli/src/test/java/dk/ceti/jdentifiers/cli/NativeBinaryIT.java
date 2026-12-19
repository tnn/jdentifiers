package dk.ceti.jdentifiers.cli;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the native binary built by the {@code native} profile, which also runs this test: {@code mise run native}.
 */
class NativeBinaryIT {

    private static final Path BINARY = Path.of(System.getProperty("jdentifiers.binary", "target/jdentifiers"));

    @Test
    void version_is_the_project_version() throws Exception {
        Result result = run("", "--version");

        assertEquals(0, result.exitCode);
        assertEquals("jdentifiers " + System.getProperty("jdentifiers.version") + "\n", result.out);
    }

    @Test
    void explains_an_id_in_a_c_locale() throws Exception {
        Result result = run("", "explain", "0ccc07b81c02a000");

        assertEquals(0, result.exitCode, result.err);
        assertEquals("""
            ID 0ccc07b81c02a000
              signed 922120511029420032 (BIGINT)   unsigned 922120511029420032   base64 DMwHuBwCoAA
              k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits)
              ├── timestamp  42 bits = 219850662000 ms   2026-12-19T13:37:42.000Z
              ├── node       10 bits = 42
              └── counter    12 bits = 0
            """, result.out);
    }

    @Test
    void invalid_input_exits_2() throws Exception {
        Result result = run("", "explain", "xyz");

        assertEquals(2, result.exitCode);
        assertTrue(result.err.startsWith("jdentifiers explain: xyz: "), result.err);
    }

    @Test
    void sequence_problem_on_stdin_exits_1() throws Exception {
        Result result = run("0000003a9802afff\n0000003a9802a000\n", "explain");

        assertEquals(1, result.exitCode, result.err);
        assertTrue(result.out.contains("#1 → #2  not increasing: counter went down from 4095 to 0"), result.out);
    }

    @Test
    void generated_ids_explain_as_strictly_increasing() throws Exception {
        Result generated = run("", "generate", "500");
        Result explained = run(generated.out, "explain");

        assertEquals(0, explained.exitCode, explained.out);
        assertTrue(explained.out.endsWith("sequence: strictly increasing\n"), explained.out);
    }

    @Test
    void clock_and_node_id_reproduce_ids() throws Exception {
        Result result = run("", "generate", "--node-id", "42", "--clock",
            "1797687462123,1797687462123,1797687462124", "-d", "space");

        assertEquals(0, result.exitCode, result.err);
        assertEquals("0ccc07b83ac2a000 0ccc07b83ac2a001 0ccc07b83b02a000\n", result.out);
    }

    @Test
    void random_identifiers_differ_between_runs() throws Exception {
        for (List<String> args : List.of(
            List.of("generate", "--random"),
            List.of("generate", "--random", "--type", "gid"),
            List.of("generate", "--type", "gid"))) {
            String first = run("", args.toArray(String[]::new)).out;
            String second = run("", args.toArray(String[]::new)).out;

            assertNotEquals(first, second, "two runs of " + args + " printed the same identifier");
        }
    }

    private static Result run(String stdin, String... args) throws IOException, InterruptedException {
        assertTrue(Files.isExecutable(BINARY), "no native binary at " + BINARY.toAbsolutePath());
        ProcessBuilder builder = new ProcessBuilder();
        builder.command().add(BINARY.toAbsolutePath().toString());
        builder.command().addAll(List.of(args));
        builder.environment().put("LC_ALL", "C");
        builder.environment().put("LANG", "C");
        Process process = builder.start();
        CompletableFuture<String> err = CompletableFuture.supplyAsync(() -> read(process.getErrorStream()));
        CompletableFuture<String> out = CompletableFuture.supplyAsync(() -> read(process.getInputStream()));
        try (OutputStream in = process.getOutputStream()) {
            in.write(stdin.getBytes(StandardCharsets.UTF_8));
        }
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "binary did not exit");
        return new Result(process.exitValue(), out.join(), err.join());
    }

    private static String read(InputStream stream) {
        try {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private record Result(int exitCode, String out, String err) {
    }
}
