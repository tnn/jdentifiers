package dk.ceti.jdentifiers.cli;

import dk.ceti.jdentifiers.debug.Decoded;
import dk.ceti.jdentifiers.debug.Layout;
import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.LID;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns command line or stdin text into decoded identifiers.
 */
final class Input {

    /** Input forms that cannot be told apart by length and need {@code --from}. */
    enum Form {
        SIGNED, UNSIGNED, BASE64
    }

    /** The type of a decimal input. */
    enum Kind {
        ID, LID
    }

    private static final String PUNCTUATION = "<>[](){},;:\"'`";
    private static final int ID_HEX_LENGTH = 16;
    private static final int LID_HEX_LENGTH = 8;
    private static final int GID_HEX_LENGTH = 32;
    private static final int GID_UUID_LENGTH = 36;

    private Input() {
    }

    /**
     * Splits text on whitespace and trims the punctuation that surrounds identifiers in assertion messages and logs,
     * such as {@code <0ccc07b81c02a000>} or {@code [a, b]}.
     */
    static List<String> tokens(String text) {
        List<String> tokens = new ArrayList<>();
        for (String word : text.trim().split("\\s+")) {
            int start = 0;
            int end = word.length();
            while (start < end && PUNCTUATION.indexOf(word.charAt(start)) >= 0) {
                start++;
            }
            while (end > start && PUNCTUATION.indexOf(word.charAt(end - 1)) >= 0) {
                end--;
            }
            if (start < end) {
                tokens.add(word.substring(start, end));
            }
        }
        return tokens;
    }

    /**
     * Parses one identifier.
     *
     * @param token  the identifier text
     * @param from   the input form, or null to detect hex and UUID forms by length
     * @param kind   the type of decimal input
     * @param layout the generator configuration to decode with
     * @return the decoded identifier
     * @throws IllegalArgumentException if the token is not a valid identifier in the given form
     */
    static Decoded parse(String token, Form from, Kind kind, Layout layout) {
        try {
            if (from == null) {
                return parseHex(token.toLowerCase(Locale.ROOT), layout);
            }
            switch (from) {
                case SIGNED:
                    return kind == Kind.ID
                        ? Decoded.of(ID.fromLong(Long.parseLong(token)), layout)
                        : Decoded.of(LID.fromInt(Integer.parseInt(token)), layout);
                case UNSIGNED:
                    return kind == Kind.ID
                        ? Decoded.of(ID.fromLong(Long.parseUnsignedLong(token)), layout)
                        : Decoded.of(LID.fromInt(Integer.parseUnsignedInt(token)), layout);
                case BASE64:
                    if (kind != Kind.ID) {
                        throw new IllegalArgumentException("only an ID has a Base64 form");
                    }
                    return Decoded.of(ID.fromBase64String(token), layout);
                default:
                    throw new IllegalStateException("Unknown form " + from);
            }
        } catch (IllegalArgumentException e) {
            String reason = e instanceof NumberFormatException
                ? "not a valid " + from.name().toLowerCase(Locale.ROOT) + " " + kind
                : e.getMessage();
            throw new IllegalArgumentException(token + ": " + reason, e);
        }
    }

    private static Decoded parseHex(String token, Layout layout) {
        switch (token.length()) {
            case ID_HEX_LENGTH:
                return Decoded.of(ID.parse(token).orElseThrow(() -> invalid("ID")), layout);
            case LID_HEX_LENGTH:
                return Decoded.of(LID.parse(token).orElseThrow(() -> invalid("LID")), layout);
            case GID_HEX_LENGTH:
            case GID_UUID_LENGTH:
                return Decoded.of(GID.parseLenient(token).orElseThrow(() -> invalid("GID")));
            default:
                throw new IllegalArgumentException("cannot tell the type from " + token.length()
                    + " characters: expected 16 (ID), 8 (LID), 32 or 36 (GID); use --from for decimal or Base64");
        }
    }

    private static IllegalArgumentException invalid(String type) {
        return new IllegalArgumentException("not a valid hex " + type);
    }
}
