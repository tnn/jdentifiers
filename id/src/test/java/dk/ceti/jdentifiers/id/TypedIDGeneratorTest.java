package dk.ceti.jdentifiers.id;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TypedIDGeneratorTest {

    @Test
    void of_delegates_each_method() {
        IDGenerator stub = new IDGenerator() {
            @Override
            public <T extends IDAble> LID<T> localIdentifier() {
                return LID.fromInt(2);
            }

            @Override
            public <T extends IDAble> ID<T> identifier() {
                return ID.fromLong(1);
            }

            @Override
            public <T extends IDAble> GID<T> globalIdentifier() {
                return GID.fromUuid(new UUID(3, 4));
            }
        };

        TypedIDGenerator<User> gen = TypedIDGenerator.of(stub);

        assertEquals(ID.<User>fromLong(1), gen.identifier());
        assertEquals(LID.<User>fromInt(2), gen.localIdentifier());
        assertEquals(GID.<User>fromUuid(new UUID(3, 4)), gen.globalIdentifier());
    }

    @Test
    void of_rejects_null() {
        assertThrows(NullPointerException.class, () -> TypedIDGenerator.of(null));
    }
}
