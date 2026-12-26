#!/bin/sh
cd "$(dirname "$0")/.."
mkdir -p out
javac -encoding UTF-8 -d out backend/src/toc/*.java || exit 1
java -cp out toc.Server "${1:-8080}" frontend
