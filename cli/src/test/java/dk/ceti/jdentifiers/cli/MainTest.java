package dk.ceti.jdentifiers.cli;

import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainTest {

    @Test
    void version_is_unknown_without_a_jar_manifest() {
        StringWriter out = new StringWriter();

        int exitCode = Main.commandLine().setOut(new PrintWriter(out)).execute("--version");

        assertEquals(0, exitCode);
        assertEquals("jdentifiers unknown", out.toString().strip());
    }

    @Test
    void missing_command_exits_2() {
        StringWriter err = new StringWriter();

        int exitCode = Main.commandLine().setErr(new PrintWriter(err)).execute();

        assertEquals(2, exitCode);
        assertTrue(err.toString().startsWith("Missing command"), err.toString());
    }
}
