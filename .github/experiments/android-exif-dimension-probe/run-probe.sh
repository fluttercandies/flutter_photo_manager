#!/usr/bin/env bash
set -euo pipefail
api=${1:?API level 28, 29 or 36 required}
case "$api" in
    28) sys_name=x86_64-28_r04.zip; sys_sha=d47a85c8f4e9fd57df97814ad8884eeb0f3a0ef0; sys_rev=4 ;;
    29) sys_name=x86_64-29_r08-linux.zip; sys_sha=e4b798d6fcddff90d528d74ef22ce3dd4a2ca798; sys_rev=8 ;;
    36) sys_name=x86_64-36_r02.zip; sys_sha=829c076e8ff448a336097ae25a355b495ba36e2c; sys_rev=2 ;;
    *) echo "Unexpected API" >&2; exit 2 ;;
esac
src=$(cd "$(dirname "$0")" && pwd)
work="${RUNNER_TEMP:-/tmp}/bounds-probe"
sdk="$work/sdk"; results="$work/results"
mkdir -p "$work/downloads" "$results"
# KVM is required for a real bounded hardware-accelerated emulator run.
if [[ ! -e /dev/kvm ]]; then echo 'PROBE_SKIPPED: no /dev/kvm' | tee "$results/result.txt"; exit 78; fi
if [[ ! -r /dev/kvm || ! -w /dev/kvm ]]; then sudo chmod a+rw /dev/kvm; fi
[[ -r /dev/kvm && -w /dev/kvm ]] || { echo 'PROBE_SKIPPED: /dev/kvm inaccessible' | tee "$results/result.txt"; exit 78; }
repo=https://dl.google.com/android/repository
fetch_sha1() { local url=$1 path=$2 expected=$3; curl --fail --silent --show-error --location --retry 2 --max-time 600 "$url" -o "$path"; echo "$expected  $path" | sha1sum --check --strict; }
fetch_sha256() { local url=$1 path=$2 expected=$3; curl --fail --silent --show-error --location --retry 2 --max-time 120 "$url" -o "$path"; echo "$expected  $path" | sha256sum --check --strict; }
download="$work/downloads"
# Exact Google repository archives and checksums from repository2-1.xml and sys-img2-1.xml.
fetch_sha1 "$repo/platform-36_r02.zip" "$download/platform.zip" 2c1a80dd4d9f7d0e6dd336ec603d9b5c55a6f576
fetch_sha1 "$repo/build-tools_r36_linux.zip" "$download/buildtools.zip" b0b6376977657e8ad9b969bacf4093601da2c6fb
fetch_sha1 "$repo/platform-tools_r37.0.4-linux.zip" "$download/platformtools.zip" ea47cb02c83c6194957d618fe62c3d68bccd7f38
fetch_sha1 "$repo/emulator-linux_x64-17302827.zip" "$download/emulator.zip" 353722f5ea175d007df3dab42df06b362f51bead
fetch_sha1 "$repo/sys-img/android/$sys_name" "$download/system.zip" "$sys_sha"
mkdir -p "$sdk/platforms" "$sdk/build-tools" "$sdk/system-images/android-$api/default" "$work/buildtools"
unzip -q "$download/platform.zip" -d "$sdk/platforms"
unzip -q "$download/buildtools.zip" -d "$work/buildtools"
mv "$work/buildtools/android-16" "$sdk/build-tools/36.0.0"
unzip -q "$download/platformtools.zip" -d "$sdk"
unzip -q "$download/emulator.zip" -d "$sdk"
unzip -q "$download/system.zip" -d "$sdk/system-images/android-$api/default"
image="$sdk/system-images/android-$api/default/x86_64"
[[ -f "$image/system.img" && -f "$image/source.properties" ]]
grep -Eq "^Pkg\.Revision[[:space:]]*=[[:space:]]*${sys_rev}(\.[0]+)*[[:space:]]*$" "$image/source.properties"
# Log exact actual SDK versions, not merely matrix labels.
export ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk" ANDROID_AVD_HOME="$work/avd"
mkdir -p "$ANDROID_AVD_HOME"
bt="$sdk/build-tools/36.0.0"; platform="$sdk/platforms/android-36/android.jar"
adb="$sdk/platform-tools/adb"; emulator="$sdk/emulator/emulator"
"$adb" version | tee "$results/adb-version.txt"
"$emulator" -version | tee "$results/emulator-version.txt"
"$emulator" -accel-check | tee "$results/accel-check.txt"
cat "$image/source.properties" > "$results/system-image.properties"
mkdir -p "$work/deps" "$work/classes" "$work/dex"
fetch_sha256 https://dl.google.com/dl/android/maven2/androidx/exifinterface/exifinterface/1.4.2/exifinterface-1.4.2.aar "$work/deps/exif.aar" 6bb2b68682a2023c55f35f941444ffea0157947b061e4fd7606ba935e2e77425
unzip -p "$work/deps/exif.aar" classes.jar > "$work/deps/exif.jar"
fetch_sha256 https://dl.google.com/dl/android/maven2/androidx/annotation/annotation-jvm/1.8.1/annotation-jvm-1.8.1.jar "$work/deps/annotation.jar" 9aab326d9492800991854360ac248f493ce7f7c3183519309b78ace9e240f6f6
fetch_sha256 https://repo.maven.apache.org/maven2/org/jspecify/jspecify/1.0.0/jspecify-1.0.0.jar "$work/deps/jspecify.jar" 1fad6e6be7557781e4d33729d49ae1cdc8fdda6fe477bb0cc68ce351eafdfbab
fetch_sha256 https://repo.maven.apache.org/maven2/com/drewnoakes/metadata-extractor/2.22.0/metadata-extractor-2.22.0.jar "$work/deps/metadata-extractor.jar" af451be6b366b581d8deacccd1866a5264e6c7781fd2f46941811a1a2f7777f9
fetch_sha256 https://repo.maven.apache.org/maven2/com/adobe/xmp/xmpcore/6.1.11/xmpcore-6.1.11.jar "$work/deps/xmpcore.jar" 8f7033c579b99fa0d9d6ddcb9448875b5e4b577c350002278ce46997d678b737
python3 "$src/generate_fixtures.py" "$work/fixtures" | tee "$results/fixtures.txt"
javac -source 8 -target 8 -cp "$platform:$work/deps/exif.jar:$work/deps/annotation.jar:$work/deps/jspecify.jar:$work/deps/metadata-extractor.jar:$work/deps/xmpcore.jar" -d "$work/classes" "$src/BoundsProbe.java" "$src/BoundedTiffProbe.java"
jar cf "$work/probe.jar" -C "$work/classes" .
"$bt/d8" --min-api 28 --lib "$platform" --output "$work/dex" "$work/probe.jar" "$work/deps/exif.jar" "$work/deps/annotation.jar" "$work/deps/jspecify.jar" "$work/deps/metadata-extractor.jar" "$work/deps/xmpcore.jar"
"$bt/aapt2" link -I "$platform" --manifest "$src/AndroidManifest.xml" -A "$work/fixtures" -o "$work/unsigned.apk"
zip -q -j "$work/unsigned.apk" "$work/dex/classes.dex"
"$bt/zipalign" -f -p 4 "$work/unsigned.apk" "$work/aligned.apk"
# Disposable local test-only key. Neither this key nor any private production credential is uploaded.
keytool -genkeypair -keystore "$work/probe.jks" -storepass android -keypass android -alias probe -keyalg RSA -keysize 2048 -validity 1 -dname 'CN=Disposable Synthetic Probe' >/dev/null 2>&1
"$bt/apksigner" sign --ks "$work/probe.jks" --ks-pass pass:android --key-pass pass:android --ks-key-alias probe --out "$work/probe.apk" "$work/aligned.apk"
"$bt/apksigner" verify --min-sdk-version 28 --verbose "$work/probe.apk" | tee "$results/apk-verification.txt"
sha256sum "$work/probe.apk" > "$results/apk.sha256"
# Manual AVD config avoids floating sdkmanager downloads and license prompts; launch only the pinned archive.
mkdir -p "$ANDROID_AVD_HOME/boundsprobe.avd"
cat > "$ANDROID_AVD_HOME/boundsprobe.ini" <<AVD
avd.ini.encoding=UTF-8
path=$ANDROID_AVD_HOME/boundsprobe.avd
path.rel=avd/boundsprobe.avd
target=android-$api
AVD
cat > "$ANDROID_AVD_HOME/boundsprobe.avd/config.ini" <<AVD
AvdId=boundsprobe
avd.ini.displayname=boundsprobe
avd.ini.encoding=UTF-8
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=2048
disk.dataPartition.size=2048M
image.sysdir.1=system-images/android-$api/default/x86_64/
tag.id=default
tag.display=Default
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader
hw.lcd.width=720
hw.lcd.height=1280
hw.lcd.density=240
hw.keyboard=yes
skin.name=720x1280
skin.dynamic=yes
AVD
emulator_pid=''
cleanup() { if [[ -n "$emulator_pid" ]]; then "$adb" emu kill >/dev/null 2>&1 || true; kill "$emulator_pid" >/dev/null 2>&1 || true; fi; "$adb" kill-server >/dev/null 2>&1 || true; }
trap cleanup EXIT
"$adb" start-server
"$emulator" -avd boundsprobe -accel on -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -cores 2 -memory 2048 -camera-back none -camera-front none > "$results/emulator.log" 2>&1 & emulator_pid=$!
timeout 180 "$adb" wait-for-device
boot=0
for i in $(seq 1 60); do if [[ $(timeout 5 "$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true) == 1 ]]; then boot=1; break; fi; sleep 4; done
[[ "$boot" == 1 ]] || { echo 'PROBE_FAILED: emulator did not finish boot' | tee "$results/result.txt"; exit 1; }
actual=$("$adb" shell getprop ro.build.version.sdk | tr -d '\r'); [[ "$actual" == "$api" ]]
"$adb" install "$work/probe.apk"
timeout 120 "$adb" shell am instrument -w -r com.fluttercandies.photo_manager.boundsprobe/.BoundsProbe | tee "$results/result.txt"
! grep -q 'PROBE_FAILED' "$results/result.txt"
grep -q 'PROBE_COMPLETE count=17 bounded=11' "$results/result.txt"
grep -q 'INSTRUMENTATION_CODE: -1' "$results/result.txt"
