# ADR-016: Typed ID generators with per-type node slots

**Status**: Accepted
**Amends**: [ADR-013](adr-013-shared-counter-across-phantom-types.md)

## Context

Applications typically register one `KSortableIDGenerator` in their IoC container and inject it into every service.
Three problems follow:

- **LID pool exhaustion.** Every `LID<T>` minted from that generator draws from one 12-bit counter (4,096 per hour).
  A busy type wraps it early for every other type.
- **Lock contention.** Unrelated services contend on the same per-width lock (ADR-012).
- **Minting the wrong type.** `IDGenerator.identifier()` is a generic method, so any service holding a generator can
  mint any `ID<T>`; nothing stops a user service from minting an `ID<Organization>`.

ADR-013 rejected per-type counters because independent generators with the same node ID produce the same `long` for
the first ID of every millisecond, breaking cross-type numeric uniqueness. It listed a `TypedIDGeneratorFactory`
wrapper among the rejected alternatives on that ground.

## Decision

Add a `TypedIDGenerator<T>` interface whose methods return only `T`-typed identifiers, and a `TypedIDGeneratorFactory`
that hands out one k-sortable generator per entity type.

The factory reserves `k` **type bits** (default 4, i.e. 16 types) between the node ID and the counter:

```
[42-bit timestamp | node (n bits) | slot (k bits) | counter (22 - n - k bits)]
```

`forType(Class<T>)` assigns slots 0, 1, 2, … in first-request order and caches one generator per class. Each generator
is a `KSortableIDGenerator` with node ID `(node << k) | slot` and `n + k` node bits. Within one process every type
therefore has a distinct node value, and `ID`s of different types never share a `long`: ADR-013's safety property
holds for `ID` without a shared counter. `GID`s stay unique through their 62 random bits. `LID` has no node field, so
each type's LID counter starts at 0 every hour and **LID values repeat across types by design**; LIDs are only unique
within their composite key (README, "When NOT to use k-sortable LID").

The type bits come from the counter, not the node ID, so node IDs keep their size and collision behaviour. With the
default `auto(10)` and `k = 4`, each type can mint 256 IDs per millisecond per node before blocking until the next
millisecond (ADR-010). `n + k` must not exceed 21.

`TypedIDGenerator.of(IDGenerator)` binds an existing generator to a type without isolation, for random generation
(ADR-004) and tests.

## Consequences

- Purely additive. No existing type, layout, epoch, string form or sort order changes. Typed identifiers use the
  existing 64-bit layout and interleave by time with identifiers from any other generator.
- Per-type LID counters are independent, multiplying LID capacity by the number of types. The cost: the first LID
  of every type in every hour is the same number. Never store LIDs of different types where the number alone
  identifies the row.
- **One factory per process.** Two factories with the same node ID assign the same slots and collide. In a container
  the factory must be a singleton.
- **No plain generator with the same node ID alongside the factory.** A plain `KSortableIDGenerator`'s counter
  overlaps the slot bits: its value `slot << (22 - n - k) | c` equals the typed generator's `(slot, c)`. During a
  migration, give the remaining plain generator a different node ID or route all minting through the factory.
- Slot assignment depends on request order and may change across restarts. This is safe: identifiers minted after a
  restart carry later timestamps.
- Every entity type uses a slot. Exceeding `2^k` types fails loudly on the first request for the extra type.
- Decoding a typed ID's bit layout (e.g. with the debugging utility) requires `n + k` node bits.

## Alternatives rejected

### Per-type `NodeIdSupplier` in container configuration

No new concept in the library, but uniqueness depends on every deployment assigning distinct node IDs per type. A
configuration mistake collides silently.

### One generator with a `Class`-keyed counter map

Same bit layout, but a single object stays on the hot path for every type, and `IDGenerator` would need a
`Class<T>` parameter (see ADR-013).
