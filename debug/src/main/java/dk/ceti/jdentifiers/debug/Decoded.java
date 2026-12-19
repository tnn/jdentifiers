package dk.ceti.jdentifiers.debug;

import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.LID;

/**
 * An identifier split into the fields its generator packed into it.
 */
public sealed interface Decoded permits DecodedID, DecodedLID, DecodedGID {

    /**
     * Decodes a 64-bit ID.
     *
     * @param id     the identifier
     * @param layout the configuration of the generator that minted it
     * @return the decoded identifier
     */
    static DecodedID of(ID<?> id, Layout layout) {
        return new DecodedID(id, layout);
    }

    /**
     * Decodes a 32-bit LID.
     *
     * @param lid    the identifier
     * @param layout the configuration of the generator that minted it; only the LID epoch is used
     * @return the decoded identifier
     */
    static DecodedLID of(LID<?> lid, Layout layout) {
        return new DecodedLID(lid, layout.lidEpoch());
    }

    /**
     * Decodes a 128-bit GID.
     *
     * @param gid the identifier
     * @return the decoded identifier
     */
    static DecodedGID of(GID<?> gid) {
        return new DecodedGID(gid);
    }

    /**
     * Returns a multi-line, human-readable explanation of the identifier: its wire forms followed by its fields.
     *
     * @return the explanation, without a trailing newline
     */
    String explain();
}
