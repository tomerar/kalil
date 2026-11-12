"""Kalil brand mark (D-65): six rounded aperture blades around a coral centre.

Regenerates every icon file from one geometry, so they never drift:
  ic_launcher_foreground.xml, ic_launcher_monochrome.xml, ic_stat_kalil.xml (Android vector drawables),
  kalil-icon.svg (master) and preview_sheet.png (home screen, 96/48 px, themed, status bar).
Run:  pip install shapely pillow && python3 build_mark.py   (writes into the current directory)
Then copy the three XML files to android/app/src/main/res/drawable/.
"""
import math
from shapely.geometry import Point, Polygon, box
from shapely.ops import unary_union
from PIL import Image, ImageDraw

C=54.0; R=31.5; r=10.5; GAP=1.9; ROUND=1.7; DOT=8.0; OFF=-90
BG=(0x2F,0x8F,0x6B); CREAM=(0xF6,0xF9,0xF7); MINT=(0xBF,0xE8,0xD2); CORAL=(0xE8,0x87,0x5A)

disk=Point(C,C).buffer(R,resolution=128)
def half(i):
    a=math.radians(OFF+i*60); n=(math.cos(a),math.sin(a))
    # big polygon for n·(x-C) >= r
    big=200; px,py=C+n[0]*r, C+n[1]*r; dx,dy=-n[1],n[0]
    pts=[(px+dx*big,py+dy*big),(px-dx*big,py-dy*big),(px-dx*big+n[0]*big,py-dy*big+n[1]*big),(px+dx*big+n[0]*big,py+dy*big+n[1]*big)]
    return Polygon(pts)
H=[half(i) for i in range(6)]
blades=[]
for i in range(6):
    b=disk.intersection(H[i]).difference(H[(i+1)%6])
    b=b.buffer(-GAP/2,join_style=2).buffer(-ROUND,resolution=24).buffer(ROUND,resolution=24)
    if b.geom_type!='Polygon': b=max(b.geoms,key=lambda g:g.area)
    blades.append(b.simplify(0.04))
dot=Point(C,C).buffer(DOT,resolution=64)

def path(poly,scale=1.0,shift=0.0):
    pts=[((x-C)*scale+C+shift,(y-C)*scale+C+shift) for x,y in poly.exterior.coords]
    return "M"+" L".join(f"{x:.2f},{y:.2f}" for x,y in pts)+"Z"
def hexc(c): return "#FF%02X%02X%02X"%c

# --- Android vector drawables
fg=['<?xml version="1.0" encoding="utf-8"?>',
'<!-- Kalil mark (2026-11-12): six rounded aperture blades around a coral centre = "snap your food". Adaptive 108dp canvas; everything inside the 66dp safe circle. -->',
'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">']
for i,b in enumerate(blades):
    fg.append(f'    <path android:fillColor="{hexc(CREAM if i%2==0 else MINT)}" android:pathData="{path(b)}" />')
fg.append(f'    <path android:fillColor="{hexc(CORAL)}" android:pathData="{path(dot)}" />')
fg.append('</vector>')
open('ic_launcher_foreground.xml','w').write("\n".join(fg)+"\n")
mono=['<?xml version="1.0" encoding="utf-8"?>',
'<!-- Monochrome layer for themed icons (Android 13+): one colour, the system tints it. -->',
'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">']
for b in blades: mono.append(f'    <path android:fillColor="#FFFFFFFF" android:pathData="{path(b)}" />')
mono.append(f'    <path android:fillColor="#FFFFFFFF" android:pathData="{path(dot)}" />')
mono.append('</vector>')
open('ic_launcher_monochrome.xml','w').write("\n".join(mono)+"\n")
# notification 24dp: scale mark to fill 22/24
s=11.0/R
st=['<?xml version="1.0" encoding="utf-8"?>',
'<!-- Status-bar icon: the Kalil aperture mark, white on transparent (Android tints it). -->',
'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">']
for b in blades: st.append(f'    <path android:fillColor="#FFFFFFFF" android:pathData="{path(b,s,12-C)}" />')
st.append(f'    <path android:fillColor="#FFFFFFFF" android:pathData="{path(dot,s,12-C)}" />')
st.append('</vector>')
open('ic_stat_kalil.xml','w').write("\n".join(st)+"\n")
# SVG master
svg=[f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108"><rect width="108" height="108" fill="#{BG[0]:02X}{BG[1]:02X}{BG[2]:02X}"/>']
for i,b in enumerate(blades): svg.append(f'<path fill="#%02X%02X%02X" d="{path(b)}"/>'%(CREAM if i%2==0 else MINT))
svg.append(f'<path fill="#%02X%02X%02X" d="{path(dot)}"/>'%CORAL); svg.append('</svg>')
open('kalil-icon.svg','w').write("".join(svg))

# --- previews
S=10
def draw(colors_bg,blade_cols,dot_col,size=108,mark_scale=1.0):
    im=Image.new('RGBA',(108*S,108*S),colors_bg); d=ImageDraw.Draw(im)
    for i,b in enumerate(blades):
        d.polygon([((x-C)*mark_scale*S+C*S,(y-C)*mark_scale*S+C*S) for x,y in b.exterior.coords],fill=blade_cols[i%2])
    d.ellipse(((C-DOT*mark_scale)*S,(C-DOT*mark_scale)*S,(C+DOT*mark_scale)*S,(C+DOT*mark_scale)*S),fill=dot_col)
    return im
def masked(im,out):
    c=int(im.width*18/108); im=im.crop((c,c,im.width-c,im.height-c)).resize((out,out),Image.LANCZOS)
    m=Image.new('L',(out*4,out*4),0); ImageDraw.Draw(m).ellipse((0,0,out*4-1,out*4-1),fill=255); m=m.resize((out,out),Image.LANCZOS)
    o=Image.new('RGBA',(out,out),(0,0,0,0)); o.paste(im,(0,0),m); return o
full=draw(BG+(255,),(CREAM,MINT),CORAL)
themed=draw((222,234,226,255),((32,72,56),(32,72,56)),(32,72,56))
full.resize((432,432),Image.LANCZOS).save('preview_full.png')
sheet=Image.new('RGB',(1100,330),(246,249,247)); 
sheet.paste(full.resize((240,240),Image.LANCZOS),(20,45))
for x,img,sz in [(300,full,200),(540,full,96),(680,full,48),(780,themed,96),(920,themed,48)]:
    m=masked(img,sz); sheet.paste(m,(x,45+(200-sz)//2),m)
# notification on dark bar
bar=Image.new('RGB',(120,60),(30,30,30)); st_im=draw((0,0,0,0),((255,255,255),(255,255,255)),(255,255,255),mark_scale=1.0)
c=int(st_im.width*(C-R-1)/108); st_im=st_im.crop((c,c,st_im.width-c,st_im.height-c)).resize((24,24),Image.LANCZOS)
bar.paste(st_im,(20,18),st_im); bar.paste(st_im.resize((36,36),Image.LANCZOS),(60,12),st_im.resize((36,36),Image.LANCZOS))
sheet.paste(bar,(960,260))
from PIL import ImageFont
f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',18)
d=ImageDraw.Draw(sheet)
for x,t in [(20,"master"),(300,"home screen"),(540,"96 px"),(680,"48 px"),(780,"themed 96"),(920,"themed 48"),(960,"status bar")]:
    d.text((x,15 if x!=960 else 235),t,fill=(30,30,30),font=f)
sheet.save('preview_sheet.png'); print('ok', [round(b.area,1) for b in blades])
