@file:JvmName("JdentifiersParameters")

package dk.ceti.jdentifiers.ktor

import dk.ceti.jdentifiers.id.GID
import dk.ceti.jdentifiers.id.ID
import dk.ceti.jdentifiers.id.IDAble
import dk.ceti.jdentifiers.id.LID
import io.ktor.http.Parameters
import io.ktor.server.plugins.MissingRequestParameterException
import io.ktor.server.plugins.ParameterConversionException
import java.util.Optional

/**
 * Reads parameter [name] as an [ID], or returns `null` when it is absent. When the parameter has several
 * values, the first is read.
 *
 * @throws ParameterConversionException when the value is not 16 hex digits
 */
fun <T : IDAble> Parameters.id(name: String): ID<T>? = parse(name, "ID") { ID.parse(it) }

/**
 * Reads parameter [name] as an [ID]. When the parameter has several values, the first is read.
 *
 * @throws MissingRequestParameterException when the parameter is absent
 * @throws ParameterConversionException when the value is not 16 hex digits
 */
fun <T : IDAble> Parameters.idOrFail(name: String): ID<T> =
    id(name) ?: throw MissingRequestParameterException(name)

/**
 * Reads parameter [name] as an [LID], or returns `null` when it is absent. When the parameter has several
 * values, the first is read.
 *
 * @throws ParameterConversionException when the value is not 8 hex digits
 */
fun <T : IDAble> Parameters.lid(name: String): LID<T>? = parse(name, "LID") { LID.parse(it) }

/**
 * Reads parameter [name] as an [LID]. When the parameter has several values, the first is read.
 *
 * @throws MissingRequestParameterException when the parameter is absent
 * @throws ParameterConversionException when the value is not 8 hex digits
 */
fun <T : IDAble> Parameters.lidOrFail(name: String): LID<T> =
    lid(name) ?: throw MissingRequestParameterException(name)

/**
 * Reads parameter [name] as a [GID], or returns `null` when it is absent. When the parameter has several
 * values, the first is read.
 *
 * @throws ParameterConversionException when the value is not a canonical UUID
 */
fun <T : IDAble> Parameters.gid(name: String): GID<T>? = parse(name, "GID") { GID.parseStrict(it) }

/**
 * Reads parameter [name] as a [GID]. When the parameter has several values, the first is read.
 *
 * @throws MissingRequestParameterException when the parameter is absent
 * @throws ParameterConversionException when the value is not a canonical UUID
 */
fun <T : IDAble> Parameters.gidOrFail(name: String): GID<T> =
    gid(name) ?: throw MissingRequestParameterException(name)

private inline fun <V : Any> Parameters.parse(name: String, type: String, parse: (String) -> Optional<V>): V? {
    val value = this[name] ?: return null
    return parse(value).orElse(null) ?: throw ParameterConversionException(name, type)
}
