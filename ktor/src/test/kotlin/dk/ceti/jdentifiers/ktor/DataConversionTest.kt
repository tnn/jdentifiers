package dk.ceti.jdentifiers.ktor

import dk.ceti.jdentifiers.id.GID
import dk.ceti.jdentifiers.id.ID
import dk.ceti.jdentifiers.id.IDAble
import dk.ceti.jdentifiers.id.LID
import io.ktor.server.plugins.dataconversion.conversionService
import io.ktor.server.testing.testApplication
import io.ktor.util.converters.DataConversion
import io.ktor.util.converters.DataConversionException
import io.ktor.util.reflect.typeInfo
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import io.ktor.server.plugins.dataconversion.DataConversion as DataConversionPlugin

class DataConversionTest {

    class User : IDAble

    private val service = DataConversion(DataConversion.Configuration().apply { jdentifiers() })

    @Test
    fun `decodes ID from 16 hex digits`() {
        assertEquals(ID.fromLong<User>(1234), service.fromValues(listOf("00000000000004d2"), typeInfo<ID<User>>()))
    }

    @Test
    fun `decodes LID from 8 hex digits`() {
        assertEquals(LID.fromInt<User>(42), service.fromValues(listOf("0000002a"), typeInfo<LID<User>>()))
    }

    @Test
    fun `decodes GID from canonical UUID`() {
        assertEquals(
            GID.fromUuid<User>(UUID.fromString("0190a4b5-7c3e-7def-8123-456789abcdef")),
            service.fromValues(listOf("0190a4b5-7c3e-7def-8123-456789abcdef"), typeInfo<GID<User>>()),
        )
    }

    @Test
    fun `encodes ID as 16 hex digits`() {
        assertEquals(listOf("00000000000004d2"), service.toValues(ID.fromLong<User>(1234)))
    }

    @Test
    fun `encodes LID as 8 hex digits`() {
        assertEquals(listOf("0000002a"), service.toValues(LID.fromInt<User>(42)))
    }

    @Test
    fun `encodes GID as canonical UUID`() {
        assertEquals(
            listOf("0190a4b5-7c3e-7def-8123-456789abcdef"),
            service.toValues(GID.fromUuid<User>(UUID.fromString("0190a4b5-7c3e-7def-8123-456789abcdef"))),
        )
    }

    @Test
    fun `rejects malformed ID without echoing the value`() {
        val e = assertFailsWith<DataConversionException> {
            service.fromValues(listOf("4d2"), typeInfo<ID<User>>())
        }
        assertEquals("Malformed ID", e.message)
    }

    @Test
    fun `rejects non-canonical GID`() {
        assertFailsWith<DataConversionException> {
            service.fromValues(listOf("190a4b5-7c3e-7def-8123-456789abcdef"), typeInfo<GID<User>>())
        }
    }

    @Test
    fun `rejects several values`() {
        assertFailsWith<DataConversionException> {
            service.fromValues(listOf("00000000000004d2", "00000000000004d3"), typeInfo<ID<User>>())
        }
    }

    @Test
    fun `decodes no values to null`() {
        assertNull(service.fromValues(emptyList(), typeInfo<ID<User>>()))
    }

    @Test
    fun `installed plugin backs application conversionService`() = testApplication {
        install(DataConversionPlugin) { jdentifiers() }
        startApplication()
        assertEquals(
            ID.fromLong<User>(1234),
            application.conversionService.fromValues(listOf("00000000000004d2"), typeInfo<ID<User>>()),
        )
    }
}
