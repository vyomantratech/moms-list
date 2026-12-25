"""Generate a clean Hostinger directory for ONE distribution channel."""
import argparse
import hashlib
import ssl
import json
import re
import shutil
import subprocess
from pathlib import Path

PACKAGE = "com.vyomantra.momslist"
HERE = Path(__file__).resolve().parent


def fingerprint(value):
    value = value.strip()
    if not re.fullmatch(r"(?i)(?:[0-9a-f]{2}:){31}[0-9a-f]{2}|[0-9a-f]{64}", value):
        raise ValueError("Expected a SHA-256 signing certificate fingerprint")
    return bytes.fromhex(value.replace(":", "")).hex(":").upper()


def from_apk(apk, tools):
    # Check the actual APK. A ZIP or APK checksum is not a signing certificate.
    def output(command, *args):
        return subprocess.check_output([str(tools / command), *args, str(apk)], text=True)
    info = output("aapt2", "dump", "badging")
    if not re.search("^package: name='" + re.escape(PACKAGE) + "'", info, re.M):
        raise ValueError("Unexpected Android package")
    # Recent SDKs show multiple SDK ranges or algorithm labels for the same signer.
    # Hash the verified certificate bytes instead of depending on those display labels.
    report = output("apksigner", "verify", "--print-certs", "--print-certs-pem")
    blocks = re.findall(r"-----BEGIN CERTIFICATE-----.*?-----END CERTIFICATE-----", report, re.S)
    certs = {hashlib.sha256(ssl.PEM_cert_to_DER_cert(block)).hexdigest() for block in blocks}
    if len(certs) != 1:
        raise ValueError(f"Expected one distinct preview signing certificate, found {len(certs)}")
    return [fingerprint(certs.pop())]


def main():
    p = argparse.ArgumentParser(description=__doc__)
    channel = p.add_mutually_exclusive_group(required=True)
    channel.add_argument("--preview-apk", type=Path)
    channel.add_argument("--play-sha256", action="append", help="Public app signing SHA-256 from Google Play. Repeat for multiple signing certificates.")
    p.add_argument("--tools", type=Path, help="Android SDK build-tools directory for the preview")
    p.add_argument("--out", type=Path, required=True, help="New, empty output directory")
    a = p.parse_args()
    if a.preview_apk:
        if not a.tools:
            p.error("--tools is required for APK verification")
        certs = from_apk(a.preview_apk, a.tools)
        print("TEST ONLY. Remove the preview certificate after testing.")
    else:
        certs = list(dict.fromkeys(fingerprint(x) for x in a.play_sha256))
    entry = {
        "relation": ["delegate_permission/common.handle_all_urls"],
        "target": {"namespace": "android_app", "package_name": PACKAGE, "sha256_cert_fingerprints": certs}
    }
    a.out.mkdir(parents=True, exist_ok=False)
    links = a.out / ".well-known" / "assetlinks.json"
    links.parent.mkdir()
    links.write_text(json.dumps([entry], indent=2) + "\n", encoding="utf-8")
    (a.out / "join").mkdir()
    shutil.copyfile(HERE / "join" / "index.html", a.out / "join" / "index.html")
    (a.out / "delete-account").mkdir()
    shutil.copyfile(HERE / "delete-account" / "index.html", a.out / "delete-account" / "index.html")
    assert json.loads(links.read_text()) == [entry]
    assert sorted(str(f.relative_to(a.out).as_posix()) for f in a.out.rglob("*") if f.is_file()) == [
        ".well-known/assetlinks.json", "delete-account/index.html", "join/index.html"]
    print("Package", PACKAGE, "signing SHA-256", *certs)


if __name__ == "__main__":
    main()
