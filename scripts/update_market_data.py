#!/usr/bin/env python3
"""Fetch RavIndex market overview and publish a public JSON snapshot."""
import json
import os
import sys
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

ENDPOINT = os.environ.get("RAVINDEX_MCP_URL", "https://mcp.ravindex.workers.dev/")
PROTOCOL_VERSION = "2025-03-26"
OUTPUT = Path("data/market-overview.json")
HISTORY_OUTPUT = Path("data/market-history.json")


def rpc(payload, session_id=None):
    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json, text/event-stream",
        "User-Agent": "BourseNama-MarketData/1.0",
    }
    if session_id:
        headers["Mcp-Session-Id"] = session_id
    request = urllib.request.Request(
        ENDPOINT,
        data=json.dumps(payload).encode("utf-8"),
        headers=headers,
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=40) as response:
            return response.status, response.headers, response.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", "replace")
        raise RuntimeError(f"RavIndex HTTP {exc.code}: {detail[:1200]}") from exc


def parse_response(raw):
    raw = raw.strip()
    if raw.startswith("data:") or "\ndata:" in raw:
        chunks, current = [], []
        for line in raw.splitlines() + [""]:
            if line.startswith("data:"):
                current.append(line[5:].strip())
            elif not line and current:
                chunks.append("\n".join(current))
                current = []
        for chunk in reversed(chunks):
            try:
                value = json.loads(chunk)
                if isinstance(value, dict) and ("result" in value or "error" in value):
                    return value
            except json.JSONDecodeError:
                continue
        raise RuntimeError("Unable to parse RavIndex SSE response")
    value = json.loads(raw)
    if not isinstance(value, dict):
        raise RuntimeError("Unexpected RavIndex response")
    return value


def call_market_overview():
    _, headers, raw = rpc({
        "jsonrpc": "2.0",
        "id": 1,
        "method": "initialize",
        "params": {
            "protocolVersion": PROTOCOL_VERSION,
            "capabilities": {},
            "clientInfo": {"name": "boursenama-publisher", "version": "1.0.0"},
        },
    })
    initialized = parse_response(raw)
    if "error" in initialized:
        raise RuntimeError(f"MCP initialize failed: {initialized['error']}")
    session_id = headers.get("Mcp-Session-Id")
    try:
        rpc({"jsonrpc": "2.0", "method": "notifications/initialized"}, session_id)
    except Exception:
        pass

    _, _, raw = rpc({
        "jsonrpc": "2.0",
        "id": 2,
        "method": "tools/call",
        "params": {"name": "get_market_overview", "arguments": {}},
    }, session_id)
    response = parse_response(raw)
    if "error" in response:
        raise RuntimeError(f"MCP call failed: {response['error']}")
    result = response.get("result", {})
    if result.get("isError"):
        raise RuntimeError(f"RavIndex tool error: {result}")
    data = result.get("structuredContent")
    if not isinstance(data, dict):
        for item in result.get("content", []):
            if item.get("type") == "text":
                try:
                    data = json.loads(item.get("text", ""))
                    break
                except json.JSONDecodeError:
                    pass
    if not isinstance(data, dict) or not data.get("indices"):
        raise RuntimeError("Market overview returned no valid indices")
    return data


def append_history(snapshot):
    """Keep a bounded, timestamped history of real index observations."""
    HISTORY_OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    if HISTORY_OUTPUT.exists():
        try:
            stored = json.loads(HISTORY_OUTPUT.read_text(encoding="utf-8"))
            points = stored.get("history", []) if isinstance(stored, dict) else []
        except (json.JSONDecodeError, OSError):
            points = []
    else:
        points = []

    data = snapshot.get("data", {})
    point = {
        "fetchedAtUtc": snapshot["fetchedAtUtc"],
        "sessionDate": snapshot.get("sessionDate"),
        "sessionDateJalali": snapshot.get("sessionDateJalali"),
        "indices": data.get("indices", []),
        "sharesRealMoneyByDay": data.get("sharesRealMoneyByDay", []),
    }
    if not points or points[-1].get("fetchedAtUtc") != point["fetchedAtUtc"]:
        points.append(point)

    # Keep up to 2,000 observations to prevent unbounded repository growth.
    points = points[-2000:]
    history = {
        "schemaVersion": 1,
        "provider": "RavIndex",
        "updatedAtUtc": snapshot["fetchedAtUtc"],
        "observationCount": len(points),
        "history": points,
    }
    HISTORY_OUTPUT.write_text(
        json.dumps(history, ensure_ascii=False, separators=(",", ":")) + "\\n",
        encoding="utf-8",
    )
    print(f"History observations stored: {len(points)}")


def main():
    data = call_market_overview()
    snapshot = {
        "schemaVersion": 1,
        "provider": "RavIndex",
        "fetchedAtUtc": datetime.now(timezone.utc).isoformat(),
        "sessionDate": data.get("sessionDate"),
        "sessionDateJalali": data.get("sessionDateJalali"),
        "data": data,
    }
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(snapshot, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    append_history(snapshot)
    print(f"Published market overview for session {snapshot['sessionDateJalali'] or snapshot['sessionDate']}")
    print(f"Indices received: {len(data['indices'])}")
    for item in data["indices"]:
        print(f"- {item.get('name')}: {item.get('value')} ({item.get('changePercent')}%)")
    print(f"Output: {OUTPUT}")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"MARKET DATA UPDATE FAILED: {exc}", file=sys.stderr)
        sys.exit(1)
