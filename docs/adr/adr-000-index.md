# Architecture Decision Records

| ADR                                                       | Title                                                   | Status   |
|-----------------------------------------------------------|---------------------------------------------------------|----------|
| [ADR-001](adr-001-unsigned-comparison.md)                 | Unsigned comparison everywhere                          | Accepted |
| [ADR-002](adr-002-phantom-type-parameter.md)              | Phantom type parameter `<T extends IDAble>`             | Accepted |
| [ADR-003](adr-003-comparable-wildcard.md)                 | `Comparable<XID<?>>` wildcard                           | Accepted |
| [ADR-004](adr-004-opaque-types.md)                        | Opaque types, strategy in the generator                 | Accepted |
| [ADR-005](adr-005-custom-epoch.md)                        | Custom epoch 2020-01-01                                 | Accepted |
| [ADR-006](adr-006-big-endian-encoding.md)                 | Big-endian encoding                                     | Accepted |
| [ADR-007](adr-007-serializable-pinned-uid.md)             | `java.io.Serializable` with pinned `serialVersionUID`   | Accepted |
| [ADR-008](adr-008-securerandom-sha1prng.md)               | `SecureRandom` with SHA1PRNG                            | Accepted |
| [ADR-009](adr-009-clock-regression-policy.md)             | Clock regression policy                                 | Accepted |
| [ADR-010](adr-010-counter-overflow-policy.md)             | Counter overflow policy — block vs. throw               | Accepted |
| [ADR-011](adr-011-no-common-base-interface.md)            | No common base interface for ID types                   | Accepted |
| [ADR-012](adr-012-synchronized-thread-safety.md)          | Thread safety via `synchronized`                        | Accepted |
| [ADR-013](adr-013-shared-counter-across-phantom-types.md) | Shared counter across phantom types                     | Accepted (amended by ADR-016) |
| [ADR-014](adr-014-lid-overflow-wrap-default.md)           | LID counter overflow — wrap by default                  | Accepted |
| [ADR-015](adr-015-node-id-supplier.md)                    | `NodeIdSupplier` replaces nodeBits/nodeId/nodeIdFactory | Accepted |
| [ADR-016](adr-016-typed-id-generators.md)                 | Typed ID generators with per-type node slots            | Accepted |
| [ADR-017](adr-017-unpublished-debug-and-cli-modules.md)   | Decoding and the CLI live in unpublished modules        | Accepted |
| [ADR-018](adr-018-cli-native-release.md)                  | CLI released as attested native binaries on library tags | Accepted |
