# The jdentifiers command line

`jdentifiers` decodes identifiers and generates them. It is a native binary for macOS and Linux on x86_64 and arm64,
built from the same tag as the library, so it decodes and generates exactly what that library version does.

## Install

```sh
brew install tnn/tap/jdentifiers
mise use -g github:tnn/jdentifiers
```

Each release tarball carries a GitHub build provenance attestation. mise checks it on install; to check a download
yourself:

```sh
gh attestation verify jdentifiers-X.Y.Z-linux-x86_64.tar.gz -R tnn/jdentifiers
```

## explain

Decodes identifiers into their wire forms and fields:

```console
$ jdentifiers explain 0ccc07b81c02a000
ID 0ccc07b81c02a000
  signed 922120511029420032 (BIGINT)   unsigned 922120511029420032   base64 DMwHuBwCoAA
  k-sortable (epoch 2020-01-01T00:00:00Z, 10 node bits)
  ├── timestamp  42 bits = 219850662000 ms   2026-12-19T13:37:42.000Z
  ├── node       10 bits = 42
  └── counter    12 bits = 0
```

Hex input is detected by length: 16 digits is an `ID`, 8 a `LID`, 32 or 36 (dashed) a `GID`. Decimal and Base64 need
`--from signed|unsigned|base64`, and `--type lid` for a decimal LID.

An identifier does not record how it was generated (ADR-004), so give the generator's configuration when it differs
from `KSortableIDGenerator`'s defaults:

| Option | Default | For |
|---|---|---|
| `--node-bits N` | 10 | IDs from a generator with a different node size |
| `--type-bits K` | 0 | IDs from a `TypedIDGeneratorFactory`; prints node and slot separately |
| `--lid-epoch INSTANT` | 2020-01-01T00:00:00Z | LIDs from a generator with a custom epoch |

### Sequences

Given several identifiers, as arguments or one per line on stdin, `explain` reads them in the order they were minted
and flags each consecutive pair that is not strictly increasing, with the reason:

```console
$ jdentifiers explain 0000003a9802afff 0000003a9802a000 0000003a9802a000
...
sequence: 2 problems
  #1 → #2  not increasing: counter went down from 4095 to 0 at the same timestamp and node (counter wrap or collision)
  #2 → #3  repeated: same timestamp, node and counter (collision)
```

Surrounding punctuation such as `<…>`, `[…]` and commas is ignored, so IDs can be pasted from an assertion message.
Version 4 GIDs are random and never compared.

Exit codes: 0 when everything decoded and the sequence is strictly increasing, 1 when it is not, 2 on invalid input.

## generate

Mints identifiers with a `KSortableIDGenerator`, or a `RandomIDGenerator` with `--random`. `g` is short for
`generate`.

```sh
jdentifiers generate              # one ID
jdentifiers g 1000 --type lid     # 1,000 LIDs, one per line
jdentifiers g 5 -t gid -d space   # five GIDs on one line
```

| Option | Default | |
|---|---|---|
| `COUNT` | 1 | How many identifiers |
| `-t`, `--type id\|lid\|gid` | id | |
| `-d`, `--delimiter newline\|space\|tab` | newline | |
| `--random` | | `RandomIDGenerator` instead of `KSortableIDGenerator` |
| `--node-bits N`, `--node-id NODE` | 10, detected | Node of k-sortable IDs; detected from MAC address or hostname |
| `--lid-epoch INSTANT` | 2020-01-01T00:00:00Z | Epoch of k-sortable LIDs |

Counters start at zero in every run, so LIDs, and IDs minted in the same millisecond with the same node ID, repeat
across runs. The 4,097th LID in one run fails with exit code 1 rather than wrapping. Invalid options exit 2.

## Build it yourself

On the JVM:

```sh
mvn -pl cli -am package -DskipTests
java -jar cli/target/jdentifiers-cli.jar explain 0ccc07b81c02a000
```

As a native binary, with GraalVM installed by mise for this task only. native-image needs a C toolchain
(`build-essential zlib1g-dev` on Debian/Ubuntu, Xcode command line tools on macOS). The task also runs
`NativeBinaryIT` against the binary:

```sh
mise run native
cli/target/jdentifiers --version
```
