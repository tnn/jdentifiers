# Typed generators in IoC containers

Register **one** `TypedIDGeneratorFactory` per process as a singleton, and expose a `TypedIDGenerator<T>` per entity
type. The factory caches one generator per class, so every service asking for `TypedIDGenerator<Event>` shares the
same counter. Two factories in the same process would hand out the same slots and produce colliding IDs.

When migrating from a shared `IDGenerator` bean, do not keep a plain `KSortableIDGenerator` with the same node ID
minting `ID`s next to the factory: its counter values overlap the type slots and the IDs collide. Move all `ID` minting
to typed generators, or give the plain generator a different node ID.

See [ADR-016](../adr/adr-016-typed-id-generators.md) for the bit layout.

## Koin

Koin looks beans up by class only, so `TypedIDGenerator<User>` and `TypedIDGenerator<Event>` would overwrite each
other. Use a named qualifier per type:

```kotlin
val ids = module {
    single { TypedIDGeneratorFactory.builder(KSortableIDGenerator.builder()).build() }
    single(named("User")) { get<TypedIDGeneratorFactory>().forType(User::class.java) }
    single(named("Event")) { get<TypedIDGeneratorFactory>().forType(Event::class.java) }

    single { UserService(get(named("User")), get(named("Event"))) }
}
```

Alternatively, inject the factory and call `forType` in the constructor; the result is the same instance either way.

## Micronaut

Micronaut resolves generic type arguments, so no qualifier is needed:

```java
@Factory
class IdGenerators {
    @Singleton
    TypedIDGeneratorFactory factory() {
        return TypedIDGeneratorFactory.builder(KSortableIDGenerator.builder()).build();
    }

    @Singleton
    TypedIDGenerator<User> users(TypedIDGeneratorFactory factory) {
        return factory.forType(User.class);
    }
}
```

## Spring

Spring also matches beans on generic types:

```java
@Configuration
class IdGenerators {
    @Bean
    TypedIDGeneratorFactory typedIdGeneratorFactory() {
        return TypedIDGeneratorFactory.builder(KSortableIDGenerator.builder()).build();
    }

    @Bean
    TypedIDGenerator<User> userIds(TypedIDGeneratorFactory factory) {
        return factory.forType(User.class);
    }
}
```

## Random generation for a type

Types whose IDs must not be predictable can use a random generator behind the same interface:

```java
TypedIDGenerator<ApiKey> apiKeys = TypedIDGenerator.of(new RandomIDGenerator());
```

## Tests

`TypedIDGenerator.of(new KSortableIDGenerator())` gives a typed generator in one line, without a factory.
