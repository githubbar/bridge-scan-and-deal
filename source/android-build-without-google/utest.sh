# usage: utest.sh APPJAR ; runs the pure tests against that jar
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=; cd /home/claude/out/CardScan/app-source/app; J=$(ls /opt/gradle*/lib/junit-4*.jar | head -1):$(ls /opt/gradle*/lib/hamcrest-core*.jar | head -1); T=$(mktemp -d)
/home/claude/ext/k21/kotlinc/bin/kotlinc src/test/java/com/leykin/cardscan/{LogicTest,LiveLogicTest,BoardFileTest,LibraryTest}.kt -jvm-target 1.8 -cp $1:$J:/tmp/cs/android-patched.jar -Xfriend-paths=$1 -d $T/t.jar 2>&1 | grep error
java -Xverify:all -cp $T/t.jar:${2:-$1}:/home/claude/ext/k21/kotlinc/lib/kotlin-stdlib.jar:$J:/tmp/cs/android-patched.jar org.junit.runner.JUnitCore com.leykin.cardscan.{LogicTest,LiveLogicTest,BoardFileTest,LibraryTest} 2>&1 | grep -v "^\s*at \|Picked" | tail -${3:-12}
