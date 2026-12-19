package dk.ceti.jdentifiers.cli;

import dk.ceti.jdentifiers.id.IDGenerator;
import dk.ceti.jdentifiers.id.KSortableIDGenerator;
import dk.ceti.jdentifiers.id.LidOverflowPolicy;
import dk.ceti.jdentifiers.id.NodeIdStrategies;
import dk.ceti.jdentifiers.id.NodeIdSupplier;
import dk.ceti.jdentifiers.id.RandomIDGenerator;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

import java.io.PrintWriter;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * The {@code generate} command: mints identifiers.
 */
@Command(
    name = "generate",
    aliases = "g",
    description = {
        "Generates identifiers with a KSortableIDGenerator, or a RandomIDGenerator with --random.",
        "Counters start at zero in every run, so LIDs, and IDs minted in the same millisecond with the same node ID, "
            + "repeat across runs. With --clock and --node-id the output is reproducible."
    },
    exitCodeListHeading = "%nExit codes:%n",
    exitCodeList = {
        "0:All identifiers generated.",
        "1:The generator failed, for example --clock ran out or the LIDs of the hour were used up.",
        "2:An option is invalid."
    },
    sortOptions = false)
final class Generate implements Callable<Integer> {

    /** The identifier type to generate. */
    enum Type {
        ID, LID, GID
    }

    /** What goes between generated identifiers. */
    enum Delimiter {
        NEWLINE("\n"), SPACE(" "), TAB("\t");

        private final String text;

        Delimiter(String text) {
            this.text = text;
        }
    }

    static final int GENERATOR_FAILED = 1;

    @Spec
    private CommandSpec spec;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help and exit.")
    private boolean help;

    @Parameters(paramLabel = "COUNT", arity = "0..1",
        description = "How many identifiers to generate (default: one per --clock value, otherwise 1).")
    private Long count;

    @Option(names = {"-t", "--type"}, paramLabel = "TYPE", defaultValue = "ID",
        description = "id (64-bit), lid (32-bit) or gid (128-bit) (default: id).")
    private Type type;

    @Option(names = {"-d", "--delimiter"}, paramLabel = "DELIMITER", defaultValue = "NEWLINE",
        description = "newline, space or tab between identifiers (default: newline).")
    private Delimiter delimiter;

    @Option(names = "--random", description = "Use RandomIDGenerator instead of KSortableIDGenerator.")
    private boolean random;

    @Option(names = "--node-bits", paramLabel = "N", defaultValue = "10",
        description = "Node bits of a k-sortable ID (default: ${DEFAULT-VALUE}).")
    private int nodeBits;

    @Option(names = "--node-id", paramLabel = "NODE",
        description = "Node ID of a k-sortable ID (default: detected from MAC address or hostname).")
    private Integer nodeId;

    @Option(names = "--lid-epoch", paramLabel = "INSTANT", defaultValue = "2020-01-01T00:00:00Z",
        description = "Epoch of k-sortable LID hours (default: ${DEFAULT-VALUE}).")
    private String lidEpoch;

    @Option(names = "--lid-overflow", paramLabel = "POLICY", defaultValue = "WRAP",
        description = "wrap or throw when the 4,096 LIDs of an hour are used up (default: wrap).")
    private LidOverflowPolicy lidOverflow;

    @Option(names = "--clock", paramLabel = "TIME", split = ",",
        description = "Times the k-sortable generator reads instead of the system clock, one per read, as Unix "
            + "milliseconds or ISO-8601 instants. Use with --node-id to generate the same identifiers as another "
            + "implementation. The random parts of a GID still differ.")
    private List<String> clock;

    @Override
    public Integer call() {
        if (random && clock != null) {
            throw new ParameterException(spec.commandLine(), "--clock only applies to the k-sortable generator");
        }
        long n = count != null ? count : clock != null ? clock.size() : 1;
        if (n < 1) {
            throw new ParameterException(spec.commandLine(), "COUNT must be at least 1, got " + n);
        }
        IDGenerator generator = random ? new RandomIDGenerator() : sortableGenerator();

        PrintWriter out = spec.commandLine().getOut();
        try {
            for (long i = 0; i < n; i++) {
                if (i > 0) {
                    out.print(delimiter.text);
                }
                out.print(next(generator));
            }
        } catch (IllegalStateException e) {
            out.println();
            out.flush();
            spec.commandLine().getErr().println("jdentifiers generate: " + e.getMessage());
            return GENERATOR_FAILED;
        }
        out.println();
        out.flush();
        return 0;
    }

    private Object next(IDGenerator generator) {
        switch (type) {
            case ID:
                return generator.identifier();
            case LID:
                return generator.localIdentifier();
            case GID:
                return generator.globalIdentifier();
            default:
                throw new IllegalStateException("Unknown type " + type);
        }
    }

    private KSortableIDGenerator sortableGenerator() {
        try {
            NodeIdSupplier node = nodeId == null ? NodeIdStrategies.auto(nodeBits) : NodeIdStrategies.of(nodeBits,
                nodeId);
            KSortableIDGenerator.Builder builder = KSortableIDGenerator.builder()
                .nodeId(node)
                .lidEpoch(Instant.parse(lidEpoch))
                .lidOverflowPolicy(lidOverflow);
            if (clock != null) {
                builder.clock(new ScriptedClock(clock.stream().map(this::millis).toList()));
            }
            return builder.build();
        } catch (DateTimeParseException e) {
            throw new ParameterException(spec.commandLine(), "Invalid --lid-epoch '" + lidEpoch
                + "': expected an ISO-8601 instant such as 2020-01-01T00:00:00Z");
        } catch (IllegalArgumentException e) {
            throw new ParameterException(spec.commandLine(), e.getMessage());
        }
    }

    private long millis(String time) {
        try {
            return time.chars().allMatch(Character::isDigit) && !time.isEmpty()
                ? Long.parseLong(time)
                : Instant.parse(time).toEpochMilli();
        } catch (NumberFormatException | DateTimeParseException e) {
            throw new ParameterException(spec.commandLine(), "Invalid --clock value '" + time
                + "': expected Unix milliseconds or an ISO-8601 instant");
        }
    }
}
