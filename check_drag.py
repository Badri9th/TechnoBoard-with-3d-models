import json, websocket, urllib.request

req = urllib.request.urlopen("http://localhost:9222/json/list")
page = [t for t in json.loads(req.read().decode()) if t.get("type") == "page"][0]
ws_url = page["webSocketDebuggerUrl"]
ws = websocket.create_connection(ws_url, suppress_origin=True)

def send(cmd, params=None):
    if params is None: params = {}
    msg = {"id": 1, "method": cmd, "params": params}
    ws.send(json.dumps(msg))
    while True:
        resp = json.loads(ws.recv())
        if resp.get("id") == 1:
            return resp

# Let's inspect the canvas and see what event listeners are on it, or what happens when we drag
js_code = """
(function() {
    var c = document.querySelector('canvas.canvas') || document.querySelector('canvas');
    if (!c) return { error: 'no canvas' };
    
    var rect = c.getBoundingClientRect();
    
    // Simulate drag via PointerEvents or MouseEvents
    var startX = rect.left + rect.width / 2;
    var startY = rect.top + rect.height / 2;
    var endX = startX + 150;
    var endY = startY;
    
    function firePointer(type, x, y, buttons) {
        c.dispatchEvent(new PointerEvent(type, {
            clientX: x, clientY: y,
            screenX: x, screenY: y,
            pointerId: 1, pointerType: 'touch',
            isPrimary: true,
            button: 0, buttons: buttons,
            bubbles: true, cancelable: true, view: window
        }));
    }

    function fireMouse(type, x, y, buttons) {
        c.dispatchEvent(new MouseEvent(type, {
            clientX: x, clientY: y,
            screenX: x, screenY: y,
            button: 0, buttons: buttons,
            bubbles: true, cancelable: true, view: window
        }));
    }

    return {
        rect: { left: rect.left, top: rect.top, width: rect.width, height: rect.height },
        windowSize: { w: window.innerWidth, h: window.innerHeight }
    };
})()
"""

res = send("Runtime.evaluate", {
    "expression": js_code,
    "returnByValue": True
})
print("Canvas info:", json.dumps(res, indent=2))
ws.close()
