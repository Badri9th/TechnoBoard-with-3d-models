import json, websocket, urllib.request

req = urllib.request.urlopen('http://localhost:9222/json/list')
page = [t for t in json.loads(req.read().decode()) if t.get('type') == 'page'][0]
ws = websocket.create_connection(page['webSocketDebuggerUrl'], suppress_origin=True)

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
            var cx = window.innerWidth / 2;
            var cy = window.innerHeight / 2;
            var topEl = document.elementFromPoint(cx, cy);
            var hierarchy = [];
            var cur = topEl;
            while (cur && cur !== document.body) {
                hierarchy.push({
                    tag: cur.tagName,
                    cls: cur.className,
                    id: cur.id
                });
                cur = cur.parentElement;
            }
            return {
                center: { x: cx, y: cy },
                topElement: topEl ? { tag: topEl.tagName, cls: topEl.className } : null,
                hierarchy: hierarchy
            };
        })()
    """,
    "returnByValue": True
})
print("Top element at center:", json.dumps(res, indent=2))
ws.close()
