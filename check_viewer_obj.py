import json, websocket, urllib.request, time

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

# Evaluate window.__viewer or Sketchfab viewer objects
res = send("Runtime.evaluate", {
    "expression": """
        (function() {
            var keys = Object.keys(window).filter(k => k.toLowerCase().includes('viewer') || k.toLowerCase().includes('sketch') || k.toLowerCase().includes('app'));
            var loadingStatus = document.querySelector('.loading-text, .progress-bar, .loading, .error')?.innerText || 'none';
            var errorStatus = document.querySelector('.error-message, .error')?.innerText || 'none';
            return {
                keys: keys,
                loadingStatus: loadingStatus,
                errorStatus: errorStatus,
                windowLocation: window.location.href,
                readyState: document.readyState
            };
        })()
    """,
    "returnByValue": True
})
print("Viewer info:", json.dumps(res, indent=2))
ws.close()
