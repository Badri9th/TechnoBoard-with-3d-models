import json, websocket, urllib.request

# First let's tap on the motherboard card again to load it back onto the canvas!
import subprocess, time
subprocess.run(['adb', 'shell', 'input', 'tap', '927', '669']) # Elements button
time.sleep(1)
subprocess.run(['adb', 'shell', 'input', 'tap', '998', '488']) # 3D Models
time.sleep(1)
subprocess.run(['adb', 'shell', 'input', 'tap', '1108', '263']) # Motherboard chip
time.sleep(3)
subprocess.run(['adb', 'shell', 'input', 'tap', '1168', '455']) # MotherBoard + Components
time.sleep(4)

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

# Let's inspect all global variables and viewer objects
res = send("Runtime.evaluate", {
    "expression": """
        (function() {
            var res = {};
            for (var k in window) {
                if (k.startsWith('sketch') || k.startsWith('OSG') || k.startsWith('Viewer') || k.startsWith('api') || k.startsWith('client')) {
                    res[k] = typeof window[k];
                }
            }
            return res;
        })()
    """,
    "returnByValue": True
})
print("Global sketch keys:", json.dumps(res, indent=2))
ws.close()
