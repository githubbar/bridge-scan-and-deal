cd /tmp/rel/bench; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=; KS=/home/claude/ext/k21/kotlinc/lib/kotlin-stdlib.jar; J=${1:-/tmp/cs/t10.jar}
CP=big/out:$J:$KS:/tmp/cs/libs.jar:/tmp/cs/android-patched.jar; mkdir -p shots drv; find data -type f -delete 2>/dev/null
javac -nowarn -cp $CP -d drv Drive.java 2>&1 | grep -A2 error; java -Xverify:none -Djava.awt.headless=true -cp drv:big/out:$J:$KS:libs52.jar:/tmp/cs/android-patched.jar Drive 2>&1 | grep -v "Picked\|deprecated"
