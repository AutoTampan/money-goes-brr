#!/usr/bin/env bash
# Builds the signed app and puts it in updates/, where installed apps look for a new version.
# Usage: tools/publish_update.sh "What is new, in one short sentence."
set -euo pipefail
cd "$(dirname "$0")/.."
notes=${1:?Say what is new, in one short sentence.}
: "${ANDROID_HOME:?Set ANDROID_HOME}" "${SIGNING_KEYSTORE:?Set the SIGNING_ values. See docs/building.md.}"
# The certificate of the app on people's phones. Android refuses an update signed with another one.
certificate=b9f46662000425d65f06401d9439e45694aaa4197592e2e7276bdc70c6247ba8

./gradlew assembleRelease
apk=app/build/outputs/apk/release/app-release.apk
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
"$tools/apksigner" verify --print-certs "$apk" | grep -qi "SHA-256 digest: $certificate" ||
    { echo "This is signed with the wrong key." >&2; exit 1; }

python3 - "$apk" "$("$tools/aapt2" dump badging "$apk" | head -1)" "$notes" <<'PY'
import hashlib, json, pathlib, re, shutil, sys

apk, badging, notes = sys.argv[1:]
code, name = re.search(r"versionCode='(\d+)' versionName='([^']+)'", badging).groups()
folder = pathlib.Path("updates")
folder.mkdir(exist_ok=True)
latest = folder / "latest.json"
if latest.exists() and json.loads(latest.read_text())["versionCode"] >= int(code):
    sys.exit("Raise versionCode in app/build.gradle.kts first.")
for old in folder.glob("*.apk"):
    old.unlink()
file = folder / f"money-goes-brr-{name}.apk"
shutil.copyfile(apk, file)
data = file.read_bytes()
latest.write_text(json.dumps({
    "versionCode": int(code), "versionName": name, "file": file.name, "size": len(data),
    "sha256": hashlib.sha256(data).hexdigest(), "notes": notes,
}, indent=2, ensure_ascii=False) + "\n")
# The download button for new people.
readme = pathlib.Path("README.md")
text = re.sub(r"money-goes-brr-[\d.]+\.apk", file.name, readme.read_text())
readme.write_text(re.sub(r"Version [\d.]+ · \d+ MB", f"Version {name} · {len(data) / 1e6:.0f} MB", text))
print(f"{file} is ready. Phones get it once it is merged to main.")
PY
