package dk.ceti.jdentifiers.debug;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks that identifiers read in the order a generator minted them are strictly increasing, and says why a pair is
 * not: a clock that went back, a counter that wrapped, or a repeated value.
 *
 * <p>Only consecutive identifiers of the same kind are compared. Version 4 GIDs are random and never compared.
 */
public final class Sequence {

    /**
     * A consecutive pair of identifiers that is not strictly increasing.
     *
     * @param previous the zero-based position of the earlier identifier
     * @param current  the zero-based position of the later identifier
     * @param reason   what went wrong
     */
    public record Finding(int previous, int current, String reason) {
    }

    private Sequence() {
    }

    /**
     * Checks every consecutive pair of identifiers.
     *
     * @param identifiers the identifiers in the order they were minted
     * @return one finding per pair that is not strictly increasing, in order
     */
    public static List<Finding> check(List<? extends Decoded> identifiers) {
        List<Finding> findings = new ArrayList<>();
        for (int i = 1; i < identifiers.size(); i++) {
            String reason = reason(identifiers.get(i - 1), identifiers.get(i));
            if (reason != null) {
                findings.add(new Finding(i - 1, i, reason));
            }
        }
        return findings;
    }

    private static String reason(Decoded previous, Decoded current) {
        if (previous instanceof DecodedID p && current instanceof DecodedID c && p.layout().equals(c.layout())) {
            if (c.id().compareTo(p.id()) > 0) {
                return null;
            }
            boolean sameSource = p.node() == c.node() && p.slot() == c.slot();
            return reason(p.timestamp(), c.timestamp(), "ms", sameSource, p.counter(), c.counter(),
                "timestamp and node");
        }
        if (previous instanceof DecodedLID p && current instanceof DecodedLID c
            && p.lidEpoch().equals(c.lidEpoch())) {
            if (c.lid().compareTo(p.lid()) > 0) {
                return null;
            }
            return reason(p.hours(), c.hours(), "hours", true, p.counter(), c.counter(), "hour");
        }
        if (previous instanceof DecodedGID p && current instanceof DecodedGID c && p.timeOrdered()
            && c.timeOrdered()) {
            if (c.gid().compareTo(p.gid()) > 0) {
                return null;
            }
            return reason(p.timestamp(), c.timestamp(), "ms", true, p.counter(), c.counter(),
                "timestamp");
        }
        return null;
    }

    private static String reason(long previousTime, long currentTime, String unit, boolean sameSource,
                                 long previousCounter, long currentCounter, String place) {
        if (currentTime < previousTime) {
            return "not increasing: timestamp went back " + (previousTime - currentTime) + " " + unit
                + " (clock regression)";
        }
        if (!sameSource) {
            return "not increasing: lower node or slot in the same millisecond";
        }
        if (currentCounter == previousCounter) {
            return "repeated: same " + place.replace(" and ", ", ") + " and counter (collision)";
        }
        return "not increasing: counter went down from " + previousCounter + " to " + currentCounter
            + " at the same " + place + " (counter wrap or collision)";
    }
}
