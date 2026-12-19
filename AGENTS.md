# AGENTS.md

jdentifiers is a public Java library on Maven Central (`dk.ceti.jdentifiers`) of phantom-typed identifiers: `LID` (32-bit), `ID` (64-bit) and `GID` (128-bit UUID v4/v7), plus random and k-sortable generators. Read [README.md](README.md) for the model and bit layouts, and [docs/adr/](docs/adr/adr-000-index.md) for why things are the way they are.

## Build

```sh
mvn verify                          # all modules; checkstyle runs in validate
mvn -pl id test                     # core only
mvn -pl id test -Dtest=GIDTest#name # one test
mvn -pl benchmarks package && java -jar benchmarks/target/benchmarks.jar <Pattern>   # JMH
```

The toolchain comes from `mise.toml` (JDK 25). Sources compile with `--release 17`. CI builds on JDK 21 (Temurin) and 25 (Corretto); see `.github/workflows/build.yml`.

## Modules

| Module | Role |
|---|---|
| `id` | Core types and generators. JPMS module (`module-info.java`); zero runtime dependencies. |
| `jackson`, `kotlinx-serialization`, `micronaut`, `micronaut-data`, `exposed`, `spring`, `ktor` | Adapters for one framework each. Each depends on `id` only, plus that framework. |
| `benchmarks` | JMH; never published. |
| `debug` | Decodes k-sortable identifiers and checks sequences; depends on `id` only. Never published. |
| `cli` | The `jdentifiers` command (picocli) on top of `debug`; native image via `mise run native`. Never published. |

## Rules

- **The public API and wire forms are a contract.** Downstream code you cannot see (ceti-energy, other consumers) stores these values in databases, JSON and Kafka. Never change the bit layout, hex/UUID string form, `serialVersionUID`, sort order (unsigned, per ADR-001) or epoch (ADR-005). Add rather than rename; deprecate before removing; call out any binary or source incompatibility explicitly.
- **Decisions live in ADRs.** A change that contradicts an ADR needs a new ADR that supersedes it. Read the relevant ADR before touching generators, comparison, encoding or thread safety.
- **`id` stays dependency-free.** Framework code goes in an adapter module.
- **Tests:** a bug fix adds a test at the lowest layer that would have caught it. Format changes get a test against a literal of the expected string or bytes, not just a round-trip.
- **Style:** `.editorconfig` (4 spaces, 120 columns) and `checkstyle.xml`, which fails the build. Default to no comments; Javadoc on public API is expected.
- **Commits:** Conventional Commits with the module as scope, e.g. `feat(id): ...`, `bench(id): ...`, `chore: ...`. Work on a branch and open a PR.
- **Releases** (`-Prelease`, GPG signing, Central publishing) are done by the maintainer only. Never run them, and never push a `v*` tag: it triggers `.github/workflows/release-cli.yml`, which publishes the CLI binaries to a GitHub Release and the formula to `tnn/homebrew-tap`.
