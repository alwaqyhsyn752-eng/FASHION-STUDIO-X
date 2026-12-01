import urllib.request
import xml.etree.ElementTree as ET
import hashlib
import zipfile
import io
import os
from pathlib import Path

BASE = "https://dl.google.com/android/repository/"
API = "37.0"
DEST = Path(os.environ["PREFIX"]) / "opt/android-sdk" / f"platforms/android-{API}"

print("[1/4] Reading official Google metadata...")
req = urllib.request.Request(
    BASE + "repository2-3.xml",
    headers={"User-Agent": "FASHION_STUDIO_X/0.1"}
)
with urllib.request.urlopen(req, timeout=60) as response:
    root = ET.fromstring(response.read())

package = next(
    (e for e in root.iter()
     if e.tag.endswith("remotePackage")
     and e.get("path") == f"platforms;android-{API}"),
    None
)
if package is None:
    raise SystemExit("ERROR: Android platform not found in Google metadata.")

complete = next(
    (e for e in package.iter() if e.tag.endswith("complete")),
    None
)
if complete is None:
    raise SystemExit("ERROR: Complete archive metadata missing.")

checksum = complete.find(".//{*}checksum")
url_node = complete.find(".//{*}url")

if checksum is None or url_node is None:
    raise SystemExit("ERROR: Checksum or archive URL missing.")

algorithm = (checksum.get("type") or "").lower()
expected = (checksum.text or "").strip().lower()
filename = (url_node.text or "").strip()

if algorithm not in ("sha1", "sha256") or not expected or not filename:
    raise SystemExit("ERROR: Invalid official checksum metadata.")

print("[2/4] Downloading official platform:", filename)
req = urllib.request.Request(
    BASE + filename,
    headers={"User-Agent": "FASHION_STUDIO_X/0.1"}
)
with urllib.request.urlopen(req, timeout=180) as response:
    archive = response.read()

actual = hashlib.new(algorithm, archive).hexdigest()
print("Expected:", expected)
print("Actual:  ", actual)

if actual != expected:
    raise SystemExit("CHECKSUM FAILED. No files extracted.")

print("[3/4] Checking archive...")
with zipfile.ZipFile(io.BytesIO(archive)) as z:
    entries = [
        n for n in z.namelist()
        if n.endswith("/android.jar") or n == "android.jar"
    ]
    if not entries:
        raise SystemExit("ERROR: android.jar missing.")

    prefix = entries[0][:-len("android.jar")]
    DEST.mkdir(parents=True, exist_ok=True)

    for name in z.namelist():
        if not name.startswith(prefix):
            continue

        relative = name[len(prefix):]
        if not relative:
            continue

        target = (DEST / relative).resolve()
        if not target.is_relative_to(DEST.resolve()):
            raise SystemExit("Unsafe archive path detected.")

        if name.endswith("/"):
            target.mkdir(parents=True, exist_ok=True)
        else:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(z.read(name))

if not (DEST / "android.jar").is_file():
    raise SystemExit("ERROR: Extraction incomplete.")

print("[4/4] SUCCESS")
print("Platform:", DEST)
print("Android JAR:", DEST / "android.jar")
