from PIL import Image; import sys, os
files = sys.argv[2:]; scale = 8
ims = [Image.open(f).convert('RGBA') for f in files]
W = sum(i.width*scale + 8 for i in ims); H = max(i.height*scale for i in ims)
out = Image.new('RGBA', (W, H), (90, 130, 70, 255)); x = 0
for i in ims:
    big = i.resize((i.width*scale, i.height*scale), Image.NEAREST); out.alpha_composite(big, (x, 0)); x += big.width + 8
out.save(sys.argv[1])
