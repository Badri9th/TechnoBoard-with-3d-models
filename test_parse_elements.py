import json
from PIL import Image, ImageDraw

with open(r'c:\Users\Badri\Downloads\software-architecture.excalidrawlib', 'r', encoding='utf-8') as f:
    data = json.load(f)

lib = data.get('library') or data.get('libraryItems') or []

for i, item in enumerate(lib):
    elements = item if isinstance(item, list) else item.get('elements', [])
    print(f'=== Item {i} ({len(elements)} elements) ===')
    for el in elements:
        print(f"  type={el.get('type')}, x={el.get('x')}, y={el.get('y')}, w={el.get('width')}, h={el.get('height')}, stroke={el.get('strokeColor')}, bg={el.get('backgroundColor')}, points={len(el.get('points', []))}")
