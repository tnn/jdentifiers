package dk.ceti.jdentifiers.spring;

import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.IDAble;
import dk.ceti.jdentifiers.id.LID;
import org.junit.jupiter.api.Test;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.format.support.DefaultFormattingConversionService;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdentifiersConvertersTest {

    private static final String GID_STRING = "018f3c4e-8a2b-7c3d-9e4f-5a6b7c8d9e0f";

    interface User extends IDAble {
    }

    @SuppressWarnings("unused")
    private ID<User> typedField;

    private static DefaultConversionService service() {
        var service = new DefaultConversionService();
        JdentifiersConverters.register(service);
        return service;
    }

    @Test
    void default_service_cannot_convert_string_to_id() {
        assertFalse(new DefaultConversionService().canConvert(String.class, ID.class));
    }

    @Test
    void string_to_id() {
        assertEquals(ID.fromLong(255L), service().convert("00000000000000ff", ID.class));
    }

    @Test
    void string_to_id_accepts_uppercase() {
        assertEquals(ID.fromLong(255L), service().convert("00000000000000FF", ID.class));
    }

    @Test
    void id_to_string() {
        assertEquals("00000000000000ff", service().convert(ID.fromLong(255L), String.class));
    }

    @Test
    void long_to_id() {
        assertEquals(ID.fromLong(42L), service().convert(42L, ID.class));
    }

    @Test
    void id_to_long() {
        assertEquals(42L, service().convert(ID.fromLong(42L), Long.class));
    }

    @Test
    void string_to_lid() {
        assertEquals(LID.fromInt(255), service().convert("000000ff", LID.class));
    }

    @Test
    void lid_to_string() {
        assertEquals("000000ff", service().convert(LID.fromInt(255), String.class));
    }

    @Test
    void integer_to_lid() {
        assertEquals(LID.fromInt(7), service().convert(7, LID.class));
    }

    @Test
    void lid_to_integer() {
        assertEquals(7, service().convert(LID.fromInt(7), Integer.class));
    }

    @Test
    void string_to_gid() {
        assertEquals(GID.fromUuid(UUID.fromString(GID_STRING)), service().convert(GID_STRING, GID.class));
    }

    @Test
    void gid_to_string() {
        assertEquals(GID_STRING, service().convert(GID.fromUuid(UUID.fromString(GID_STRING)), String.class));
    }

    @Test
    void uuid_to_gid() {
        var uuid = UUID.fromString(GID_STRING);
        assertEquals(GID.fromUuid(uuid), service().convert(uuid, GID.class));
    }

    @Test
    void gid_to_uuid() {
        var uuid = UUID.fromString(GID_STRING);
        assertEquals(uuid, service().convert(GID.fromUuid(uuid), UUID.class));
    }

    @Test
    void non_canonical_uuid_is_rejected() {
        var e = assertThrows(ConversionFailedException.class, () -> service().convert("1-1-1-1-1", GID.class));
        assertInstanceOf(IllegalArgumentException.class, e.getCause());
    }

    @Test
    void invalid_id_fails_with_illegal_argument_cause() {
        var e = assertThrows(ConversionFailedException.class, () -> service().convert("not-a-hex-id", ID.class));
        assertInstanceOf(IllegalArgumentException.class, e.getCause());
    }

    @Test
    void invalid_lid_fails_with_illegal_argument_cause() {
        var e = assertThrows(ConversionFailedException.class, () -> service().convert("xyz", LID.class));
        assertInstanceOf(IllegalArgumentException.class, e.getCause());
    }

    @Test
    void padded_input_is_rejected() {
        var service = service();
        assertThrows(ConversionFailedException.class, () -> service.convert(" 00000000000000ff", ID.class));
        assertThrows(ConversionFailedException.class, () -> service.convert(GID_STRING + " ", GID.class));
    }

    @Test
    void empty_string_converts_to_null() {
        var service = service();
        assertNull(service.convert("", ID.class));
        assertNull(service.convert(" ", LID.class));
        assertNull(service.convert("", GID.class));
    }

    @Test
    void converts_to_parameterized_target_type() throws NoSuchFieldException {
        var target = new TypeDescriptor(getClass().getDeclaredField("typedField"));
        var result = service().convert("00000000000000ff", TypeDescriptor.valueOf(String.class), target);
        assertEquals(ID.fromLong(255L), result);
    }

    @Test
    void registrar_registers_with_formatting_conversion_service() {
        var service = new DefaultFormattingConversionService();
        new JdentifiersConverters().registerFormatters(service);
        assertTrue(service.canConvert(String.class, GID.class));
        assertEquals(ID.fromLong(1L), service.convert("0000000000000001", ID.class));
    }
}
