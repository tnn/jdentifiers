package dk.ceti.jdentifiers.spring;

import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.LID;
import org.springframework.core.convert.converter.ConverterRegistry;
import org.springframework.format.FormatterRegistrar;
import org.springframework.format.FormatterRegistry;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * Registers converters for {@link ID}, {@link LID} and {@link GID} with a Spring
 * {@link ConverterRegistry}, so that {@code @PathVariable}, {@code @RequestParam} and any
 * other {@code ConversionService} lookup can bind them.
 *
 * <p>Conversions, in both directions:
 * <ul>
 *   <li>{@code String} and {@code ID} (16 hex chars), {@code Long} and {@code ID}</li>
 *   <li>{@code String} and {@code LID} (8 hex chars), {@code Integer} and {@code LID}</li>
 *   <li>{@code String} and {@code GID} (canonical UUID), {@code UUID} and {@code GID}</li>
 * </ul>
 * Strings print as lowercase hex or canonical UUID, the same forms as the Jackson module.
 * Parsing accepts either case but not surrounding whitespace. A blank string converts to
 * {@code null}, as Spring's own converters do. Invalid input throws {@link IllegalArgumentException},
 * which Spring wraps in a {@code ConversionFailedException}; Spring Web answers it with 400.
 * GID parsing accepts only the canonical 36-character form, see {@link GID#parseStrict}.
 *
 * <p>Register in Spring WebFlux or Spring MVC with {@code addFormatters}:
 * <pre>{@code
 * @Override
 * public void addFormatters(FormatterRegistry registry) {
 *     JdentifiersConverters.register(registry);
 * }
 * }</pre>
 * or pass an instance to {@code FormattingConversionServiceFactoryBean#setFormatterRegistrars}.
 * {@code addFormatters} only covers web binding. For {@code @Value} and bean properties, register
 * with a {@code ConversionService} bean named {@code conversionService}.
 */
public final class JdentifiersConverters implements FormatterRegistrar {

    /**
     * Creates a registrar, for use where Spring expects a {@link FormatterRegistrar} instance.
     */
    public JdentifiersConverters() {
    }

    /**
     * Adds all ID, LID and GID converters to the registry.
     *
     * @param registry the registry to add to, such as a {@code FormatterRegistry} or
     *                 {@code DefaultConversionService}
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void register(ConverterRegistry registry) {
        registry.addConverter(String.class, ID.class, s -> StringUtils.hasText(s) ? ID.fromString(s) : null);
        registry.addConverter(ID.class, String.class, ID::toString);
        registry.addConverter(Long.class, ID.class, ID::fromLong);
        registry.addConverter(ID.class, Long.class, ID::asLong);

        registry.addConverter(String.class, LID.class, s -> StringUtils.hasText(s) ? LID.fromString(s) : null);
        registry.addConverter(LID.class, String.class, LID::toString);
        registry.addConverter(Integer.class, LID.class, LID::fromInt);
        registry.addConverter(LID.class, Integer.class, LID::asInt);

        registry.addConverter(String.class, GID.class, s -> StringUtils.hasText(s) ? parseGid(s) : null);
        registry.addConverter(GID.class, String.class, GID::toString);
        registry.addConverter(UUID.class, GID.class, GID::fromUuid);
        registry.addConverter(GID.class, UUID.class, GID::asUUID);
    }

    private static GID<?> parseGid(String s) {
        return GID.parseStrict(s)
            .orElseThrow(() -> new IllegalArgumentException("Invalid GID string: not a canonical UUID"));
    }

    /**
     * Same as {@link #register(ConverterRegistry)}.
     *
     * @param registry the registry to add to
     */
    @Override
    public void registerFormatters(FormatterRegistry registry) {
        register(registry);
    }
}
