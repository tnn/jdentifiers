# jdentifiers-spring

[Spring Framework](https://spring.io/projects/spring-framework) converters for `ID<T>`, `LID<T>` and `GID<T>`.

Without them, a controller method that takes `@PathVariable ID<User> id` fails with a 500,
because Spring has no way to build an `ID` from a `String`.

## Conversions

| From / To | `ID<T>` | `LID<T>` | `GID<T>` |
|-----------|---------|----------|----------|
| `Long`    | ↔       |          |          |
| `Integer` |         | ↔        |          |
| `UUID`    |         |          | ↔        |
| `String`  | ↔ (hex) | ↔ (hex)  | ↔ (UUID) |

Strings use lowercase hex for ID/LID and canonical UUID for GID, the same as the Jackson module.

- Parsing accepts upper or lower case, but not surrounding whitespace.
- A blank string converts to `null`, as Spring's own converters do. A blank required parameter
  gives 400. In a list, `?ids=a,,b` gives a `null` element.
- Invalid input throws `IllegalArgumentException`. Spring Web answers it with 400.
- GID accepts only the canonical 36-character UUID form.

## Usage

Register the converters once; Spring does not discover them on its own.

WebFlux or MVC:

```java
@Configuration
class WebConfig implements WebFluxConfigurer { // or WebMvcConfigurer
    @Override
    public void addFormatters(FormatterRegistry registry) {
        JdentifiersConverters.register(registry);
    }
}
```

`addFormatters` only covers web binding. For `@Value` and bean properties, define a
`ConversionService` bean named `conversionService`:

```java
@Bean
static ConversionService conversionService() {
    var service = new DefaultFormattingConversionService();
    JdentifiersConverters.register(service);
    return service;
}
```

Spring Boot: the `addFormatters` setup above works the same way.
`@ConfigurationProperties` binding is not covered.

`JdentifiersConverters` is also a `FormatterRegistrar`, for `FormattingConversionServiceFactoryBean`.

Then:

```java
@GetMapping("/users/{id}")
User get(@PathVariable ID<User> id) { ... }
```

## Maven

```xml
<dependency>
  <groupId>dk.ceti.jdentifiers</groupId>
  <artifactId>jdentifiers-spring</artifactId>
  <version>${jdentifiers.version}</version>
</dependency>
```

`spring-context` is a `provided` dependency. Built against Spring Framework 6.2; the tests also pass on 7.0.
