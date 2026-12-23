#!/bin/bash
set -e
R="$PWD"; P=$(echo "$R"/work/*); G="$R/tooling/gradle/gradle-8.14.3/lib"; W="$R/tooling/source-check"; mkdir -p "$W/classes" "$W/tests"
JARS=$(find "$R/tooling/jars" -name '*.jar' | paste -sd:)
cp="$R/tooling/android/platforms/android-36/android.jar:$G/kotlin-stdlib-2.0.21.jar:$JARS"
rm -rf "$W/classes" "$W/tests"; mkdir -p "$W/classes" "$W/tests"
java -Xmx1g -cp "$G/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$W/classes" $(find "$P/tools/pdf/src/main/java" -name '*.kt') > "$W/compile.log" 2>&1 || { cat "$W/compile.log"; exit 1; }
cp="$W/classes:$G/kotlin-stdlib-2.0.21.jar:$R/tooling/jars/junit.jar:$R/tooling/jars/hamcrest.jar:$R/tooling/jars/libarchive.jar"
java -Xmx512m -cp "$G/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xfriend-paths="$W/classes" -classpath "$cp" -d "$W/tests" $(find "$P/tools/pdf/src/test/java/com/jc/pdf/documents" -name '*.kt') > "$W/test-compile.log" 2>&1 || { cat "$W/test-compile.log"; exit 1; }
set -o pipefail
java -cp "$W/tests:$cp" org.junit.runner.JUnitCore $(find "$P/tools/pdf/src/test/java/com/jc/pdf/documents" -name '*Test.kt' -printf 'com.jc.pdf.documents.%f\n' | sed 's/\.kt$//') | tee "$W/test.log"
