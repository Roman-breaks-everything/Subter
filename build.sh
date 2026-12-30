#!/bin/sh
# Builds pilltap.apk without Gradle. Run from Git Bash or any other sh.
# Needs ANDROID_HOME (platform android-36, build-tools 37.0.0), JAVA_HOME (JDK 17 or newer) and KEY_PASS, the password
# of pilltap.keystore; the key is created on the first run. They can be written in the file build.local.
set -e
cd "$(dirname "$0")"
[ ! -f build.local ] || . ./build.local
: "${ANDROID_HOME:?}" "${JAVA_HOME:?}" "${KEY_PASS:?}"
BT=$ANDROID_HOME/build-tools/37.0.0; JAR=$ANDROID_HOME/platforms/android-36/android.jar; J=$JAVA_HOME/bin; X=; [ -f "$BT/aapt2" ] || X=.exe
rm -rf out; mkdir -p out/classes out/gen
"$BT/aapt2$X" compile --dir res -o out/res.zip
"$BT/aapt2$X" link --min-sdk-version 34 --target-sdk-version 36 -I "$JAR" --manifest AndroidManifest.xml --java out/gen -o out/u.apk out/res.zip
"$J/javac" -encoding UTF-8 -nowarn -source 17 -target 17 -classpath "$JAR" -d out/classes $(find src out/gen -name '*.java')
"$J/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --min-api 34 --lib "$JAR" --output out $(find out/classes -name '*.class')
(cd out && "$J/jar" uf u.apk classes.dex)
"$BT/zipalign$X" -f 4 out/u.apk out/a.apk
[ -f pilltap.keystore ] || "$J/keytool" -genkeypair -keystore pilltap.keystore -storepass "$KEY_PASS" -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Subter
export KEY_PASS
"$J/java" -jar "$BT/lib/apksigner.jar" sign --ks pilltap.keystore --ks-pass env:KEY_PASS --out pilltap.apk out/a.apk
"$J/java" -jar "$BT/lib/apksigner.jar" verify pilltap.apk && echo OK
