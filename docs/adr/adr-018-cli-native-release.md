# ADR-018: The CLI is released as attested native binaries on the library's tags

**Status**: Accepted

## Context

The CLI is used from a shell and from ports' test tooling, so it should install with Homebrew or mise and start
instantly, without a JDK. The library's jars are signed with a GPG key that lives on a YubiKey, so they are always
built and deployed on the maintainer's machine; CI can never sign with that key. Neither Homebrew nor mise checks GPG
signatures on downloads anyway.

## Decision

- The CLI is compiled with GraalVM native-image. `mise run native` builds it locally with a GraalVM scoped to that
  task, so the library build stays on Corretto with `--release 17`.
- The CLI has no version of its own. It is released from the library's tag `vX.Y.Z`, so a binary decodes and
  generates exactly what that library version does.
- `.github/workflows/release-cli.yml` builds linux and darwin binaries on x86_64 and arm64 runners (native-image does
  not cross-compile), attests each tarball with GitHub build provenance and attaches them to the GitHub Release. mise
  installs from the release with its `github:` backend and verifies the attestation.
- The Homebrew tap `tnn/homebrew-tap` depends on the releases, not the other way round. Its formula is updated by hand
  from the release's `checksums.txt`; releases are infrequent, and this repository holds no tap token, formula
  template or Ruby.
- The workflow is started by hand on the tag, after the jars are on Central (docs/RELEASING.md), not on tag push.
  Running it on the tag makes the attestations name the released commit.

## Consequences

- No signing key in CI. Trust in a binary comes from the attestation, checkable with `gh attestation verify`.
- A CLI-only fix needs a library patch release.
- A version reaches mise and Homebrew only after it is on Central. Homebrew lags until the formula is updated.
- The release workflow can only be tested by releasing; pull requests build and test the Linux binary to catch
  native-only breakage earlier.
