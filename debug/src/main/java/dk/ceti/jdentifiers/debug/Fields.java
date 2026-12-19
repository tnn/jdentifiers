package dk.ceti.jdentifiers.debug;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

final class Fields {

    private static final DateTimeFormatter INSTANT =
        DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private final List<String> rows = new ArrayList<>();

    static String format(Instant instant) {
        return INSTANT.format(instant);
    }

    Fields add(String name, int bits, String value) {
        rows.add(String.format("%-10s %2d bits = %s", name, bits, value));
        return this;
    }

    void appendTo(StringBuilder sb) {
        for (int i = 0; i < rows.size(); i++) {
            sb.append('\n').append(i == rows.size() - 1 ? "  └── " : "  ├── ").append(rows.get(i));
        }
    }
}
