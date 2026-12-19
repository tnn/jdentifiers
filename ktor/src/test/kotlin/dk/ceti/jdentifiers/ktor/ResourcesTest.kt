package dk.ceti.jdentifiers.ktor

import dk.ceti.jdentifiers.id.GID
import dk.ceti.jdentifiers.id.ID
import dk.ceti.jdentifiers.id.IDAble
import dk.ceti.jdentifiers.id.LID
import dk.ceti.jdentifiers.kotlinx.serialization.jdentifiersSerializersModule
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.resources.Resource
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.resources.Resources
import io.ktor.server.resources.get
import io.ktor.server.resources.href
import io.ktor.server.response.respondText
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

private typealias OrganizationId = @Contextual LID<@Contextual ResourcesTest.Organization>
private typealias UserId = @Contextual ID<@Contextual ResourcesTest.User>
private typealias DeviceId = @Contextual GID<@Contextual ResourcesTest.Device>

class ResourcesTest {

    class Organization : IDAble
    class User : IDAble
    class Device : IDAble

    @Serializable
    @Resource("/organizations/{organizationId}/users/{userId}")
    private class UserResource(
        val organizationId: OrganizationId,
        val userId: UserId,
        val device: DeviceId? = null,
    )

    @Serializable
    @Resource("/organizations/{organizationId}")
    private class InlineResource(
        @Contextual val organizationId: LID<@Contextual Organization>,
    )

    private val organizationId: OrganizationId = LID.fromInt(42)
    private val userId: UserId = ID.fromLong(1234)
    private val deviceId: DeviceId = GID.fromUuid(UUID.fromString("0190a4b5-7c3e-7def-8123-456789abcdef"))

    private fun Application.module() {
        install(Resources) {
            serializersModule = jdentifiersSerializersModule
        }
        routing {
            get<UserResource> { resource ->
                call.respondText("${resource.organizationId} ${resource.userId} ${resource.device}")
            }
            get<InlineResource> { resource ->
                call.respondText("${resource.organizationId}")
            }
        }
    }

    @Test
    fun `decodes identifiers from path and query`() = testApplication {
        application { module() }
        val body = client
            .get("/organizations/0000002a/users/00000000000004d2?device=0190a4b5-7c3e-7def-8123-456789abcdef")
            .bodyAsText()
        assertEquals("0000002a 00000000000004d2 0190a4b5-7c3e-7def-8123-456789abcdef", body)
    }

    @Test
    fun `absent optional identifier decodes to null`() = testApplication {
        application { module() }
        val body = client.get("/organizations/0000002a/users/00000000000004d2").bodyAsText()
        assertEquals("0000002a 00000000000004d2 null", body)
    }

    @Test
    fun `inline Contextual spelling decodes`() = testApplication {
        application { module() }
        assertEquals("0000002a", client.get("/organizations/0000002a").bodyAsText())
    }

    @Test
    fun `malformed identifier answers 400`() = testApplication {
        application { module() }
        assertEquals(HttpStatusCode.BadRequest, client.get("/organizations/nope/users/00000000000004d2").status)
    }

    @Test
    fun `href encodes identifiers`() = testApplication {
        var link = ""
        application {
            module()
            link = href(UserResource(organizationId, userId, deviceId))
        }
        startApplication()
        assertEquals(
            "/organizations/0000002a/users/00000000000004d2?device=0190a4b5-7c3e-7def-8123-456789abcdef",
            link,
        )
    }

    @Test
    fun `href omits absent optional identifier`() = testApplication {
        var link = ""
        application {
            module()
            link = href(UserResource(organizationId, userId))
        }
        startApplication()
        assertEquals("/organizations/0000002a/users/00000000000004d2", link)
    }
}
