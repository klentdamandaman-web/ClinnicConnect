#!/bin/sh
# Compiles the Java sources and copies the browser files (web/) into out/web so the server can load them.
mkdir -p out && javac --release 17 -d out $(find src -name '*.java') && rm -rf out/web && cp -r web out/web && echo built
