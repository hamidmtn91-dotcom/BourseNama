#!/usr/bin/env python3
"""Print RavIndex symbol search/detail tool schemas."""
import json, os, time, urllib.error, urllib.request
URL=os.environ.get("RAVINDEX_MCP_URL","https://mcp.ravindex.workers.dev/")
PV="2025-03-26"

def post(payload, sid=None, expect_json=True):
    headers={"Content-Type":"application/json","Accept":"application/json, text/event-stream","User-Agent":"BourseNama-SchemaProbe/1.0"}
    if sid: headers["Mcp-Session-Id"]=sid
    req=urllib.request.Request(URL,data=json.dumps(payload).encode(),headers=headers,method="POST")
    last=None
    for attempt in range(5):
        try:
            with urllib.request.urlopen(req,timeout=30) as response:
                raw=response.read().decode("utf-8","replace")
                sid2=response.headers.get("Mcp-Session-Id") or sid
            if not raw.strip(): return {},sid2
            if raw.startswith("data:") or "\ndata:" in raw:
                chunks=[]; lines=[]
                for line in raw.splitlines()+[""]:
                    if line.startswith("data:"): lines.append(line[5:].strip())
                    elif not line and lines: chunks.append("\n".join(lines)); lines=[]
                raw=next(x for x in reversed(chunks) if x.strip().startswith("{"))
            return json.loads(raw),sid2
        except urllib.error.HTTPError as e:
            last=f"HTTP {e.code}: {e.read().decode('utf-8','replace')[:1000]}"
            if e.code not in (429,500,502,503,504): break
        except Exception as e:
            last=str(e)
        time.sleep(2*(attempt+1))
    raise RuntimeError(last or "MCP request failed")

init,sid=post({"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":PV,"capabilities":{},"clientInfo":{"name":"boursenama-schema","version":"1.0"}}})
if "error" in init: raise RuntimeError(init["error"])
post({"jsonrpc":"2.0","method":"notifications/initialized"},sid,False)
listed,_=post({"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}},sid)
for tool in listed.get("result",{}).get("tools",[]):
    if tool.get("name") in ("search","get_symbol","list_funds","get_market_ranking"):
        print("\n"+tool["name"]+"\n"+json.dumps(tool.get("inputSchema",{}),ensure_ascii=False,indent=2))
