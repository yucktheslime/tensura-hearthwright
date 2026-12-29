"""Original crown-and-throne seal for Abyssal Throne and the Demon Lord skill icon."""
import math,sys
from PIL import Image,ImageDraw,ImageFilter
S=1024;C=S/2
def art():
    im=Image.new("RGBA",(S,S),(0,0,0,0));d=ImageDraw.Draw(im)
    red=(230,20,45,255);hi=(255,120,120,255);blk=(10,0,4,255)
    def ring(r,w,c=red):d.ellipse([C-r,C-r,C+r,C+r],outline=c,width=w)
    ring(490,14);ring(470,5,hi);ring(400,10);ring(385,4,hi);ring(300,8)
    for i in range(36):
        a=i*math.tau/36;x=C+math.cos(a)*435;y=C+math.sin(a)*435
        ux,uy=math.cos(a),math.sin(a);vx,vy=-uy,ux
        P=lambda u,v:(x+ux*u+vx*v,y+uy*u+vy*v)
        k=i%4
        segs=[[(-18,0),(18,0),(-6,12)],[(-18,-10),(18,10),(-18,10)],[(-16,-12),(16,-12),(0,12)],[(-18,0),(18,0),(18,12)]][k]
        d.line([P(*q) for q in segs],fill=hi,width=5)
    pts=[(C+math.cos(i*math.tau/8)*385,C+math.sin(i*math.tau/8)*385) for i in range(8)]
    for i in range(8):d.line([pts[i],pts[(i+3)%8]],fill=red,width=6)
    d.ellipse([C-290,C-290,C+290,C+290],fill=(20,0,6,200),outline=red,width=8)
    # throne
    th=[(C-110,C+210),(C-110,C-40),(C-70,C-110),(C,C-150),(C+70,C-110),(C+110,C-40),(C+110,C+210),(C+70,C+210),(C+70,C+120),(C-70,C+120),(C-70,C+210)]
    d.polygon(th,fill=blk,outline=hi);d.line(th+[th[0]],fill=hi,width=8)
    d.rectangle([C-150,C+40,C+150,C+80],fill=blk,outline=red,width=7)
    d.polygon([(C,C-60),(C+40,C-10),(C,C+40),(C-40,C-10)],fill=red)
    # crown
    cr=[(C-120,C-150),(C-140,C-250),(C-70,C-200),(C,C-280),(C+70,C-200),(C+140,C-250),(C+120,C-150)]
    d.polygon(cr,fill=blk);d.line(cr+[cr[0]],fill=hi,width=9)
    # horns
    for s in(-1,1):
        h=[(C+s*110,C-60),(C+s*200,C-120),(C+s*240,C-230),(C+s*190,C-150),(C+s*110,C-110)]
        d.polygon(h,fill=blk);d.line(h+[h[0]],fill=red,width=8)
    glow=im.filter(ImageFilter.GaussianBlur(10))
    out=Image.alpha_composite(glow,im)
    return out.resize((512,512),Image.LANCZOS)
root=sys.argv[1]
a=art();a.save(root+"/textures/vfx/cross_reverie/abyssal_throne.png")
ic=Image.new("RGBA",(512,512),(30,0,8,255));ic.alpha_composite(a)
ic.resize((32,32),Image.LANCZOS).save(root+"/textures/skill/demon_lord_from_another_world.png")
