#!/bin/sh
cd "$(dirname "$0")"
mkdir -p out
javac -d out src/toc/*.java || exit 1
java -cp out toc.Server "${1:-8080}" web
