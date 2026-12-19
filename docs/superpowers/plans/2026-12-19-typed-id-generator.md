# Typed ID Generators Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add `TypedIDGenerator<T>` and `TypedIDGeneratorFactory` so each entity type gets its own k-sortable counters
and lock, bound to its type at compile time, without cross-type numeric collisions.

**Architecture:** `TypedIDGenerator<T>` is a public interface. The factory resolves the base `NodeIdSupplier` once and
builds one `KSortableIDGenerator` per requested class with node ID `(podNode << k) | slot` and `n + k` node bits,
cached in a `ConcurrentHashMap<Class<?>, TypedIDGenerator<?>>`.

**Tech Stack:** Java 17 (`--release 17`), JUnit 5, Maven, checkstyle.

**Spec:** `docs/superpowers/specs/2026-12-19-typed-id-generator-design.md`

## Global Constraints

- Purely additive: no change to existing public signatures, bit layout, epoch, string forms, sort order or `serialVersionUID`.
- `id` module stays dependency-free; new types live in package `dk.ceti.jdentifiers.id` (already exported).
- Javadoc on all public API; no other comments unless they state a why. 4 spaces, 120 columns; `mvn -pl id verify` (checkstyle) must pass.
- Default `typeBits` = 4. Valid: `1 <= k` and `n + k <= 21`.
- Commits: Conventional Commits, scope `id` (`feat(id): ...`, `docs: ...`), ending with the `Co-Authored-By` trailer.

## Review Focus

1. Concurrent first `forType(X.class)` calls from many threads must yield one instance and one slot.
2. Two types minting in the same millisecond must never yield equal `long` values (the ADR-013 property).
3. Mutating the base builder after `TypedIDGeneratorFactory.builder(base)` must not change the factory.
4. `n + k == 21` is the boundary: allowed (1 counter bit); `22` rejected at `build()`.
5. Typed IDs must interleave by time with IDs from a plain `KSortableIDGenerator` (same timestamp bits).

---

### Task 1: `TypedIDGenerator` interface and `of(delegate)`

**Files:**
- Create: `id/src/main/java/dk/ceti/jdentifiers/id/TypedIDGenerator.java`
- Test: `id/src/test/java/dk/ceti/jdentifiers/id/TypedIDGeneratorTest.java`

**Interfaces:**
- Produces:
  `public interface TypedIDGenerator<T extends IDAble> { ID<T> identifier(); LID<T> localIdentifier(); GID<T> globalIdentifier(); static <T extends IDAble> TypedIDGenerator<T> of(IDGenerator delegate); }`

- [ ] **Step 1: Write failing tests** in `TypedIDGeneratorTest`:
  - `of_delegates_each_method`: a stub `IDGenerator` returning `ID.fromLong(1)`, `LID.fromInt(2)`, `GID.fromUuid(new UUID(3, 4))`; `TypedIDGenerator<User> gen = TypedIDGenerator.of(stub)`; assert the three values equal those.
  - `of_rejects_null`: `assertThrows(NullPointerException.class, () -> TypedIDGenerator.of(null))`.
- [ ] **Step 2: Run** `mvn -q -pl id test -Dtest=TypedIDGeneratorTest` — expect compilation failure (type missing).
- [ ] **Step 3: Implement** the interface; `of` uses `Objects.requireNonNull(delegate, "delegate")` and returns a lambda-free anonymous/private implementation delegating to `delegate.<T>identifier()` etc. Javadoc states `of` binds the type only and adds no counter isolation.
- [ ] **Step 4: Run** the same command — expect PASS.
- [ ] **Step 5: Commit** `feat(id): add TypedIDGenerator interface`.

### Task 2: `TypedIDGeneratorFactory`

**Files:**
- Create: `id/src/main/java/dk/ceti/jdentifiers/id/TypedIDGeneratorFactory.java`
- Modify: `id/src/main/java/dk/ceti/jdentifiers/id/KSortableIDGenerator.java` (Builder: package-private accessor `NodeIdSupplier nodeIdSupplierOrDefault()` returning the set supplier or `NodeIdStrategies.auto(DEFAULT_NODE_BITS)`)
- Test: `id/src/test/java/dk/ceti/jdentifiers/id/TypedIDGeneratorFactoryTest.java`

**Interfaces:**
- Consumes: `TypedIDGenerator<T>` (Task 1).
- Produces:
  - `public static TypedIDGeneratorFactory.Builder builder(KSortableIDGenerator.Builder base)` — copies `base` immediately.
  - `Builder typeBits(int k)`; `TypedIDGeneratorFactory build()` (throws `IllegalArgumentException` if `k < 1` or `n + k > 21`).
  - `public <T extends IDAble> TypedIDGenerator<T> forType(Class<T> type)` — NPE on null; `IllegalStateException` when `2^k` types are already assigned (message names the limit and `typeBits`).
  - `public int typeBits()`, `public int nodeBits()` (= `n + k`).

