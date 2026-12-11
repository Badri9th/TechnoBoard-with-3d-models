from PIL import Image

def trim_transparent(im, pad=4):
    # Find bounding box of non-transparent pixels
    bbox = im.getbbox()
    if not bbox:
        return im
    left = max(0, bbox[0] - pad)
    top = max(0, bbox[1] - pad)
    right = min(im.width, bbox[2] + pad)
    bottom = min(im.height, bbox[3] + pad)
    return im.crop((left, top, right, bottom))

# Test on item 4
im4 = Image.open(r'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\item_4.png')
print("Original item_4 size:", im4.size)
# Item 4 before trimming has bg (30, 41, 59, 255). Let's convert bg to transparent:
datas = im4.getdata()
new_data = []
for item in datas:
    if item[0] == 30 and item[1] == 41 and item[2] == 59:
        new_data.append((0, 0, 0, 0))
    else:
        new_data.append(item)
im4.putdata(new_data)

trimmed4 = trim_transparent(im4)
print("Trimmed item_4 size:", trimmed4.size)
trimmed4.save(r'C:\Users\Badri\.gemini\antigravity\brain\71d7df0b-46a0-4e88-806d-e0378ec66acf\trimmed_item_4.png')
