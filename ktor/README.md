# jdentifiers-ktor

[Ktor](https://ktor.io) server support for `ID<T>`, `LID<T>` and `GID<T>`: typed path and query
parameters, and `DataConversion` converters. Requires Ktor 3.6 or later (Kotlin stdlib 2.3).

```xml
<dependency>
  <groupId>dk.ceti.jdentifiers</groupId>
  <artifactId>jdentifiers-ktor</artifactId>
  <version>${jdentifiers.version}</version>
</dependency>
```

Ktor itself is a `provided` dependency; bring your own `ktor-server-core`.

## Parameters

Extension functions on `io.ktor.http.Parameters` read an identifier by name. They work on
`call.parameters` (path and query), `call.request.queryParameters` and `call.receiveParameters()`.

| Function                | Wraps     | Absent                               | Malformed                      |
|-------------------------|-----------|--------------------------------------|--------------------------------|
| `id<T>(name)`           | `ID<T>`   | `null`                               | `ParameterConversionException` |
| `idOrFail<T>(name)`     | `ID<T>`   | `MissingRequestParameterException`   | `ParameterConversionException` |
| `lid<T>(name)`          | `LID<T>`  | `null`                               | `ParameterConversionException` |
| `lidOrFail<T>(name)`    | `LID<T>`  | `MissingRequestParameterException`   | `ParameterConversionException` |
| `gid<T>(name)`          | `GID<T>`  | `null`                               | `ParameterConversionException` |
| `gidOrFail<T>(name)`    | `GID<T>`  | `MissingRequestParameterException`   | `ParameterConversionException` |

Both exceptions extend Ktor's `BadRequestException`, so an unhandled parse failure answers
**400 Bad Request** out of the box.

```kotlin
typealias OrganizationId = LID<Organization>

routing {
    get("/organizations/{organizationId}/users/{userId}") {
        val organizationId: OrganizationId = call.parameters.lidOrFail("organizationId")
        val userId = call.parameters.idOrFail<User>("userId")
        val device = call.request.queryParameters.gid<Device>("device") // GID<Device>?
        call.respond(service.find(organizationId, userId, device))
    }
}
```

Accepted string forms are those the types print, except that hex digits may be upper case.
Surrounding whitespace is rejected.

| Type     | Form                                    | Example                                |
|----------|-----------------------------------------|----------------------------------------|
| `LID<T>` | 8 hex digits                            | `0000002a`                             |
| `ID<T>`  | 16 hex digits                           | `00000000000004d2`                     |
| `GID<T>` | canonical UUID, 8-4-4-4-12 hex digits   | `0190a4b5-7c3e-7def-8123-456789abcdef` |

`GID` parsing is strict, as in `jdentifiers-kotlinx-serialization`: short groups and other
non-canonical UUID spellings are rejected rather than coerced.

## DataConversion

For code that goes through Ktor's `ConversionService` (`application.conversionService`), install
the converters once. One registration covers every phantom type, because the type parameter does
not exist at runtime. The plugin itself comes from `io.ktor:ktor-server-data-conversion`.

```kotlin
install(DataConversion) {
    jdentifiers()
}

val id = application.conversionService
    .fromValues(listOf("00000000000004d2"), typeInfo<ID<User>>()) as ID<User>
```

This replaces one `convert<...> { decode { ... }; encode { ... } }` block per identifier type.
A malformed value, or more than one value, raises `DataConversionException`; no values decode
to `null`. Ktor's `Parameters.getOrFail<T>()` does not consult this service; use the
[parameter extensions](#parameters) instead.

## Type-safe routing (Resources)

`@Resource` classes are encoded with kotlinx-serialization. Add `jdentifiers-kotlinx-serialization`
and hand its module to the `Resources` plugin. Each identifier type needs `@Contextual` twice: on
the identifier and on its phantom type argument. Without the second, the serialization compiler
plugin demands a serializer for `Organization`, which the identifier serializers never use. Put both
in a type alias once and use the alias in your resources:

```kotlin
typealias OrganizationId = @Contextual LID<@Contextual Organization>
typealias UserId = @Contextual ID<@Contextual User>
typealias DeviceId = @Contextual GID<@Contextual Device>

@Serializable
@Resource("/organizations/{organizationId}/users/{userId}")
class UserResource(
    val organizationId: OrganizationId,
    val userId: UserId,
    val device: DeviceId? = null, // optional query parameter
)

install(Resources) {
    serializersModule = jdentifiersSerializersModule
}

routing {
    get<UserResource> { resource ->
        call.respond(service.find(resource.organizationId, resource.userId, resource.device))
    }
}

application.href(UserResource(LID.fromInt(42), ID.fromLong(1234)))
// "/organizations/0000002a/users/00000000000004d2"
```

Without an alias, write `@Contextual val organizationId: LID<@Contextual Organization>`. Both
annotations are required (checked with Kotlin 2.2 and 2.3); `@file:UseContextualSerialization(LID::class, ...)`
does not apply to identifiers with a concrete type argument.

An absent optional identifier decodes to `null` and is left out of `href`. A malformed identifier in
a resource answers 400, as with the parameter functions.

## HTTP client

Identifiers print their wire form from `toString()`, so the client needs no adapter:

```kotlin
client.get("https://api.example.com/organizations") {
    parameter("organizationId", organizationId)
}
```

## Mapping failures to other status codes

The 400 default fits most APIs. Some prefer 404 for an identifier in the path that cannot exist.
Map the exception in `StatusPages`:

```kotlin
install(StatusPages) {
    exception<ParameterConversionException> { call, _ ->
        call.respond(HttpStatusCode.NotFound)
    }
}
```
