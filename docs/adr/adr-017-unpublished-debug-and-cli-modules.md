# ADR-017: Decoding and the CLI live in unpublished modules

**Status**: Accepted

## Context

A k-sortable identifier's timestamp, node and counter are invisible in its hex form. When a generator test fails,
here or in a port such as jdentifiers-go, the cause (two IDs in one millisecond, a wrapped counter, a clock that went
back, the wrong node bits) had to be decoded by hand. The only decoder, `KSortableIDDebugger`, sat in `id`'s test
sources, where nothing outside those tests could use it.

The layout is not stored in the identifier (ADR-004), so a decoder needs the generator's node bits, type bits
(ADR-016) and LID epoch as input.

## Decision

Add two modules that are never published to Maven Central:

- **`debug`** decodes ID, LID and GID into their fields given a `Layout`, and checks a sequence of identifiers for
  clock regressions, counter wraps and repeated values. It depends on `id` only.
- **`cli`** is the `jdentifiers` command (picocli) on top of `debug`: `explain` decodes, `generate` mints.

`KSortableIDDebugger` is removed; its tests move to `debug` as literal-output tests.

`generate` exists so ports can check their generators against this one. `--clock` feeds the k-sortable generator a
scripted clock through the public `Builder.clock(Clock)`, which with `--node-id` makes ID and LID output reproducible.
GID randomness (the counter's starting value and `rand_b`) stays internal to `KSortableIDGenerator`: making it
injectable would add public API to `id` for the sake of tests, so ports compare only a GID's timestamp, version and
counter step.

## Consequences

- `id` stays dependency-free, and its public API does not grow. Decoding output and CLI options can change without
  breaking anyone's build.
- `id`'s own tests cannot use `debug`, because `debug` depends on `id` and Maven rejects the cycle. Generator test
  failures in `id` show hex; paste it into `jdentifiers explain`.
- `debug` repeats the layout constants (42/22, 20/12, 48/12/62 bits, the 2020-01-01 epoch) rather than reading
  `id`'s package-private ones. They are part of the wire contract (ADR-005) and do not change.
