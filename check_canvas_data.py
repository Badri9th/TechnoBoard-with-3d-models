import json, websocket, urllib.request

req = urllib.request.urlopen("http://localhost:9222/json/list")
page = [t for t in json.loads(req.read().decode()) if t.get("type") == "page"][0]
ws_url = page["webSocketDebuggerUrl"]
ws = websocket.create_connection(ws_url, suppress_origin=True)

msg_id = 1
def send(cmd, params=None):
    global msg_id
    if params is None: params = {}
    msg_id += 1
    m = {"id": msg_id, "method": cmd, "params": params}
    ws.send(json.dumps(m))
    while True:
        resp = json.loads(ws.recv())
        if resp.get("id") == msg_id:
            return resp

res = send("Runtime.evaluate", {
    "expression": """
        (function() {
            var c = document.querySelector('canvas.canvas') || document.querySelector('canvas');
            if (!c) return { error: 'no canvas' };
            try {
                var data = c.toDataURL('image/png');
                return {
                    dataLen: data.length,
                    dataHeader: data.slice(0, 100),
                    isInitial: data.slice(0, 50)
                };
            } catch(e) {
                return { error: e.toString() };
            }
        })()
    """,
    "returnByValue": True
})
print("Canvas toDataURL:", json.dumps(res, indent=2))
ws.close()
