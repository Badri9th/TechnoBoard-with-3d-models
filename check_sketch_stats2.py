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
            loaded: typeof window.sketchfabViewerLoaded === 'function' ? 'function' : window.sketchfabViewerLoaded,
            statsKeys: window.sketchfabViewerStats ? Object.keys(window.sketchfabViewerStats) : null,
            supportKeys: window.sketchfabWebGLSupport ? Object.keys(window.sketchfabWebGLSupport) : null,
            glSupportSupported: window.sketchfabWebGLSupport ? window.sketchfabWebGLSupport.supported : null
        })
    """,
    "returnByValue": True
})
print(json.dumps(res, indent=2))
ws.close()
