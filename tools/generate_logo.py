from PIL import Image,ImageDraw
from pathlib import Path
im=Image.new("RGBA",(512,512),(22,64,145,255));d=ImageDraw.Draw(im)
for y in range(512):
 t=y/511;d.line((0,y,512,y),fill=(int(24+16*t),int(74+42*t),int(160+65*t),255))
d.rounded_rectangle((54,54,458,458),104,fill=(17,38,76,255),outline=(125,180,255,255),width=7)
d.rounded_rectangle((132,92,365,410),28,fill=(246,249,255,255));d.polygon([(294,92),(365,163),(294,163)],fill=(190,213,245,255))
for y,w in [(207,145),(250,145),(293,112)]:d.rounded_rectangle((174,y,174+w,y+13),6,fill=(92,116,151,255))
d.rounded_rectangle((292,286,344,424),18,fill=(44,132,255,255));d.polygon([(292,286),(344,286),(318,246)],fill=(44,132,255,255));d.polygon([(292,424),(344,424),(318,458)],fill=(255,210,120,255))
for density,size in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
 p=Path("app/src/main/res")/("mipmap-"+density);p.mkdir(parents=True,exist_ok=True);im.resize((size,size),Image.Resampling.LANCZOS).save(p/"ic_launcher.png")
im.save("QuickEditPlus-logo.png");print("Pillow launcher icons generated")
