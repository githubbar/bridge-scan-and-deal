#!/bin/sh
# Compiles the card reader for the browser. Needs clang and wasm-ld.
set -e; cd "$(dirname "$0")"
clang --target=wasm32 -msimd128 -mbulk-memory -O3 -ffp-contract=fast -fno-math-errno -ffreestanding -nostdlib -fvisibility=hidden \
  -Wl,--no-entry -Wl,--export-dynamic -Wl,--strip-all -Wl,-z,stack-size=65536 -o ../app/cardnet.wasm web.c
