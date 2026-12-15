#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
bt=${BUILD_TOOLS:-$sdk/build-tools/35.0.0}
api=${ANDROID_JAR:-$sdk/platforms/android-35/android.jar}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir -p "$out/classes" dist
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 -classpath "$api" -d "$out/classes" src/*.java
"$bt/d8" --lib "$api" --min-api 29 --output "$out" "$out"/classes/io/musicshutpost/tiksave/*.class
"$bt/aapt2" compile --dir res -o "$out/res.zip"
"$bt/aapt2" link -I "$api" --manifest AndroidManifest.xml -o "$out/base.apk" "$out/res.zip"
(cd "$out" && zip -q base.apk classes.dex)
"$bt/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
key="$HOME/.android/tiksave-debug.jks"
mkdir -p "$HOME/.android"
if [[ ! -f "$key" ]]; then
  keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=TikSave Debug"
fi
"$bt/apksigner" sign --ks "$key" --ks-pass pass:android --out dist/TikSave.apk "$out/aligned.apk"
"$bt/apksigner" verify --verbose dist/TikSave.apk
