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
        ({
            vertexCount: window.sketchfabViewerStats ? window.sketchfabViewerStats.vertexCount : null,
            geometryCount: window.sketchfabViewerStats ? window.sketchfabViewerStats.geometryCountAfter : null,
            shadingComplexity: window.sketchfabViewerStats ? window.sketchfabViewerStats.shadingComplexity : null,
            meshComplexity: window.sketchfabViewerStats ? window.sketchfabViewerStats.meshComplexity : null
        })
    """,
    "returnByValue": True
})
print(json.dumps(res, indent=2))
ws.close()
