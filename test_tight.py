import json
from PIL import Image, ImageDraw

def render_tight_item(elements):
    minX = float('inf'); minY = float('inf'); maxX = float('-inf'); maxY = float('-inf')
    for el in elements:
        if el.get('isDeleted'): continue
        x = float(el.get('x', 0)); y = float(el.get('y', 0)); w = float(el.get('width', 0)); h = float(el.get('height', 0))
        points = el.get('points')
        if points and len(points) > 0:
            for pt in points:
                px = x + float(pt[0]); py = y + float(pt[1])
                minX = min(minX, px); minY = min(minY, py); maxX = max(maxX, px); maxY = max(maxY, py)
        else:
            minX = min(minX, min(x, x+w)); minY = min(minY, min(y, y+h))
            maxX = max(maxX, max(x, x+w)); maxY = max(maxY, max(y, y+h))

    elW = max(maxX - minX, 10)
    elH = max(maxY - minY, 10)

    maxDim = 320.0
    scale = min(maxDim / elW, maxDim / elH)
    padding = 8.0

    bmpW = int(elW * scale + padding * 2)
    bmpH = int(elH * scale + padding * 2)

    im = Image.new('RGBA', (bmpW, bmpH), (0, 0, 0, 0)) # Transparent
    draw = ImageDraw.Draw(im)

    offX = padding - minX * scale
    offY = padding - minY * scale

    def tx(x): return x * scale + offX
    def ty(y): return y * scale + offY

    def parse_col(c, fallback=(226, 232, 240, 255)):
        if not c or c == 'transparent': return None
        if c == '#fff': return (255, 255, 255, 255)
        if c.startswith('#') and len(c) == 7:
            r = int(c[1:3], 16); g = int(c[3:5], 16); b = int(c[5:7], 16)
            return (r, g, b, 255)
        return fallback

    for el in elements:
        if el.get('isDeleted'): continue
        t = el.get('type')
        x = float(el.get('x', 0)); y = float(el.get('y', 0)); w = float(el.get('width', 0)); h = float(el.get('height', 0))
        s_col_str = el.get('strokeColor', '#E2E8F0')
        bg_col_str = el.get('backgroundColor', 'transparent')
        
        has_fill = bg_col_str != 'transparent' and bool(bg_col_str)
        fill_col = parse_col(bg_col_str)
        stroke_col = parse_col(s_col_str)
        if stroke_col and stroke_col[0] < 40 and stroke_col[1] < 40 and stroke_col[2] < 40 and not has_fill:
            stroke_col = (241, 245, 249, 255)

        points = el.get('points')
        if points and len(points) > 1:
            pts = [(tx(x + float(p[0])), ty(y + float(p[1]))) for p in points]
            if has_fill and len(pts) > 2:
                draw.polygon(pts, fill=fill_col)
            draw.line(pts, fill=stroke_col or (241, 245, 249, 255), width=max(int(2 * scale), 2))
        elif t == 'rectangle':
            rx1, ry1 = tx(min(x, x+w)), ty(min(y, y+h))
            rx2, ry2 = tx(max(x, x+w)), ty(max(y, y+h))
            if has_fill:
                draw.rectangle([rx1, ry1, rx2, ry2], fill=fill_col)
            draw.rectangle([rx1, ry1, rx2, ry2], outline=stroke_col or (241, 245, 249, 255), width=max(int(2 * scale), 2))
        elif t == 'ellipse':
            rx1, ry1 = tx(min(x, x+w)), ty(min(y, y+h))
            rx2, ry2 = tx(max(x, x+w)), ty(max(y, y+h))
            if has_fill:
                draw.ellipse([rx1, ry1, rx2, ry2], fill=fill_col)
            draw.ellipse([rx1, ry1, rx2, ry2], outline=stroke_col or (241, 245, 249, 255), width=max(int(2 * scale), 2))
        elif t == 'diamond':
            pts = [
                (tx(x + w / 2), ty(y)),
                (tx(x + w), ty(y + h / 2)),
                (tx(x + w / 2), ty(y + h)),
                (tx(x), ty(y + h / 2))
            ]
            if has_fill:
                draw.polygon(pts, fill=fill_col)
            draw.polygon(pts, outline=stroke_col or (241, 245, 249, 255), width=max(int(2 * scale), 2))

    # Auto trim transparent borders
    bbox = im.getbbox()
    if bbox:
        pad = 4
        left = max(0, bbox[0] - pad)
        top = max(0, bbox[1] - pad)
        right = min(im.width, bbox[2] + pad)
        bottom = min(im.height, bbox[3] + pad)
        im = im.crop((left, top, right, bottom))

    return im

with open(r'c:\Users\Badri\Downloads\software-architecture.excalidrawlib', 'r', encoding='utf-8') as f:
    data = json.load(f)
lib = data.get('library') or []
for i, item in enumerate(lib):
    im = render_tight_item(item)
    print(f"Item {i} tight size: {im.size}, aspect: {im.width / im.height:.2f}")
    im.save(rf'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\tight_{i}.png')
