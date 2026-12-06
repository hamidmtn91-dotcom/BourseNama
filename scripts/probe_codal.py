#!/usr/bin/env python3
"""Connectivity probe for the public Codal search endpoint."""
import json
import urllib.parse
import urllib.request

params = urllib.parse.urlencode({"Symbol": "فولاد", "PageNumber": "1"})
url = "https://search.codal.ir/api/search/v2/q?" + params
request = urllib.request.Request(
    url,
    headers={
        "User-Agent": "BourseNama/1.0 (read-only market data client)",
        "Accept": "application/json, text/plain, */*",
        "Referer": "https://codal.ir/",
    },
)
try:
    with urllib.request.urlopen(request, timeout=25) as response:
        body = response.read()
        print("HTTP_STATUS:", response.status)
        print("CONTENT_TYPE:", response.headers.get("Content-Type", ""))
        print("BODY_BYTES:", len(body))
        payload = json.loads(body.decode("utf-8-sig"))
        if isinstance(payload, dict):
            print("ROOT_KEYS:", sorted(payload.keys())[:30])
            letters = payload.get("Letters") or payload.get("letters") or payload.get("Data") or payload.get("data") or []
        elif isinstance(payload, list):
            print("ROOT_TYPE: list")
            letters = payload
        else:
            raise RuntimeError("Unexpected JSON response type")
        print("ITEM_COUNT:", len(letters) if isinstance(letters, list) else "unknown")
        if isinstance(letters, list) and letters:
            item = letters[0]
            print("FIRST_ITEM_KEYS:", sorted(item.keys())[:40] if isinstance(item, dict) else type(item).__name__)
            print("FIRST_ITEM_SAMPLE:", json.dumps(item, ensure_ascii=False)[:1800])
except Exception as exc:
    print("CODAL_PROBE_FAILED:", type(exc).__name__, str(exc))
    raise
