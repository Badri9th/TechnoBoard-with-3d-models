import json, websocket, urllib.request, time
from PIL import Image, ImageChops
import subprocess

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

# 1. Take a screenshot before via CDP Page.captureScreenshot
s1 = send("Page.captureScreenshot")
with open(r"C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\cdp_s1.png", "wb") as f:
    import base64
    f.write(base64.b64decode(s1["result"]["data"]))

# 2. Dispatch Mouse Drag via Input.dispatchMouseEvent
# MouseDown at (190, 190)
send("Input.dispatchMouseEvent", {
    "type": "mousePressed",
    "x": 190, "y": 190,
    "button": "left",
    "clickCount": 1
})

for i in range(10):
    x = 190 + (i + 1) * 15
    send("Input.dispatchMouseEvent", {
        "type": "mouseMoved",
        "x": x, "y": 190,
        "button": "left",
        "buttons": 1
    })
    time.sleep(0.02)

send("Input.dispatchMouseEvent", {
    "type": "mouseReleased",
    "x": 340, "y": 190,
    "button": "left"
})

time.sleep(0.5)

# 3. Take a screenshot after via CDP
s2 = send("Page.captureScreenshot")
with open(r"C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\cdp_s2.png", "wb") as f:
    f.write(base64.b64decode(s2["result"]["data"]))

ws.close()

im1 = Image.open(r"C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\cdp_s1.png")
im2 = Image.open(r"C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\cdp_s2.png")
diff = ImageChops.difference(im1, im2)
print("CDP Mouse Drag Diff:", diff.getbbox())
