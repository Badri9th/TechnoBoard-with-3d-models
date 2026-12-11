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

# Get document node and resolve canvas.canvas
doc = send("DOM.getDocument")
canvas_node = send("DOM.querySelector", {
    "nodeId": doc["result"]["root"]["nodeId"],
    "selector": "canvas.canvas"
})
node_id = canvas_node["result"]["nodeId"]
canvas_obj = send("DOM.resolveNode", {"nodeId": node_id})
object_id = canvas_obj["result"]["object"]["objectId"]

listeners = send("DOMDebugger.getEventListeners", {"objectId": object_id})
print("Canvas listeners:", json.dumps([l["type"] for l in listeners["result"]["listeners"]], indent=2))

# Also check window listeners
win_obj = send("Runtime.evaluate", {"expression": "window"})
win_obj_id = win_obj["result"]["result"]["objectId"]
win_listeners = send("DOMDebugger.getEventListeners", {"objectId": win_obj_id})
print("Window listeners:", json.dumps([l["type"] for l in win_listeners["result"]["listeners"]], indent=2))

# Also check document listeners
doc_obj = send("Runtime.evaluate", {"expression": "document"})
doc_obj_id = doc_obj["result"]["result"]["objectId"]
doc_listeners = send("DOMDebugger.getEventListeners", {"objectId": doc_obj_id})
print("Document listeners:", json.dumps([l["type"] for l in doc_listeners["result"]["listeners"]], indent=2))

ws.close()
