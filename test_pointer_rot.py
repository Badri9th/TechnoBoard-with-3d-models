import json, websocket, urllib.request, time, subprocess
from PIL import Image, ImageChops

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

# 1. Device screencap before
subprocess.run(['adb', 'shell', 'screencap', '-p', '/sdcard/dev_rot_before.png'])
subprocess.run(['adb', 'pull', '/sdcard/dev_rot_before.png', r'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\dev_rot_before.png'])

# 2. Simulate PointerEvents rotation
res = send("Runtime.evaluate", {
    "expression": """
        (function() {
            var c = document.querySelector('canvas.canvas');
            if (!c) return { error: 'no canvas.canvas' };
            
            var rect = c.getBoundingClientRect();
            var startX = rect.left + rect.width / 2;
            var startY = rect.top + rect.height / 2;
            
            // Pointer down on canvas
            c.dispatchEvent(new PointerEvent('pointerdown', {
                clientX: startX, clientY: startY,
                screenX: startX, screenY: startY,
                pointerId: 1, pointerType: 'touch',
                button: 0, buttons: 1, isPrimary: true,
                bubbles: true, cancelable: true, view: window
            }));

            // Touch start as well
            var touch = new Touch({
                identifier: 1, target: c,
                clientX: startX, clientY: startY,
                screenX: startX, screenY: startY,
                pageX: startX, pageY: startY
            });
            c.dispatchEvent(new TouchEvent('touchstart', {
                touches: [touch], targetTouches: [touch], changedTouches: [touch],
                bubbles: true, cancelable: true, view: window
            }));

            // Pointer move on window
            for (var i = 1; i <= 20; i++) {
                var curX = startX + i * 15;
                window.dispatchEvent(new PointerEvent('pointermove', {
                    clientX: curX, clientY: startY,
                    screenX: curX, screenY: startY,
                    pointerId: 1, pointerType: 'touch',
                    button: 0, buttons: 1, isPrimary: true,
                    bubbles: true, cancelable: true, view: window
                }));
                var moveTouch = new Touch({
                    identifier: 1, target: c,
                    clientX: curX, clientY: startY,
                    screenX: curX, screenY: startY,
                    pageX: curX, pageY: startY
                });
                window.dispatchEvent(new TouchEvent('touchmove', {
                    touches: [moveTouch], targetTouches: [moveTouch], changedTouches: [moveTouch],
                    bubbles: true, cancelable: true, view: window
                }));
            }

            // Pointer up
            window.dispatchEvent(new PointerEvent('pointerup', {
                clientX: startX + 300, clientY: startY,
                screenX: startX + 300, screenY: startY,
                pointerId: 1, pointerType: 'touch',
                button: 0, buttons: 0, isPrimary: true,
                bubbles: true, cancelable: true, view: window
            }));

            return { success: true };
        })()
    """,
    "returnByValue": True
})
print("Pointer rotation eval:", json.dumps(res, indent=2))
ws.close()

time.sleep(1)

# 3. Device screencap after
subprocess.run(['adb', 'shell', 'screencap', '-p', '/sdcard/dev_rot_after.png'])
subprocess.run(['adb', 'pull', '/sdcard/dev_rot_after.png', r'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\dev_rot_after.png'])

im1 = Image.open(r'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\dev_rot_before.png').crop((260, 98, 851, 689))
im2 = Image.open(r'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\dev_rot_after.png').crop((260, 98, 851, 689))
diff = ImageChops.difference(im1, im2)
print("Device Screen 3D Diff BBox:", diff.getbbox())
