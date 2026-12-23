#!/bin/bash
set -e
cd "$(dirname "$0")"
get(){ curl -fsSL --retry 2 --max-time 180 "$1" -o "$2"; }
m=https://repo.maven.apache.org/maven2
g=https://dl.google.com/dl/android/maven2
get https://services.gradle.org/distributions/gradle-8.14.3-bin.zip download/gradle.zip & 
get https://dl.google.com/android/repository/repository2-1.xml download/repo.xml &
get "$m/me/zhanghai/android/libarchive/library/1.1.7/library-1.1.7.aar" jars/libarchive.aar &
get "$m/me/zhanghai/android/libarchive/library/1.1.7/library-1.1.7-sources.jar" download/libarchive-src.jar &
get "$m/com/tom-roush/pdfbox-android/2.0.27.0/pdfbox-android-2.0.27.0.aar" jars/pdfbox.aar &
get "$m/junit/junit/4.13.2/junit-4.13.2.jar" jars/junit.jar &
get "$m/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar" jars/hamcrest.jar &
get "$m/org/smali/dexlib2/2.5.2/dexlib2-2.5.2.jar" dexlib/dexlib2.jar &
get "$m/com/google/guava/guava/27.1-android/guava-27.1-android.jar" dexlib/guava.jar &
get "$m/com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar" dexlib/jsr305.jar &
for spec in 'com/google/mlkit/text-recognition/16.0.1' 'com/google/mlkit/common/18.11.0' 'com/google/mlkit/vision-common/17.3.0' 'com/google/mlkit/vision-interfaces/16.3.0' 'com/google/mlkit/text-recognition-bundled-common/17.0.0' 'com/google/android/gms/play-services-mlkit-text-recognition/19.0.1' 'com/google/android/gms/play-services-mlkit-text-recognition-common/19.1.0' 'com/google/android/gms/play-services-base/18.5.0' 'com/google/android/gms/play-services-basement/18.4.0' 'com/google/android/gms/play-services-tasks/18.2.0' 'com/google/android/odml/image/1.0.0-beta1'; do 
  ver=${spec##*/}; artifact=${spec%/*}; artifact=${artifact##*/}; get "$g/$spec/$artifact-$ver.aar" "jars/$artifact.aar" &
done
wait
python - <<'PY'
import xml.etree.ElementTree as E
root=E.parse('download/repo.xml').getroot()
for p in root.findall('remotePackage'):
 if p.attrib.get('path') in ('build-tools;36.0.0','platforms;android-36'):
  for a in p.findall('./archives/archive'):
   if a.findtext('host-os') in (None,'linux'):
    print(p.attrib['path'],a.findtext('complete/url'))
PY
unzip -q download/gradle.zip -d gradle
for f in jars/*.aar; do unzip -p "$f" classes.jar > "${f%.aar}.jar"; done
