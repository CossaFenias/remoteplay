#!/usr/bin/env bash
# Run only from the hosted Android build job.
set -euo pipefail
: "${GITHUB_ACTIONS:?GitHub Actions required}" "${RUNNER_TEMP:?}"
ndk="$ANDROID_HOME/ndk/$NDK_VERSION/toolchains/llvm/prebuilt/linux-x86_64/bin"
tools="$ANDROID_HOME/build-tools/35.0.0"
app=apps/android/app
out="$RUNNER_TEMP/verified"
mkdir -p "$out"

rustup toolchain install 1.90.0 --profile minimal --target armv7-linux-androideabi,aarch64-linux-android
cargo build --locked -p remoteplay-android-jni
test -s target/debug/libremoteplay_jni.so
nm -D --defined-only target/debug/libremoteplay_jni.so | grep Java_com_cossa_remoteplay_NativeBridge_
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER="$ndk/armv7a-linux-androideabi21-clang"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$ndk/aarch64-linux-android21-clang"

export CC_armv7_linux_androideabi="$CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER"
export CC_aarch64_linux_android="$CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER"
export AR_armv7_linux_androideabi="$ndk/llvm-ar"
export AR_aarch64_linux_android="$ndk/llvm-ar"

build_native() {
  local target=$1 abi=$2
  cargo build --locked --release --target "$target" -p remoteplay-android-jni
  install -Dm755 "target/$target/release/libremoteplay_jni.so" "$app/build/rustJni/$abi/libremoteplay_jni.so"
}
build_native armv7-linux-androideabi armeabi-v7a
build_native aarch64-linux-android arm64-v8a
pwsh -NoProfile -File scripts/prepare_inter.ps1

gradle -p apps/android --no-daemon --no-build-cache :app:resolveClasspaths \
  :app:testDemoUnitTest :app:assembleDemo :app:lintDemo \
  :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
git diff --exit-code -- Cargo.lock "$app/gradle.lockfile"
grep -F 'tests="2"' "$app/build/test-results/testDebugUnitTest/TEST-com.cossa.remoteplay.BridgeTest.xml"

verify() {
  local apk=$1 package=$2
  "$tools/apksigner" verify "$apk"
  "$tools/aapt" dump badging "$apk" > "$RUNNER_TEMP/badging.txt"
  grep -F "package: name='$package'" "$RUNNER_TEMP/badging.txt"
  grep -F "sdkVersion:'21'" "$RUNNER_TEMP/badging.txt"
  echo "$GITHUB_SHA · $(stat -c%s "$apk") bytes · SHA256 $(sha256sum "$apk")" >> "$GITHUB_STEP_SUMMARY"
}

verify_abi() {
  local abi=$1 machine=$2 apk="$out/remoteplay-$1-debug.apk"
  cp "$app/build/outputs/apk/debug/app-$abi-debug.apk" "$apk"
  verify "$apk" com.cossa.remoteplay.dev
  local member="lib/$abi/libremoteplay_jni.so" so="$RUNNER_TEMP/$abi.so"
  [[ $(unzip -Z1 "$apk" | grep '^lib/.*\.so$') == "$member" ]]
  unzip -p "$apk" "$member" > "$so"
  "$ndk/llvm-readelf" -h "$so" | grep -E "Machine: +$machine$"
  "$ndk/llvm-readelf" --dyn-syms --wide "$so" > "$so.symbols"
  for method in open probe read release close; do
    grep -E "GLOBAL +DEFAULT +[0-9]+ +Java_com_cossa_remoteplay_NativeBridge_${method}$" "$so.symbols"
  done
  "$ndk/llvm-readelf" -d "$so" > "$so.dynamic"
  grep NEEDED "$so.dynamic"
  if grep NEEDED "$so.dynamic" | grep -Ev '\[lib(c|dl|m|log|android)\.so\]'; then
    echo 'Unexpected native dependency' >&2
    exit 1
  fi
}
verify_abi armeabi-v7a ARM
verify_abi arm64-v8a AArch64
for abi in armeabi-v7a arm64-v8a; do
  apk="$out/remoteplay-$abi-demo.apk"
  cp "$app/build/outputs/apk/demo/app-$abi-demo.apk" "$apk"
  verify "$apk" com.cossa.remoteplay.visual
  grep -F "launchable-activity: name='com.cossa.remoteplay.DemoActivity'" "$RUNNER_TEMP/badging.txt"
  ! grep -E 'android.permission.(CAMERA|INTERNET)' "$RUNNER_TEMP/badging.txt" || exit 1
  unzip -p "$apk" "lib/$abi/libremoteplay_jni.so" | cmp - "$RUNNER_TEMP/$abi.so"
  unzip -p "$apk" assets/Inter-OFL.txt | cmp - target/inter/Inter-OFL.txt
  unzip -Z1 "$apk" | grep '^lib/' > "$RUNNER_TEMP/demo-libs"
  cat "$RUNNER_TEMP/demo-libs"
  if grep -vE "^lib/$abi/(libremoteplay_jni|libandroidx.graphics.path)\.so$" "$RUNNER_TEMP/demo-libs"; then
    exit 1
  fi
done
cp "$app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk" "$out/remoteplay-instrumentation.apk"
verify "$out/remoteplay-instrumentation.apk" com.cossa.remoteplay.dev.test

gradle -p apps/android --no-daemon --no-build-cache -Pwifi :app:assembleDemo :app:lintDemo
for abi in armeabi-v7a arm64-v8a; do
  apk="$out/remoteplay-$abi-wifi.apk"
  cp "$app/build/outputs/apk/demo/app-$abi-demo.apk" "$apk"
  verify "$apk" com.cossa.remoteplay.wifi
  grep -F android.permission.CAMERA "$RUNNER_TEMP/badging.txt"
  grep -F android.permission.INTERNET "$RUNNER_TEMP/badging.txt"
  grep -F android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK "$RUNNER_TEMP/badging.txt"
  if grep -E 'android.permission.(RECORD_AUDIO|READ_PHONE_STATE|VIBRATE)' "$RUNNER_TEMP/badging.txt"; then
    exit 1
  fi
  grep -F Java_com_cossa_remoteplay_WifiNative_step "$RUNNER_TEMP/$abi.so.symbols"
done
