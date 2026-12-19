package dk.ceti.jdentifiers.ktor

import dk.ceti.jdentifiers.id.IDAble
import dk.ceti.jdentifiers.id.LID
import io.ktor.http.parametersOf
import io.ktor.server.plugins.MissingRequestParameterException
import io.ktor.server.plugins.ParameterConversionException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class LIDParametersTest {

    class Organization : IDAble

    @Test
    fun `lid parses 8 hex digits`() {
        val lid: LID<Organization>? = parametersOf("organizationId", "0000002a").lid("organizationId")
        assertEquals(LID.fromInt<Organization>(42), lid)
    }

    @Test
    fun `lid is null when absent`() {
        assertNull(parametersOf().lid<Organization>("organizationId"))
    }

    @Test
    fun `lid rejects 16 hex digits`() {
        val e = assertFailsWith<ParameterConversionException> {
            parametersOf("organizationId", "000000000000002a").lid<Organization>("organizationId")
        }
        assertEquals("organizationId", e.parameterName)
        assertEquals("LID", e.type)
    }

    @Test
    fun `lidOrFail parses 8 hex digits`() {
        val lid: LID<Organization> = parametersOf("organizationId", "0000002a").lidOrFail("organizationId")
        assertEquals(LID.fromInt<Organization>(42), lid)
    }

    @Test
    fun `lidOrFail rejects absent value`() {
        val e = assertFailsWith<MissingRequestParameterException> {
            parametersOf().lidOrFail<Organization>("organizationId")
        }
        assertEquals("organizationId", e.parameterName)
    }
}
