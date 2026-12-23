#!/bin/bash
set -euo pipefail
R="$PWD"; P=$(echo work/*); B="$R/tooling/android/build-tools/36.0.0"; G="$R/tooling/gradle/gradle-8.14.3/lib"; W="$R/tooling/recovery"; mkdir -p "$W/app-dex" "$W/base"
(cd tooling/source-check/classes && zip -qr "$W/app.jar" .)
args=(); for j in "$G/kotlin-stdlib-2.0.21.jar" "$R"/tooling/jars/*.jar; do case "$j" in */junit.jar|*/hamcrest.jar|*/libarchive.jar) continue;; esac; args+=(--classpath "$j"); done
"$B/d8" --min-api 28 --lib "$R/tooling/android/platforms/android-36/android.jar" "${args[@]}" --output "$W/app-dex" "$W/app.jar" "$R/tooling/jars/libarchive.jar" > "$W/d8.log" 2>&1
unzip -oq inputs/JCDocuments-0.5.0-Plugin.apk 'classes*.dex' -d "$W/base"
D=$(find tooling/dexlib -name '*.jar' | paste -sd:)
java --module jdk.compiler/com.sun.tools.javac.Main -cp "$D" -d "$W" "$P/docs/documents/recovery-060/VerifyDex.java"
java -cp "$W:$D" VerifyDex "$W/base/classes.dex" "$W/base/classes2.dex" "$W/base/classes3.dex" "$W/app-dex/classes.dex" | tee "$W/dex.log"
python "$P/docs/documents/recovery-060/package.py"
mkdir -p "$W/private"; chmod 700 "$W/private"
unzip -p inputs/JC-Hub-0.10.7-Orbit-Flow-Source.zip JC-Hub/signing/preview-debug.keystore > "$W/private/original.keystore"; chmod 600 "$W/private/original.keystore"
"$B/zipalign" -f -P 16 4 "$W/unsigned.apk" "$W/aligned.apk"
"$B/apksigner" sign --ks "$W/private/original.keystore" --ks-key-alias androiddebugkey --ks-pass pass:YOUR_PASSWORD --key-pass pass:YOUR_PASSWORD --v4-signing-enabled false --out output/JCDocuments-0.6.0-Plugin.apk "$W/aligned.apk"
rm -f "$W/private/original.keystore"
"$B/apksigner" verify --verbose --print-certs output/JCDocuments-0.6.0-Plugin.apk | tee "$W/signature.log"
"$B/aapt" dump badging output/JCDocuments-0.6.0-Plugin.apk | head -10 | tee "$W/badging.log" || true
"$B/zipalign" -c -P 16 4 output/JCDocuments-0.6.0-Plugin.apk
python - <<'PY'
import zipfile,re,hashlib
with zipfile.ZipFile('inputs/JCDocuments-0.5.0-Plugin.apk') as a,zipfile.ZipFile('output/JCDocuments-0.6.0-Plugin.apk') as b:
 assert b.testzip() is None
 def skip(n):return n in ('AndroidManifest.xml','classes3.dex','META-INF/MANIFEST.MF') or (n.startswith('META-INF/') and n.upper().endswith(('.SF','.RSA','.DSA','.EC')))
 names=[n for n in a.namelist() if not skip(n)]
 assert set(names)=={n for n in b.namelist() if not skip(n) and not n.endswith('/libarchive-jni.so') and not n.startswith('assets/licenses/libarchive-')}
 assert len([n for n in b.namelist() if n.endswith('/libarchive-jni.so')])==4
 for n in names:assert a.read(n)==b.read(n),n
 print('PASS:',len(names),'unchanged APK resource and dependency entries')
PY
