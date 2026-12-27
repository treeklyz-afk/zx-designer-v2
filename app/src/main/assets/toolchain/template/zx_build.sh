#!/usr/bin/env bash
# ZX Designer v2 — Portable CLI APK Build Script (uses bundled aapt2, ecj, d8, zipalign, apksigner)
set -euo pipefail

PROJECT_DIR="${1:-.}"
TOOLCHAIN_DIR="${2:-./toolchain}"
OUT_DIR="${PROJECT_DIR}/build_zx"
rm -rf "${OUT_DIR}"
mkdir -p "${OUT_DIR}/compiled_res" "${OUT_DIR}/gen" "${OUT_DIR}/classes" "${OUT_DIR}/dex"

if [ -n "${AAPT2_BIN:-}" ] && [ -n "${ZIPALIGN_BIN:-}" ]; then
  AAPT2="${AAPT2_BIN}"
  ZIPALIGN="${ZIPALIGN_BIN}"
else
  ARCH="$(uname -m)"
  if [ "$ARCH" = "aarch64" ] || [ "$ARCH" = "arm64" ]; then
    AAPT2="${TOOLCHAIN_DIR}/bin/arm64-v8a/aapt2"
    ZIPALIGN="${TOOLCHAIN_DIR}/bin/arm64-v8a/zipalign"
  else
    AAPT2="${TOOLCHAIN_DIR}/bin/x86_64/aapt2"
    ZIPALIGN="${TOOLCHAIN_DIR}/bin/x86_64/zipalign"
    export LD_LIBRARY_PATH="${TOOLCHAIN_DIR}/bin/lib64:${LD_LIBRARY_PATH:-}"
  fi
fi
ANDROID_JAR="${TOOLCHAIN_DIR}/lib/android.jar"
ECJ_JAR="${TOOLCHAIN_DIR}/lib/ecj.jar"
D8_JAR="${TOOLCHAIN_DIR}/lib/d8.jar"
APKSIGNER_JAR="${TOOLCHAIN_DIR}/lib/apksigner.jar"
LAMBDA_STUBS="${TOOLCHAIN_DIR}/lib/core-lambda-stubs.jar"

echo "[1/7] Compiling resources with aapt2..."
"${AAPT2}" compile --dir "${PROJECT_DIR}/app/src/main/res" -o "${OUT_DIR}/compiled_res.zip"

echo "[2/7] Linking resources & generating R.java..."
"${AAPT2}" link -o "${OUT_DIR}/unsigned.apk" \
  -I "${ANDROID_JAR}" \
  --manifest "${PROJECT_DIR}/app/src/main/AndroidManifest.xml" \
  --java "${OUT_DIR}/gen" \
  --auto-add-overlay \
  "${OUT_DIR}/compiled_res.zip"

echo "[3/7] Compiling Java sources with ECJ..."
find "${PROJECT_DIR}/app/src/main/java" "${OUT_DIR}/gen" -name "*.java" > "${OUT_DIR}/sources.txt"
java -jar "${ECJ_JAR}" -1.8 -nowarn \
  -bootclasspath "${ANDROID_JAR}:${LAMBDA_STUBS}" \
  -d "${OUT_DIR}/classes" \
  @"${OUT_DIR}/sources.txt"

echo "[4/7] Converting bytecode to DEX with D8..."
CLASS_FILES=$(find "${OUT_DIR}/classes" -name "*.class")
java -cp "${D8_JAR}" com.android.tools.r8.D8 \
  --lib "${ANDROID_JAR}" \
  --output "${OUT_DIR}/dex" \
  ${CLASS_FILES}

echo "[5/7] Packaging classes.dex into APK..."
cp "${OUT_DIR}/unsigned.apk" "${OUT_DIR}/unaligned.apk"
(cd "${OUT_DIR}/dex" && zip -q -u "${OUT_DIR}/unaligned.apk" classes.dex)

echo "[6/7] Aligning APK..."
"${ZIPALIGN}" -f -p 4 "${OUT_DIR}/unaligned.apk" "${OUT_DIR}/aligned.apk"

echo "[7/7] Signing & verifying APK..."
KEYSTORE="${OUT_DIR}/debug.keystore"
if [ ! -f "${KEYSTORE}" ]; then
  keytool -genkeypair -v -keystore "${KEYSTORE}" \
    -storepass android -alias androiddebugkey -keypass android \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=ZXDesigner,C=US" >/dev/null 2>&1
fi
java -jar "${APKSIGNER_JAR}" sign \
  --ks "${KEYSTORE}" --ks-pass pass:android \
  --ks-key-alias androiddebugkey --key-pass pass:android \
  --out "${OUT_DIR}/output-debug.apk" \
  "${OUT_DIR}/aligned.apk"

java -jar "${APKSIGNER_JAR}" verify --verbose "${OUT_DIR}/output-debug.apk"
echo "SUCCESS: ${OUT_DIR}/output-debug.apk"
