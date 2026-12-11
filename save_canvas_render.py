import json, websocket, urllib.request, base64

req = urllib.request.urlopen('http://localhost:9222/json/list')
page = [t for t in json.loads(req.read().decode()) if t.get('type') == 'page'][0]
ws = websocket.create_connection(page['webSocketDebuggerUrl'], suppress_origin=True)
ws.send(json.dumps({
    'id': 1,
    'method': 'Runtime.evaluate',
    'params': {
        'expression': 'document.querySelector("canvas.canvas").toDataURL()',
        'returnByValue': True
    }
}))
resp = json.loads(ws.recv())
data_url = resp['result']['result']['value']
data = base64.b64decode(data_url.split(',')[1])
with open(r'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\canvas_render.png', 'wb') as f:
    f.write(data)
print('Saved canvas_render.png, bytes:', len(data))
ws.close()
