#!/usr/bin/env bash
# Writes the Homebrew formula for a jdentifiers CLI release to stdout.
# Usage: homebrew-formula.sh <version> <checksums.txt>
set -euo pipefail

version="$1"
checksums="$2"
base="https://github.com/tnn/jdentifiers/releases/download/v${version}"

sha() {
    local file="jdentifiers-${version}-$1.tar.gz"
    local sum
    sum="$(awk -v f="$file" '$2 == f || $2 == "*" f { print $1 }' "$checksums")"
    if [[ ! "$sum" =~ ^[0-9a-f]{64}$ ]]; then
        echo "no sha256 for $file in $checksums" >&2
        exit 1
    fi
    echo "$sum"
}

declare -A sums
for target in darwin-arm64 darwin-x86_64 linux-arm64 linux-x86_64; do
    sums[$target]="$(sha "$target")"
done

asset() {
    cat <<RUBY
      url "${base}/jdentifiers-${version}-$1.tar.gz"
      sha256 "${sums[$1]}"
RUBY
}

cat <<RUBY
class Jdentifiers < Formula
  desc "Decode and check jdentifiers ID, LID and GID values"
  homepage "https://github.com/tnn/jdentifiers"
  version "${version}"
  license "Apache-2.0"

  on_macos do
    on_arm do
$(asset darwin-arm64)
    end
    on_intel do
$(asset darwin-x86_64)
    end
  end

  on_linux do
    on_arm do
$(asset linux-arm64)
    end
    on_intel do
$(asset linux-x86_64)
    end
  end

  def install
    bin.install "jdentifiers"
  end

  test do
    assert_match "jdentifiers #{version}", shell_output("#{bin}/jdentifiers --version")
    assert_match "node       10 bits = 42", shell_output("#{bin}/jdentifiers explain 0ccc07b81c02a000")
  end
end
RUBY
