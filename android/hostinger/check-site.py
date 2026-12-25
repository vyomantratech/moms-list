"""Read-only public routing check for the Mom's List site. No tickets, credentials or redirects."""
import concurrent.futures
import json
import sys
import urllib.error
import urllib.request
from pathlib import Path

host = "https://momslist.vyomantratech.com"
well_known = "/.well-known/assetlinks.json"
expected = json.loads((Path(sys.argv[1]) / well_known[1:]).read_text())[0]["target"]


class Direct(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def inspect(path):
    try:
        with urllib.request.build_opener(Direct()).open(host + path, timeout=7) as res:
            data = res.read(256 * 1024)
            mime = res.headers.get_content_type()
            print(path, res.status, mime, flush=True)
            if path == well_known:
                entries = json.loads(data)
                ok = any(e.get("target", {}).get("package_name") == expected["package_name"]
                         and e.get("target", {}).get("namespace") == "android_app"
                         and "delegate_permission/common.handle_all_urls" in e.get("relation", [])
                         and expected["sha256_cert_fingerprints"][0] in e["target"].get("sha256_cert_fingerprints", [])
                         for e in entries)
                print("Site declares the first expected signer:", ok and mime == "application/json")
            if path == "/delete-account/":
                print("Site offers deletion request:", b"mailto:vyomantratech@gmail.com" in data and b"Request account and data deletion" in data)
            if path == "/join/":
                print("Site includes Android invitation button:", b"intent://join/" in data)
    except urllib.error.HTTPError as exc:
        print(path, "HTTP", exc.code)
    except Exception as exc:
        print(path, "Could not verify", type(exc).__name__)


with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
    list(pool.map(inspect, ["/", "/privacy", "/terms", "/join/", "/delete-account/", well_known]))
