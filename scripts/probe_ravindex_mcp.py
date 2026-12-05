#!/usr/bin/env python3
"""Read-only connectivity probe for the public RavIndex MCP endpoint.

This script only discovers the advertised tool names and descriptions.
It does not request or publish any market data.
"""
import json
import os
import sys
import urllib.error
import urllib.request

ENDPOINT = os.environ.get(
    "RAVINDEX_MCP_URL",
    "https://mcp.ravindex.workers.dev/",
)
PROTOCOL_VERSION = "2025-03-26"


def post_rpc(payload, session_id=None):
    body = json.dumps(payload).encode("utf-8")
    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json, text/event-stream",
        "User-Agent": "BourseNama-MCP-Probe/1.0",
    }
    if session_id:
        headers["Mcp-Session-Id"] = session_id
    request = urllib.request.Request(
        ENDPOINT, data=body, headers=headers, method="POST"
    )
    try:
        with urllib.request.urlopen(request, timeout=25) as response:
            raw = response.read().decode("utf-8", errors="replace")
            return response.status, response.headers, raw
    except urllib.error.HTTPError as exc:
        raw = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"HTTP {exc.code}: {raw[:1200]}") from exc


def parse_rpc_response(raw):
    raw = raw.strip()
    if not raw:
        raise RuntimeError("MCP returned an empty response")
    if raw.startswith("data:") or "\nevent:" in raw or "\ndata:" in raw:
        messages = []
        data_lines = []
        for line in raw.splitlines() + [""]:
            if line.startswith("data:"):
                data_lines.append(line[5:].strip())
            elif not line and data_lines:
                messages.append("\n".join(data_lines))
                data_lines = []
        for message in reversed(messages):
            try:
                parsed = json.loads(message)
                if isinstance(parsed, dict) and ("result" in parsed or "error" in parsed):
                    return parsed
            except json.JSONDecodeError:
                continue
        raise RuntimeError(f"No JSON-RPC message found in SSE response: {raw[:800]}")
    parsed = json.loads(raw)
    if not isinstance(parsed, dict):
        raise RuntimeError("Unexpected JSON-RPC response shape")
    return parsed


def main():
    init = {
        "jsonrpc": "2.0",
        "id": 1,
        "method": "initialize",
        "params": {
            "protocolVersion": PROTOCOL_VERSION,
            "capabilities": {},
            "clientInfo": {"name": "boursenama-probe", "version": "0.1.0"},
        },
    }
    _, headers, raw = post_rpc(init)
    response = parse_rpc_response(raw)
    if "error" in response:
        raise RuntimeError(f"Initialize failed: {response['error']}")
    session_id = headers.get("Mcp-Session-Id")
    initialized = {
        "jsonrpc": "2.0",
        "method": "notifications/initialized",
    }
    # Some stateless MCP servers do not require or accept a notification.
    try:
        post_rpc(initialized, session_id)
    except Exception:
        pass

    status, _, raw = post_rpc(
        {"jsonrpc": "2.0", "id": 2, "method": "tools/list", "params": {}},
        session_id,
    )
    result = parse_rpc_response(raw)
    if "error" in result:
        raise RuntimeError(f"tools/list failed: {result['error']}")
    tools = result.get("result", {}).get("tools", [])
    if not isinstance(tools, list):
        raise RuntimeError("MCP tools/list did not return a tools array")

    print(f"MCP endpoint: {ENDPOINT}")
    print(f"HTTP status: {status}")
    print(f"Discovered tools: {len(tools)}")
    for tool in tools:
        name = tool.get("name", "(unnamed)")
        description = " ".join(str(tool.get("description", "")).split())
        print(f"- {name}: {description[:300]}")
    if not tools:
        raise RuntimeError("No tools were advertised by the MCP server")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"PROBE FAILED: {exc}", file=sys.stderr)
        sys.exit(1)
