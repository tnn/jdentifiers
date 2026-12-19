package dk.ceti.jdentifiers.ktor

import dk.ceti.jdentifiers.id.GID
import dk.ceti.jdentifiers.id.IDAble
import io.ktor.http.parametersOf
import io.ktor.server.plugins.MissingRequestParameterException
import io.ktor.server.plugins.ParameterConversionException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class GIDParametersTest {

    class Device : IDAble

    private val canonical = "0190a4b5-7c3e-7def-8123-456789abcdef"

    @Test
    fun `gid parses canonical UUID`() {
        val gid: GID<Device>? = parametersOf("deviceId", canonical).gid("deviceId")
        assertEquals(GID.fromUuid<Device>(UUID.fromString(canonical)), gid)
    }

    @Test
    fun `gid is null when absent`() {
        assertNull(parametersOf().gid<Device>("deviceId"))
    }

    @Test
    fun `gid rejects non-canonical UUID`() {
        val e = assertFailsWith<ParameterConversionException> {
            parametersOf("deviceId", "190a4b5-7c3e-7def-8123-456789abcdef").gid<Device>("deviceId")
        }
        assertEquals("deviceId", e.parameterName)
        assertEquals("GID", e.type)
    }

    @Test
    fun `gid accepts upper-case hex`() {
        val gid: GID<Device>? = parametersOf("deviceId", canonical.uppercase()).gid("deviceId")
        assertEquals(GID.fromUuid<Device>(UUID.fromString(canonical)), gid)
    }

    @Test
    fun `gid rejects surrounding whitespace`() {
        assertFailsWith<ParameterConversionException> {
            parametersOf("deviceId", " $canonical ").gid<Device>("deviceId")
        }
    }

    @Test
    fun `gidOrFail parses canonical UUID`() {
        val gid: GID<Device> = parametersOf("deviceId", canonical).gidOrFail("deviceId")
        assertEquals(canonical, gid.toString())
    }

    @Test
    fun `gidOrFail rejects absent value`() {
        val e = assertFailsWith<MissingRequestParameterException> {
            parametersOf().gidOrFail<Device>("deviceId")
        }
        assertEquals("deviceId", e.parameterName)
    }
}
