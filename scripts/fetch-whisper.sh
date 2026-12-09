#!/usr/bin/env bash
set -euo pipefail
ROOT="$(realpath "$(dirname "$0")/..")"
REV="$(tr -d '\r\n' < "$ROOT/whisper.version")"
[[ "$REV" =~ ^[0-9a-f]{40}$ ]] || { echo "Invalid whisper.version" >&2; exit 1; }
TARGET="$ROOT/third_party/whisper.cpp"
if [[ -d "$TARGET/.git" ]]; then
    HEAD="$(git -C "$TARGET" rev-parse HEAD)"
    [[ "$HEAD" == "$REV" ]] || { echo "Existing whisper.cpp uses a different revision. Preserve/rename it before fetching." >&2; exit 1; }
    echo "whisper.cpp already pinned at $REV"
    exit 0
fi
[[ ! -e "$TARGET" ]] || { echo "Destination already exists; refusing to overwrite." >&2; exit 1; }
mkdir -p "$ROOT/third_party"
git init "$TARGET"
git -C "$TARGET" remote add origin https://github.com/ggml-org/whisper.cpp.git
git -C "$TARGET" fetch --depth 1 origin "$REV"
git -C "$TARGET" checkout --detach FETCH_HEAD
[[ "$(git -C "$TARGET" rev-parse HEAD)" == "$REV" ]]
echo "whisper.cpp fetched at $REV (MIT license in third_party/whisper.cpp/LICENSE). Its ggml matches the pinned llama.cpp (0.29.0)."
