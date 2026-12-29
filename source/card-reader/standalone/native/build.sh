#!/bin/sh
# usage: build.sh OUTDIR   (needs clang, lld and a JDK for jni.h)
set -e
cd "$(dirname "$0")"; J=${JAVA_HOME:-$(dirname $(dirname $(readlink -f $(which javac))))}/include
for t in aarch64:arm64-v8a x86_64:x86_64; do
  a=${t%%:*}; d=$1/${t##*:}; mkdir -p $d; x=; [ $a = x86_64 ] && x="-msse4.1"
  clang --target=$a-linux-android26 $x -O3 -ffp-contract=fast -fno-math-errno -ffreestanding -fPIC -fvisibility=hidden -fno-stack-protector -Wno-unused-command-line-argument -nostdlibinc -Ishim -I$J -I$J/linux -c cardnet.c -o $d/cardnet.o 
  ld.lld -shared -soname libcardnet.so --hash-style=both -z max-page-size=16384 -z noexecstack -z now --no-undefined --gc-sections -s $d/cardnet.o -o $d/libcardnet.so; rm $d/cardnet.o
done
