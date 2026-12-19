# Releasing

A release publishes two things from the same tag `vX.Y.Z`:

| What | Built and signed | Where |
|---|---|---|
| Library jars (`id` and the adapters) | On the maintainer's machine, GPG-signed with the release key on a YubiKey | Maven Central |
| CLI native binaries | By `.github/workflows/release-cli.yml`, with GitHub build provenance attestations | GitHub Release, which mise installs from |
| Homebrew formula | By hand, from the GitHub Release | `tnn/homebrew-tap` |

The release key never leaves the YubiKey, so CI cannot sign jars and the Maven release is always run by hand. The
CLI cannot be built by hand: native-image does not cross-compile, and the four targets need four runners. The
workflow is started by hand, on the tag, once the jars are on Central, so a version never reaches Homebrew or mise
before it reaches Central.

Only the maintainer releases. Agents never run these steps.

## One-time setup

- **GPG:** the YubiKey's OpenPGP card holds the signing key (`823530114E2DD3978337EEBCC29FC74527E147CD`). With the
  key plugged in, `gpg --card-status` lists it and `echo test | gpg --clearsign` asks for the PIN.
- **Central:** a user token from [central.sonatype.com](https://central.sonatype.com/) in `~/.m2/settings.xml` under
  the server id `central`:

  ```xml
  <servers>
    <server>
      <id>central</id>
      <username>TOKEN_USERNAME</username>
      <password>TOKEN_PASSWORD</password>
    </server>
  </servers>
  ```

- **Git:** `git config user.signingkey 823530114E2DD3978337EEBCC29FC74527E147CD`, so `git tag -s` signs with the same
  key.
- **Homebrew:** a clone of [tnn/homebrew-tap](https://github.com/tnn/homebrew-tap). The tap depends on this
  repository's releases, not the other way round: nothing here writes to it.

## Steps

1. **Bump the version** on an up-to-date `main`, in one commit named after the release:

   ```sh
   mvn versions:set -DnewVersion=X.Y.Z -DgenerateBackupPoms=false
   git grep -n 'OLD.VERSION' -- '*pom.xml'   # must print nothing
   mvn verify
   git commit -am "Release X.Y.Z"
   ```

2. **Deploy to Central** with the YubiKey plugged in. This builds sources and Javadoc jars, signs everything and
   uploads a deployment that is not yet published (`autoPublish` is off). The unpublished modules (`benchmarks`,
   `debug`, `cli`) are skipped.

   ```sh
   mvn -Prelease deploy
   ```

   Check the deployment at [central.sonatype.com/publishing](https://central.sonatype.com/publishing/deployments),
   then press **Publish**. Wait until `https://repo1.maven.org/maven2/dk/ceti/jdentifiers/jdentifiers-id/X.Y.Z/`
   exists.

3. **Tag and push**, with a signed tag:

   ```sh
   git tag -s vX.Y.Z -m "Release X.Y.Z"
   git push origin main vX.Y.Z
   ```

4. **Release the CLI** by running the workflow on the tag:

   ```sh
   gh workflow run release-cli.yml --ref vX.Y.Z
   gh run watch   # pick the new "Release CLI" run
   ```

   It checks that the tag matches the project version, builds and smoke-tests the native binary on linux and darwin
   for x86_64 and arm64, attests each tarball, creates the GitHub Release `vX.Y.Z` with the tarballs and
   `checksums.txt`. A tag with a `-` (such as `v1.0.0-rc1`) becomes a pre-release.

   Running on the tag rather than on `main` matters: the attestations name the commit the workflow ran on.

5. **Check the release**, which mise installs from directly:

   ```sh
   gh release download vX.Y.Z -p 'jdentifiers-X.Y.Z-linux-x86_64.tar.gz'
   gh attestation verify jdentifiers-X.Y.Z-linux-x86_64.tar.gz -R tnn/jdentifiers
   mise use -g github:tnn/jdentifiers@X.Y.Z && jdentifiers --version
   ```

6. **Update the Homebrew formula** in the tap, skipping pre-releases. The tap's README has the formula and the steps:
   set `version` and the four `sha256` values from the release's `checksums.txt`, then test and push.

   ```sh
   gh release download vX.Y.Z -R tnn/jdentifiers -p checksums.txt -O -
   ```

## When something fails

- **Central deployment rejected:** drop it in the Central portal, fix, and run step 2 again. Nothing is public yet.
- **CLI workflow fails before the release job:** nothing is published. Re-run it if a runner flaked. If the build
  itself is broken, fix it on `main` and release a new patch version; the tag is already on Central and is never
  moved.
- **Homebrew formula fails `brew test` or `brew audit`:** fix the formula in the tap. The GitHub Release and mise are
  unaffected.
