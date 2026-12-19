# Typed ID generators — design

Status: draft for approval · 2026-12-19

## Intent

Applications wire one `KSortableIDGenerator` into an IoC container and inject it into every service. Every entity type
then draws from the same counters and contends on the same per-width lock. Two problems follow:

- **LID pool exhaustion.** The 12-bit LID counter (4,096 per hour) is shared by every `LID<T>` minted from that
  generator. Busy types wrap it early for everyone.
- **Lock contention** on `ID`/`GID` across unrelated services (intuition, not yet measured).

Separately, `IDGenerator.identifier()` is a generic method, so any service holding a generator can mint any `ID<T>`.
We want a generator bound to one entity type, so that a service holding the `User` generator cannot mint an
`ID<Organization>`.

Typical usage (seen in a real consumer): one generator shared by ~15 services; the busiest type is an event ID minted
from ~10 of them; most services mint two types (their entity plus events); ~8 distinct types per application. So
isolation is **per entity type, not per service**: all services minting `ID<Event>` share one `TypedIDGenerator<Event>`.

## Goals

- `TypedIDGenerator<T>` whose methods return only `T`-typed IDs.
- Per-type counters and locks for k-sortable generation.
- Keep ADR-013's safety property: two IDs of different types from the same process never share a `long` value.
- Container-agnostic: works with Koin (class-keyed, cannot tell `X<A>` from `X<B>`), Micronaut and Spring.
- A one-liner for tests, comparable to today's inline `new KSortableIDGenerator()`.

## Non-goals

- A Micronaut/Spring/Koin adapter module. Wiring is documented in a guide; adapters can come later.
- Changing `IDGenerator`, `KSortableIDGenerator` or `RandomIDGenerator` behaviour.
- Kotlin-specific API (reified extensions). Kotlin calls `forType(User::class.java)`.

## Anti-goals

- Any change to the timestamp bits, epoch, string forms, sort order or `serialVersionUID`. Existing stored IDs and
  IDs from untyped generators must remain valid and interleave correctly by time.
- Cross-type numeric collisions inside one process (what ADR-013 rejected per-type counters over).

## Approaches considered

| | Approach | Trade-off | Verdict |
|---|---|---|---|
| A | Factory carves a **type slot** into the node field; one cached generator per `Class` | Collision-free by construction; no per-type config; fewer counter bits per type | **Chosen** |
| B | User assigns a separate `NodeIdSupplier` per type in container config | No new concept, but a config mistake silently collides | Rejected |
| C | One generator holding a `Class`-keyed counter map | Same layout as A, but one shared object on the hot path again | Rejected |

## Design

### `TypedIDGenerator<T extends IDAble>` (public interface, package `dk.ceti.jdentifiers.id`)

```java
public interface TypedIDGenerator<T extends IDAble> {
    ID<T> identifier();
    LID<T> localIdentifier();
    GID<T> globalIdentifier();

    static <T extends IDAble> TypedIDGenerator<T> of(IDGenerator delegate) { ... }
}
```

- Does **not** extend `IDGenerator`: `IDGenerator`'s generic methods would let callers mint any `T` again.
- Users may implement it themselves (e.g. a type that needs random LIDs from a reserved range).
- `of(delegate)` binds the type only; it adds no isolation. Uses: `of(new RandomIDGenerator())` for types where
  predictability matters (ADR-004), and `of(new KSortableIDGenerator())` as the test one-liner.

### `TypedIDGeneratorFactory` (public final class)

```java
TypedIDGeneratorFactory factory = TypedIDGeneratorFactory.builder(KSortableIDGenerator.builder())
        .typeBits(4)          // default 4 → 16 types
        .build();

TypedIDGenerator<User> users = factory.forType(User.class);
```

- Takes a `KSortableIDGenerator.Builder` as the base so clock, node ID, LID epoch and overflow policy are configured
  once, in one place. The base is copied; later changes to it do not affect the factory.
- The base `NodeIdSupplier` is resolved once at `build()` (pod node `p`, `n` bits).
- `forType(Class<T>)` returns the cached generator for that class, creating it on first call
  (`ConcurrentHashMap.computeIfAbsent`). Slots are assigned 0, 1, 2… in first-request order. Calling `forType` with
  the same class always returns the same instance, so every service minting `ID<Event>` shares one counter.
- Each per-type generator is a `KSortableIDGenerator` built from the base with node ID
  `(p << k) | slot` and `n + k` node bits. Within one process every type has a distinct node value, so
  `ID` values never collide across types (ADR-013's property holds). Across pods, the pod node separates them as today.
- **Bit budget:** type bits are taken from the counter, not from the pod node, so pod node IDs keep their current
  size and collision behaviour. With the default `auto(10)` and `k = 4`: 14 node bits, 8 counter bits = 256 IDs/ms
  per type per pod (overflow blocks ≤ 1 ms, as today). `build()` throws `IllegalArgumentException` if `n + k > 21`
  (the existing node-bits limit) or `k < 1`.
- `forType` throws `IllegalStateException` once all `2^k` slots are used, naming the limit and `typeBits`.
- LID has no node field: per-type LID generators get independent 4,096/hour counters (the exhaustion fix). LIDs remain
  scoped by their composite key, so equal LID values across types are by design.
- GID: per-type counters; uniqueness still comes from the 62 random bits.

### Wire format and compatibility

- Purely additive public API. No existing signature, layout or behaviour changes.
- IDs from typed generators use the existing 64-bit layout (42-bit timestamp + 22-bit payload); only the node/counter
  split differs, which ADR-004 already treats as generator-internal. They sort by time with all other IDs.
- Slot assignment can differ between restarts. That is safe because the timestamps after a restart are later.
- **One factory per process.** Two factories with the same pod node reuse slot 0, 1, … and collide. Document it;
  in containers the factory is a singleton.

### ADR

New **ADR-016: Typed ID generators with per-type node slots**. Amends ADR-013: the shared counter remains the default
for `IDGenerator`; the factory provides per-type isolation without giving up cross-type uniqueness. Revisits ADR-013's
rejected `TypedIDGeneratorFactory` row, which assumed per-type counters imply numeric collisions. Update the ADR index
and the README table.

### Documentation

- README: short "Typed generators" section.
- `docs/guides/dependency-injection.md`: Koin (named qualifier per type, or call `forType` inside each `single`),
  Micronaut and Spring (register the factory as a singleton, expose `forType` results as beans).

### Tests (in `id`)

- Literal bits: fixed clock, base `of(10, 42)`, `k = 4`; first type's first ID equals an expected `long` literal;
  second type's slot is 1.
- Two types in the same millisecond produce different `long` values.
- `forType` returns the same instance for the same class, across threads.
- Slot exhaustion throws; `n + k > 21` throws at `build()`.
- Per-type LID counters are independent (exhausting one type's hour does not wrap another's).
- `TypedIDGenerator.of(...)` delegates.
- Debugger (test utility) decodes typed IDs given `n + k`.

## Left to the builder

Javadoc wording, exception messages, internal field names, whether `forType` takes `Class<? extends T>` variants,
and the exact guide prose.
