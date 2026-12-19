@file:JvmName("JdentifiersDataConversion")

package dk.ceti.jdentifiers.ktor

import dk.ceti.jdentifiers.id.GID
import dk.ceti.jdentifiers.id.ID
import dk.ceti.jdentifiers.id.IDAble
import dk.ceti.jdentifiers.id.LID
import io.ktor.util.converters.ConversionService
import io.ktor.util.converters.DataConversion
import io.ktor.util.converters.DataConversionException
import io.ktor.util.reflect.TypeInfo
import java.util.Optional

/**
 * Registers converters for [ID], [LID] and [GID]. One registration per class covers every phantom type.
 * Values decode from, and encode to, the forms the types print; a [GID] must be a canonical UUID.
 * Decoding throws [DataConversionException] for a malformed value or for several values. Ktor itself
 * decodes no values to `null` and encodes `null` to no values.
 */
fun DataConversion.Configuration.jdentifiers() {
    convert(ID::class, IdentifierConversionService("ID") { ID.parse<IDAble>(it) })
    convert(LID::class, IdentifierConversionService("LID") { LID.parse<IDAble>(it) })
    convert(GID::class, IdentifierConversionService("GID") { GID.parseStrict<IDAble>(it) })
}

private class IdentifierConversionService(
    private val typeName: String,
    private val parse: (String) -> Optional<out Any>,
) : ConversionService {

    override fun fromValues(values: List<String>, type: TypeInfo): Any {
        val value = values.singleOrNull()
            ?: throw DataConversionException("Expected one value for $typeName, got ${values.size}")
        return parse(value).orElse(null) ?: throw DataConversionException("Malformed $typeName")
    }

    override fun toValues(value: Any?): List<String> = listOfNotNull(value?.toString())
}
