"""Cliente mínimo do Blockbench MCP (HTTP) para usar sem registrar o servidor no Claude.
uso: python bbmcp.py list | python bbmcp.py call <tool> '<json args>'"""
import json, sys, urllib.request, os
URL = "http://localhost:3000/bb-mcp"
SESS = os.path.join(os.environ.get("TEMP", "."), "bbmcp_session.txt")


def post(body, sid=None):
    h = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
    if sid:
        h["mcp-session-id"] = sid
    req = urllib.request.Request(URL, data=json.dumps(body).encode(), headers=h, method="POST")
    with urllib.request.urlopen(req, timeout=300) as r:
        raw = r.read().decode("utf-8")
        sid2 = r.headers.get("mcp-session-id")
    if raw.startswith("event:") or raw.startswith("data:"):
        for line in raw.splitlines():
            if line.startswith("data:"):
                raw = line[5:].strip()
    return (json.loads(raw) if raw.strip() else None), sid2


def session():
    if os.path.exists(SESS):
        return open(SESS).read().strip()
    r, sid = post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "cc", "version": "1"}}})
    post({"jsonrpc": "2.0", "method": "notifications/initialized"}, sid)
    open(SESS, "w").write(sid)
    return sid


def call(method, params):
    sid = session()
    try:
        r, _ = post({"jsonrpc": "2.0", "id": 2, "method": method, "params": params}, sid)
    except Exception:
        os.remove(SESS)
        sid = session()
        r, _ = post({"jsonrpc": "2.0", "id": 2, "method": method, "params": params}, sid)
    return r


def tool(name, args=None):
    r = call("tools/call", {"name": name, "arguments": args or {}})
    if "error" in r:
        raise RuntimeError(r["error"])
    return r["result"]


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    if sys.argv[1] == "list":
        for t in call("tools/list", {})["result"]["tools"]:
            print("-", t["name"], ":", (t.get("description") or "")[:160].replace("\n", " "))
            if len(sys.argv) > 2:
                print("   ", json.dumps(t.get("inputSchema"))[:600])
    else:
        res = tool(sys.argv[2], json.loads(sys.argv[3]) if len(sys.argv) > 3 else {})
        k = 0
        for c in res.get("content", []):
            if c.get("type") == "image":
                import base64
                out = os.environ.get("BBOUT", "bb_shot") + (f"_{k}" if k else "") + ".png"
                open(out, "wb").write(base64.b64decode(c["data"]))
                print("[image ->", out, "]")
                k += 1
            else:
                print(c.get("text", c.get("type")) if c.get("type") == "text" else f"[{c.get('type')}]")
