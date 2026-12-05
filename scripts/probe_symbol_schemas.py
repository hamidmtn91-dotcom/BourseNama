#!/usr/bin/env python3
"""Print RavIndex symbol search/detail tool schemas for the Android client."""
import json, os, urllib.request

URL=os.environ.get("RAVINDEX_MCP_URL","https://mcp.ravindex.workers.dev/")
PV="2025-03-26"

def post(payload, sid=None):
    h={"Content-Type":"application/json","Accept":"application/json, text/event-stream"}
    if sid: h["Mcp-Session-Id"]=sid
    req=urllib.request.Request(URL,data=json.dumps(payload).encode(),headers=h,method="POST")
    with urllib.request.urlopen(req,timeout=30) as r:
        raw=r.read().decode()
        sid2=r.headers.get("Mcp-Session-Id")
    if raw.startswith("data:") or "\ndata:" in raw:
        chunks=[]; lines=[]
        for line in raw.splitlines()+[""]:
            if line.startswith("data:"): lines.append(line[5:].strip())
            elif not line and lines:
                chunks.append("\n".join(lines)); lines=[]
        raw=next(x for x in reversed(chunks) if x.strip().startswith("{"))
    return json.loads(raw),sid2

init,sid=post({"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":PV,"capabilities":{},"clientInfo":{"name":"boursenama-schema","version":"1.0"}}})
post({"jsonrpc":"2.0","method":"notifications/initialized"},sid)
listed,_=post({"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}},sid)
for t in listed.get("result",{}).get("tools",[]):
    if t.get("name") in ("search","get_symbol"):
        print("\n"+t["name"]+"\n"+json.dumps(t.get("inputSchema",{}),ensure_ascii=False,indent=2))
