A k-sortable identifier carries a timestamp, a node ID and a counter, but the hex string doesn't show them. Today the only decoder is `KSortableIDDebugger`, which lives in the `id` module's test sources, so it can't be used against an ID taken from a log, a database row or a failing test. This issue adds a `cli` module whose first command explains an identifier.

## First use case: `jdentifiers explain`

```
$ jdentifiers explain 0ccc07b81c02a000
ID 0ccc07b81c02a000
  signed 922120511029420032 (BIGINT)   unsigned 922120511029420032   base64 DMwHuBwCoAA
  k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits)
  ├── timestamp  42 bits = 219850662000 ms   2026-12-19T13:37:42.000Z
  ├── node       10 bits = 42
  └── counter    12 bits = 0
```

The layout is not stored in the identifier (ADR-004), so `explain` takes the generator configuration as flags. The defaults match `KSortableIDGenerator`'s:

- `--node-bits N` (default 10)
- `--type-bits K` for IDs from `TypedIDGeneratorFactory` (ADR-016): the slot sits between the node and the counter, so print the node and the slot separately.
- `--lid-epoch <instant>` (default 2020-01-01T00:00:00Z)

Input form is detected by length: 16 hex digits is an ID, 8 is a LID, and a dashed or 32-digit UUID is a GID. Decimal and Base64 input need `--from signed|unsigned|base64`, because an 8-digit decimal is indistinguishable from LID hex. Several identifiers can be given at once, as arguments or one per line on stdin.

Per type, `explain` prints:

- **ID:** every wire form (hex, signed, unsigned, Base64), then timestamp as epoch offset and UTC instant, node (and slot), counter.
- **LID:** hex, signed, unsigned, then hour count and the UTC hour it starts, counter.
- **GID:** UUID and dashless form, MSB/LSB as signed longs, then version and variant. For version 7, also timestamp, counter (`rand_a`) and `rand_b`.

## Debugging test failures

This is the second reason for the command. When a generator test fails, the assertion message shows bare hex, and the cause (two IDs in the same millisecond, a counter that wrapped, a clock that went back, the wrong node bits) needs decoding by hand. That applies to Java tests here, and to Go tests in jdentifiers-go, whose IDs use the same layouts.

- With several identifiers, `explain` reads them as a sequence and flags each consecutive pair that is not strictly increasing, or that shares timestamp and node with a counter that went down (a wrap or a collision). Pasting the IDs from a failure message into the command should then say what went wrong.
- Move the decoding out of `KSortableIDDebugger` into a new `debug` module (depends on `id` only), and move its tests there, so test code and the CLI print the same explanation. `id`'s own tests cannot use `debug`, because `debug` depends on `id`.

## Scope

Build the `cli` module with `explain` only, run as a JVM jar (`java -jar cli/target/jdentifiers-cli.jar explain ...`). Planned later, each its own change:

- `generate` (k-sortable or random, `--count`)
- `convert` between forms
- `conformance`: writes the cross-language vectors file that jdentifiers-go currently generates with `testdata/java/Vectors.java`, so the vectors live with the library they describe.
- GraalVM native image. When this comes: `RandomIDGenerator` holds its `SecureRandom` in a static field, and native-image would seed it at build time unless that class is initialised at run time. Every binary would then mint the same "random" IDs, so the native build needs a test that two runs differ.

## Constraints

- The `cli` module depends on `id` and `debug`, plus an argument parser (picocli works with native image). Neither `debug` nor `cli` is published to Maven Central; set them up like `benchmarks`.
- `id` stays dependency-free and its public API is unchanged.

## Done when

- `explain` decodes every example in this issue, and output tests compare against literal expected text for an ID, a typed ID, a LID with a custom epoch, a v7 GID and a v4 GID.
- A sequence containing a wrapped counter and a repeated timestamp-node-counter triple is flagged.
- `KSortableIDDebugger` is gone from `id`'s test sources, and its tests pass in `debug`.
- `mvn verify` passes, and the README's module table lists `debug` and `cli`.
