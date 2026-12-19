package dk.ceti.jdentifiers.cli;

import dk.ceti.jdentifiers.debug.Decoded;
import dk.ceti.jdentifiers.debug.Layout;
import dk.ceti.jdentifiers.debug.Sequence;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * The {@code explain} command: decodes identifiers and checks that a sequence of them is strictly increasing.
 */
@Command(
    name = "explain",
    description = {
        "Decodes identifiers into their wire forms and fields.",
        "Hex input is detected by length: 16 digits is an ID, 8 a LID, 32 or 36 (dashed) a GID. "
            + "Several identifiers are read as a sequence and checked to be strictly increasing.",
        "Reads identifiers from stdin when none are given."
    },
    exitCodeListHeading = "%nExit codes:%n",
    exitCodeList = {
        "0:All identifiers decoded and the sequence is strictly increasing.",
        "1:The sequence is not strictly increasing.",
        "2:An identifier or option is invalid."
    },
    sortOptions = false)
final class Explain implements Callable<Integer> {

    static final int SEQUENCE_PROBLEM = 1;
    static final int INVALID_INPUT = 2;

    @Spec
    private CommandSpec spec;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help and exit.")
    private boolean help;

    @Option(names = "--node-bits", paramLabel = "N", defaultValue = "10",
        description = "Node bits of the generator that minted the IDs (default: ${DEFAULT-VALUE}).")
    private int nodeBits;

    @Option(names = "--type-bits", paramLabel = "K", defaultValue = "0",
        description = "Type slot bits, for IDs from a TypedIDGeneratorFactory (default: ${DEFAULT-VALUE}).")
    private int typeBits;

    @Option(names = "--lid-epoch", paramLabel = "INSTANT", defaultValue = "2020-01-01T00:00:00Z",
        description = "Epoch of LID hours (default: ${DEFAULT-VALUE}).")
    private String lidEpoch;

    @Option(names = "--from", paramLabel = "FORM",
        description = "Read input as signed, unsigned or base64 instead of hex or UUID.")
    private Input.Form from;

    @Option(names = "--type", paramLabel = "TYPE", defaultValue = "ID",
        description = "Type of signed or unsigned input: id or lid (default: id).")
    private Input.Kind kind;

    @Parameters(paramLabel = "IDENTIFIER", arity = "0..*", description = "Identifiers to explain.")
    private List<String> identifiers = new ArrayList<>();

    @Override
    public Integer call() throws IOException {
        final Layout layout = layout();
        List<String> tokens = new ArrayList<>();
        for (String argument : identifiers) {
            tokens.addAll(Input.tokens(argument));
        }
        if (identifiers.isEmpty()) {
            tokens.addAll(Input.tokens(new String(System.in.readAllBytes(), StandardCharsets.UTF_8)));
        }
        if (tokens.isEmpty()) {
            throw new ParameterException(spec.commandLine(), "No identifiers given");
        }

        PrintWriter out = spec.commandLine().getOut();
        PrintWriter err = spec.commandLine().getErr();
        List<Decoded> decoded = new ArrayList<>();
        boolean invalid = false;
        for (String token : tokens) {
            try {
                decoded.add(Input.parse(token, from, kind, layout));
            } catch (IllegalArgumentException e) {
                err.println("jdentifiers explain: " + e.getMessage());
                invalid = true;
            }
        }

        boolean several = decoded.size() > 1;
        for (int i = 0; i < decoded.size(); i++) {
            if (i > 0) {
                out.println();
            }
            out.println((several ? "#" + (i + 1) + " " : "") + decoded.get(i).explain());
        }

        List<Sequence.Finding> findings = several ? Sequence.check(decoded) : List.of();
        if (several) {
            out.println();
            if (findings.isEmpty()) {
                out.println("sequence: strictly increasing");
            } else {
                out.println("sequence: " + findings.size() + (findings.size() == 1 ? " problem" : " problems"));
                for (Sequence.Finding finding : findings) {
                    out.println("  #" + (finding.previous() + 1) + " → #" + (finding.current() + 1) + "  "
                        + finding.reason());
                }
            }
        }
        out.flush();
        err.flush();

        if (invalid) {
            return INVALID_INPUT;
        }
        return findings.isEmpty() ? 0 : SEQUENCE_PROBLEM;
    }

    private Layout layout() {
        try {
            return new Layout(nodeBits, typeBits, Instant.parse(lidEpoch));
        } catch (DateTimeParseException e) {
            throw new ParameterException(spec.commandLine(), "Invalid --lid-epoch '" + lidEpoch
                + "': expected an ISO-8601 instant such as 2020-01-01T00:00:00Z");
        } catch (IllegalArgumentException e) {
            throw new ParameterException(spec.commandLine(), "Invalid layout: " + e.getMessage());
        }
    }
}
