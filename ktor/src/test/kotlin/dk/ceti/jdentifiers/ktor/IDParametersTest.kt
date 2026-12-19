package dk.ceti.jdentifiers.ktor

import dk.ceti.jdentifiers.id.ID
import dk.ceti.jdentifiers.id.IDAble
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.parametersOf
import io.ktor.server.plugins.MissingRequestParameterException
import io.ktor.server.plugins.ParameterConversionException
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class IDParametersTest {

    class User : IDAble

    @Test
    fun `id parses 16 hex digits`() {
        val id: ID<User>? = parametersOf("userId", "00000000000004d2").id("userId")
        assertEquals(ID.fromLong<User>(1234), id)
    }

    @Test
    fun `id is null when absent`() {
        assertNull(parametersOf().id<User>("userId"))
    }

    @Test
    fun `id rejects malformed value`() {
        val e = assertFailsWith<ParameterConversionException> {
            parametersOf("userId", "4d2").id<User>("userId")
        }
        assertEquals("userId", e.parameterName)
        assertEquals("ID", e.type)
    }

    @Test
    fun `id accepts upper-case hex`() {
        val id: ID<User>? = parametersOf("userId", "00000000000004D2").id("userId")
        assertEquals(ID.fromLong<User>(1234), id)
    }

    @Test
    fun `id rejects surrounding whitespace`() {
        assertFailsWith<ParameterConversionException> {
            parametersOf("userId", " 00000000000004d2 ").id<User>("userId")
        }
    }

    @Test
    fun `id rejects empty value`() {
        assertFailsWith<ParameterConversionException> {
            parametersOf("userId", "").id<User>("userId")
        }
    }

    @Test
    fun `id reads the first of several values`() {
        val id: ID<User>? = parametersOf("userId", listOf("00000000000004d2", "nope")).id("userId")
        assertEquals(ID.fromLong<User>(1234), id)
    }

    @Test
    fun `idOrFail parses 16 hex digits`() {
        val id: ID<User> = parametersOf("userId", "00000000000004d2").idOrFail("userId")
        assertEquals(ID.fromLong<User>(1234), id)
    }

    @Test
    fun `idOrFail rejects absent value`() {
        val e = assertFailsWith<MissingRequestParameterException> {
            parametersOf().idOrFail<User>("userId")
        }
        assertEquals("userId", e.parameterName)
    }

    @Test
    fun `idOrFail reads path parameter`() = testApplication {
        routing { userRoute() }
        assertEquals("00000000000004d2", client.get("/users/00000000000004d2").bodyAsText())
    }

    @Test
    fun `malformed path parameter answers 400`() = testApplication {
        routing { userRoute() }
        assertEquals(HttpStatusCode.BadRequest, client.get("/users/nope").status)
    }

    private fun Route.userRoute() {
        get("/users/{userId}") {
            call.respondText(call.parameters.idOrFail<User>("userId").toString())
        }
    }
}
