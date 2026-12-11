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

js_code = """
(function() {
    var buttons = Array.from(document.querySelectorAll('button, a, div[role="button"]')).map(function(b) {
        return {
            tag: b.tagName,
            text: b.innerText,
            className: b.className,
            visible: b.offsetParent !== null
        };
    });
    var heavyEls = Array.from(document.querySelectorAll('*'))
        .filter(function(el) { return el.children.length === 0 && (el.innerText || '').indexOf('too heavy') !== -1; })
        .map(function(el) {
            return {
                tag: el.tagName,
                cls: el.className,
                text: el.innerText,
                parentTag: el.parentElement ? el.parentElement.tagName : null,
                parentCls: el.parentElement ? el.parentElement.className : null,
                grandParentHtml: el.parentElement && el.parentElement.parentElement ? el.parentElement.parentElement.outerHTML.slice(0, 500) : null
            };
        });
    return {
        buttons: buttons,
        heavyEls: heavyEls
    };
})()
"""

res = send("Runtime.evaluate", {
    "expression": js_code,
    "returnByValue": True
})
print(json.dumps(res, indent=2))
ws.close()
