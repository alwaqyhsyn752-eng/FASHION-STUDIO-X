#!/data/data/com.termux/files/usr/bin/bash
set -e

cd "$(dirname "$0")"

if [ -z "${ANDROID_HOME:-}" ]; then
    : "${PREFIX:?ERROR: PREFIX is required on Termux}"
    ANDROID_HOME="$PREFIX/opt/android-sdk"
fi

export ANDROID_HOME
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"

ANDROID_JAR="$ANDROID_HOME/platforms/android-37.0/android.jar"
BUILD="$PWD/build"
CLASSES="$BUILD/classes"
DEX="$BUILD/dex"
APK="$BUILD/apk"

for tool in javac d8 aapt2 zipalign apksigner keytool python; do
    command -v "$tool" >/dev/null || {
        echo "ERROR: Missing tool: $tool"
        exit 1
    }
done

[ -f "$ANDROID_JAR" ] || {
    echo "ERROR: android.jar not found"
    exit 1
}

echo "[1/6] Preparing build directories..."
mkdir -p "$CLASSES" "$DEX" "$APK"

rm -rf "$CLASSES" "$DEX"
mkdir -p "$CLASSES" "$DEX"

echo "[2/6] Compiling Java..."
javac \
    -encoding UTF-8 \
    --release 8 \
    -classpath "$ANDROID_JAR" \
    -d "$CLASSES" \
    app/src/com/fashionstudiox/MainActivity.java

echo "[3/6] Packaging compiled classes..."
jar --create --file "$BUILD/classes.jar" -C "$CLASSES" .

echo "[4/6] Creating DEX..."
d8 \
    --lib "$ANDROID_JAR" \
    --min-api 29 \
    --output "$DEX" \
    "$BUILD/classes.jar"

echo "[4/6] Packaging Android resources..."
aapt2 link \
    -o "$APK/unsigned.apk" \
    --manifest app/AndroidManifest.xml \
    -I "$ANDROID_JAR" \
    --min-sdk-version 29 \
    --target-sdk-version 37 \
    --version-code 1 \
    --version-name 0.1.0

echo "[5/6] Adding DEX and aligning APK..."
python - "$APK/unsigned.apk" "$DEX/classes.dex" "$APK/with-dex.apk" <<'PY'
import sys
import zipfile

source, dex, output = sys.argv[1:]

with zipfile.ZipFile(source, "r") as original:
    with zipfile.ZipFile(output, "w") as result:
        for item in original.infolist():
            result.writestr(item, original.read(item.filename))

        result.write(dex, "classes.dex",
                     compress_type=zipfile.ZIP_STORED)
PY

zipalign -f 4 "$APK/with-dex.apk" "$APK/aligned.apk"

echo "[6/6] Signing APK..."

KEY="$BUILD/fashion-studio-debug.jks"

if [ ! -f "$KEY" ]; then
    keytool -genkeypair \
        -keystore "$KEY" \
        -storepass android \
        -keypass android \
        -alias fashionstudio \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -dname "CN=Fashion Studio X,O=Personal,C=YE"
fi

apksigner sign \
    --ks "$KEY" \
    --ks-key-alias fashionstudio \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$BUILD/FASHION_STUDIO_X_0.1.apk" \
    "$APK/aligned.apk"

apksigner verify --verbose "$BUILD/FASHION_STUDIO_X_0.1.apk"

echo
echo "=================================="
echo "BUILD SUCCESS"
echo "APK: $BUILD/FASHION_STUDIO_X_0.1.apk"
echo "=================================="
