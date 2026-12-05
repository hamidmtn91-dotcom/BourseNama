#!/usr/bin/env python3
"""Smoke-test RavIndex symbol search and one symbol detail response."""
import json, os, time, urllib.error, urllib.request
URL=os.environ.get("RAVINDEX_MCP_URL","https://mcp.ravindex.workers.dev/")
PV="2025-03-26"

def post(payload,sid=None):
    h={"Content-Type":"application/json","Accept":"application/json, text/event-stream","User-Agent":"BourseNama-SymbolProbe/1.0"}
    if sid: h["Mcp-Session-Id"]=sid
    req=urllib.request.Request(URL,data=json.dumps(payload).encode(),headers=h,method="POST")
    for n in range(5):
        try:
            with urllib.request.urlopen(req,timeout=30) as r:
                raw=r.read().decode("utf-8","replace"); sid=r.headers.get("Mcp-Session-Id") or sid
            if not raw.strip(): return {},sid
            if raw.startswith("data:") or "\\ndata:" in raw:
                chunks=[]; lines=[]
                for line in raw.splitlines()+[""]:
                    if line.startswith("data:"): lines.append(line[5:].strip())
                    elif not line and lines: chunks.append("\\n".join(lines)); lines=[]
                raw=next(x for x in reversed(chunks) if x.strip().startswith("{"))
            return json.loads(raw),sid
        except urllib.error.HTTPError as e:
            if e.code not in (429,500,502,503,504): raise RuntimeError(f"HTTP {e.code}: {e.read().decode('utf-8','replace')[:1000]}")
            time.sleep(2*(n+1))
    raise RuntimeError("MCP retry limit reached")

def main():
    init,sid=post({"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":PV,"capabilities":{},"clientInfo":{"name":"boursenama-symbol-test","version":"1.0"}}})
    for i,(name,args) in enumerate([("search",{"query":"فولاد"}),("get_symbol",{"symbol":"فولاد"}),("list_funds",{"group":"gold","limit":3}),("get_market_ranking",{"list":"buy-queue","limit":5}),("get_market_ranking",{"list":"sell-queue","limit":5}),("get_market_ranking",{"list":"top-real-inflow","limit":5})],2):
        result,_=post({"jsonrpc":"2.0","id":i,"method":"tools/call","params":{"name":name,"arguments":args}},sid)
        payload=result.get("result",{})
        print("\\n"+name+" isError="+str(payload.get("isError",False)))
        print(json.dumps(payload.get("structuredContent",payload.get("content",[])),ensure_ascii=False,indent=2)[:10000])
if __name__=="__main__": main()
