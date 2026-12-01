#!/usr/bin/env bash
# "Duch pracowni": Polish wake phrases. Whisper base (multilingual, int8) + Silero VAD, pinned by
# checksum. Weights stay out of git, like the Japanese models.
set -euo pipefail
repo_root="$(cd "$(dirname "$0")/.." && pwd)"
pl_dir="${1:-$repo_root/app/build/generated/polishAssets/pl}"
checksums="$repo_root/app/src/main/assets/pl/SHA256SUMS"
if [[ -d "$pl_dir" ]] && (cd "$pl_dir" && sha256sum --check --status "$checksums"); then
  echo "Polish models already verified."
  exit 0
fi
download_dir="$(mktemp -d)"
trap 'rm -rf "$download_dir"' EXIT
model_name=sherpa-onnx-whisper-base
release_url=https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models
curl --fail --location --retry 3 --connect-timeout 20 --max-time 900 \
  "$release_url/$model_name.tar.bz2" -o "$download_dir/model.tar.bz2"
curl --fail --location --retry 3 --connect-timeout 20 --max-time 120 \
  "$release_url/silero_vad.onnx" -o "$download_dir/silero_vad.onnx"
(
  cd "$download_dir"
  printf '%s\n' \
    '911b2083efd7c0dca2ac3b358b75222660dc09fb716d64fbfc417ba6c99ff3de  model.tar.bz2' \
    '9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6  silero_vad.onnx' \
    | sha256sum --check
  tar -xjf model.tar.bz2 "$model_name/base-encoder.int8.onnx" \
    "$model_name/base-decoder.int8.onnx" "$model_name/base-tokens.txt"
)
mkdir -p "$download_dir/verified"
cp "$download_dir/$model_name/base-encoder.int8.onnx" "$download_dir/verified/encoder.int8.onnx"
cp "$download_dir/$model_name/base-decoder.int8.onnx" "$download_dir/verified/decoder.int8.onnx"
cp "$download_dir/$model_name/base-tokens.txt" "$download_dir/verified/tokens.txt"
cp "$download_dir/silero_vad.onnx" "$download_dir/verified/silero_vad.onnx"
(cd "$download_dir/verified" && sha256sum --check "$checksums")
mkdir -p "$pl_dir"
for file in encoder.int8.onnx decoder.int8.onnx tokens.txt silero_vad.onnx; do
  cp "$download_dir/verified/$file" "$pl_dir/$file.tmp"
  mv "$pl_dir/$file.tmp" "$pl_dir/$file"
done
