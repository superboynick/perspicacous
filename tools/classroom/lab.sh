#!/bin/sh
set -e
cd "$(dirname "$0")"
os=$(uname -s)
case "$os" in
  MINGW*|MSYS*|CYGWIN*) exec ./Lab.cmd "$@" ;;
esac
case "$1" in
  maze)
    javac --release 17 -encoding UTF-8 -cp src/main/java -sourcepath src/main/java -d out MazeLab.java
    exec java -cp "out:src/main/resources" MazeLab
    ;;
  test)
    javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath "src/main/java:src/test/java" -d out src/test/java/bell/GameChecks.java
    exec java -cp "out:src/main/resources:src/test/resources:lib/*" bell.GameChecks
    ;;
esac

javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out src/main/java/bell/Launcher.java
cp="out:src/main/resources:lib/*"
if [ "$os" = Darwin ]; then
  exec java -XstartOnFirstThread -cp "$cp" bell.Launcher "$@"
fi
exec java -cp "$cp" bell.Launcher "$@"
