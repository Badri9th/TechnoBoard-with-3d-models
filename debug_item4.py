import json
from PIL import Image

with open(r'c:\Users\Badri\Downloads\software-architecture.excalidrawlib', 'r', encoding='utf-8') as f:
    data = json.load(f)

lib = data.get('library') or data.get('libraryItems') or []
item4 = lib[4]
print(f"Number of elements in item 4: {len(item4)}")

# Let's inspect each element's points and coords in item 4:
for idx, el in enumerate(item4):
    print(f"El {idx}: type={el.get('type')}, x={el.get('x')}, y={el.get('y')}, w={el.get('width')}, h={el.get('height')}, points={el.get('points')}")
