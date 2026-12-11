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

# Enable console and log
send("Console.enable")
send("Log.enable")
send("Runtime.enable")

res = send("Runtime.evaluate", {
    "expression": """
        (function() {
            var c = document.querySelector('canvas.canvas') || document.querySelector('canvas');
            var gl = null;
            if (c) {
                try { gl = c.getContext('webgl2') || c.getContext('webgl'); } catch(e){}
            }
            return {
                title: document.title,
                scripts: Array.from(document.querySelectorAll('script')).map(s => s.src).filter(Boolean),
                hasWebGL: !!gl,
                glRenderer: gl ? gl.getParameter(gl.getExtension('WEBGL_debug_renderer_info')?.UNMASKED_RENDERER_WEBGL || 0) : 'none',
                errors: window.__errors || []
            };
        })()
    """,
    "returnByValue": True
})
print("Page Info:", json.dumps(res, indent=2))
ws.close()
