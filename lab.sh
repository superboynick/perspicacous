#!/bin/sh
set -e
cd "$(dirname "$0")"
os=$(uname -s)
case "$os" in
  MINGW*|MSYS*|CYGWIN*) exec ./Lab.cmd "$@" ;;
esac

profile="-Duser.home=$PWD/classroom-data"
worksrc="workshop/src/main/java:src/main/java"
workres="workshop/src/main/resources:src/main/resources"
case "$1" in
  maze)
    javac --release 17 -encoding UTF-8 -cp src/main/java -sourcepath src/main/java -d out/maze MazeLab.java
    exec java "$profile" -cp "out/maze:src/main/resources" MazeLab
    ;;
  test)
    javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath "src/main/java:src/test/java" -d out/test src/test/java/bell/GameChecks.java
    exec java "$profile" -cp "out/test:src/main/resources:src/test/resources:lib/*" bell.GameChecks
    ;;
  paths)
    javac --release 17 -encoding UTF-8 -cp "$worksrc" -sourcepath "$worksrc" -d out/paths WorkshopLab.java
    exec java "$profile" -cp "out/paths:$workres" WorkshopLab
    ;;
  workshop|workshop-check)
    javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath "$worksrc" -d out/workshop workshop/src/main/java/bell/Workshop.java
    main=bell.Workshop
    cp="out/workshop:$workres:lib/*"
    if [ "$1" = workshop-check ]; then set -- --check; else shift; fi
    ;;
  *)
    javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out/game src/main/java/bell/Launcher.java
    main=bell.Launcher
    cp="out/game:src/main/resources:lib/*"
    ;;
esac

if [ "$os" = Darwin ]; then
  exec java -XstartOnFirstThread "$profile" -cp "$cp" "$main" "$@"
fi
exec java "$profile" -cp "$cp" "$main" "$@"