Test setup: `Clock.fixed(Instant.ofEpochMilli(KSortableIDGenerator.DEFAULT_EPOCH_MS + 60_000), ZoneOffset.UTC)`,
base `KSortableIDGenerator.builder().clock(clock).nodeId(NodeIdStrategies.of(10, 42))`, `k = 4`. Local marker
interfaces for extra types as needed (`User`, `Organization` exist in the test package).

- [ ] **Step 1: Write failing tests:**
  - `first_type_first_id_literal`: `factory.forType(User.class).identifier().asLong() == 0x3a9802a000L` (ts 60000, node `42<<4|0 = 672`, 14 node bits, counter 0).
  - `second_type_gets_slot_one_literal`: after `forType(User.class)`, `forType(Organization.class).identifier().asLong() == 0x3a9802a100L`.
  - `types_never_collide_in_same_ms`: 200 IDs each from User and Organization under the fixed clock; the union of `asLong()` values has size 400.
  - `forType_returns_same_instance`: `assertSame(forType(User.class), forType(User.class))`.
  - `forType_same_instance_across_threads`: 32 threads behind a `CountDownLatch` call `forType(User.class)`; one distinct instance; then `forType(Organization.class)` still yields `...a100L` (slot 1, so no slot was wasted).
  - `slot_exhaustion_throws`: `typeBits(1)`; two distinct types succeed; third throws `IllegalStateException` whose message contains `"typeBits"`.
  - `build_rejects_too_many_bits`: base `of(18, 0)`, `typeBits(4)` → `IllegalArgumentException`; base `of(17, 0)`, `typeBits(4)` builds and `nodeBits() == 21`.
  - `build_rejects_zero_type_bits`: `typeBits(0)` → `IllegalArgumentException` (at `typeBits` or `build`).
  - `base_mutation_after_builder_is_ignored`: create factory builder from base, then `base.nodeId(NodeIdStrategies.of(10, 7))`, build; first ID still `0x3a9802a000L`.
  - `lid_counters_are_independent`: base with `lidOverflowPolicy(LidOverflowPolicy.THROW)`; 4,096 `localIdentifier()` from User succeed and the 4,097th throws; Organization's first `localIdentifier()` still succeeds.
  - `typed_ids_interleave_with_plain_generator`: plain `KSortableIDGenerator` at ts 60000 and typed at ts 60001 (second fixed clock); typed ID `compareTo` plain > 0.
  - `default_type_bits_is_four`: `builder(base).build().typeBits() == 4`.
  - `debugger_decodes_typed_id`: `KSortableIDDebugger.debugId(id, factory.nodeBits(), DEFAULT_EPOCH_MS)` for the first User ID reports node `672` and counter `0`.
- [ ] **Step 2: Run** `mvn -q -pl id test -Dtest=TypedIDGeneratorFactoryTest` — expect compilation failure.
- [ ] **Step 3: Implement.** At `build()` resolve `p = supplier.nodeId()`, `n = supplier.nodeBits()` once. `forType` uses `computeIfAbsent`; inside it, take `slot = nextSlot++` (the map's per-key lock is not a global lock, so guard slot allocation with a `synchronized` block or `AtomicInteger` and check `< 1 << k` before building). Each generator: `TypedIDGenerator.of(base.copy().nodeId(NodeIdStrategies.of(n + k, (p << k) | slot)).build())`. Class Javadoc documents the bit budget (default `auto(10)` + 4 → 8 counter bits, 256 IDs/ms per type) and **one factory per process**.
- [ ] **Step 4: Run** the same command — expect PASS; then `mvn -q -pl id verify` — expect BUILD SUCCESS (checkstyle + all tests).
- [ ] **Step 5: Commit** `feat(id): add TypedIDGeneratorFactory with per-type node slots`.

### Task 3: ADR-016, README and DI guide

**Files:**
- Create: `docs/adr/adr-016-typed-id-generators.md`; `docs/guides/dependency-injection.md`
- Modify: `docs/adr/adr-000-index.md` (row 016); `docs/adr/adr-013-shared-counter-across-phantom-types.md` (status line: "Amended by ADR-016"); `README.md` (ADR table row 016, ADR-010 row note "LID part superseded by 014", module table adds `micronaut-data` and `exposed`, short "Typed generators" section after "Generation strategies")

- [ ] **Step 1: Write ADR-016** in the existing ADR format (Status Accepted; Amends ADR-013): context (LID exhaustion, contention, minting the wrong type), decision (interface + factory + slot layout + bit budget), consequences (one factory per process, slots may change across restarts and why that is safe, 256/ms default per type), alternatives rejected (B and C from the spec).
- [ ] **Step 2: Write the guide** with three short wiring examples: Koin (`single(named("User")) { factory.forType(User::class.java) }` or `forType` inside each `single`), Micronaut (`@Factory` producing `TypedIDGenerator<User>` beans), Spring (`@Bean TypedIDGenerator<User>`; Spring resolves generics). Factory is registered once as a singleton.
- [ ] **Step 3: Update README and index** as listed above.
- [ ] **Step 4: Verify** `mvn -q verify` at the repo root — BUILD SUCCESS.
- [ ] **Step 5: Commit** `docs: ADR-016 and dependency-injection guide for typed generators`.
