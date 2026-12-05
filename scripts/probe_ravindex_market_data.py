#!/usr/bin/env python3
"""Read-only live-data smoke test for RavIndex MCP."""
import json
import os
import sys
import urllib.error
import urllib.request

ENDPOINT = os.environ.get("RAVINDEX_MCP_URL", "https://mcp.ravindex.workers.dev/")
PROTOCOL_VERSION = "2025-03-26"


def rpc(payload, session_id=None):
    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json, text/event-stream",
        "User-Agent": "BourseNama-Data-Probe/1.0",
    }
    if session_id:
        headers["Mcp-Session-Id"] = session_id
    request = urllib.request.Request(
        ENDPOINT, data=json.dumps(payload).encode("utf-8"),
        headers=headers, method="POST"
    )
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            return response.status, response.headers, response.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as exc:
        raise RuntimeError(f"HTTP {exc.code}: {exc.read().decode('utf-8', 'replace')[:1500]}") from exc


def parse_response(raw):
    raw = raw.strip()
    if raw.startswith("data:") or "\ndata:" in raw:
        chunks, lines = [], []
        for line in raw.splitlines() + [""]:
            if line.startswith("data:"):
                lines.append(line[5:].strip())
            elif not line and lines:
                chunks.append("\n".join(lines))
                lines = []
        for chunk in reversed(chunks):
            try:
                value = json.loads(chunk)
                if isinstance(value, dict) and ("result" in value or "error" in value):
                    return value
            except json.JSONDecodeError:
                pass
        raise RuntimeError("Could not parse JSON-RPC response")
    value = json.loads(raw)
    if not isinstance(value, dict):
        raise RuntimeError("Unexpected JSON-RPC response")
    return value


def main():
    _, headers, raw = rpc({
        "jsonrpc": "2.0", "id": 1, "method": "initialize",
        "params": {
            "protocolVersion": PROTOCOL_VERSION,
            "capabilities": {},
            "clientInfo": {"name": "boursenama-data-probe", "version": "0.1.0"}
        }
    })
    init = parse_response(raw)
    if "error" in init:
        raise RuntimeError(f"Initialize failed: {init['error']}")
    session_id = headers.get("Mcp-Session-Id")
    try:
        rpc({"jsonrpc": "2.0", "method": "notifications/initialized"}, session_id)
    except Exception:
        pass

    _, _, raw = rpc({
        "jsonrpc": "2.0", "id": 2, "method": "tools/list", "params": {}
    }, session_id)
    listed = parse_response(raw)
    if "error" in listed:
        raise RuntimeError(f"tools/list failed: {listed['error']}")
    tools = listed.get("result", {}).get("tools", [])
    overview = next((t for t in tools if t.get("name") == "get_market_overview"), None)
    if not overview:
        raise RuntimeError("get_market_overview was not advertised")

    print("Tool: get_market_overview")
    print("Input schema:")
    print(json.dumps(overview.get("inputSchema", {}), ensure_ascii=False, indent=2))

    _, _, raw = rpc({
        "jsonrpc": "2.0", "id": 3, "method": "tools/call",
        "params": {"name": "get_market_overview", "arguments": {}}
    }, session_id)
    result = parse_response(raw)
    if "error" in result:
        raise RuntimeError(f"Market overview call failed: {result['error']}")
    payload = result.get("result", {})
    print("Call isError:", payload.get("isError", False))
    print("Market overview result:")
    print(json.dumps(payload, ensure_ascii=False, indent=2)[:12000])
    if payload.get("isError"):
        raise RuntimeError("get_market_overview returned an MCP tool error")
    if not payload:
        raise RuntimeError("get_market_overview returned an empty result")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"DATA PROBE FAILED: {exc}", file=sys.stderr)
        sys.exit(1)
