"""The eye colors a player can choose for a dragon's human form, made from the storm dragon's eyes. Only the iris changes."""
import pathlib
from PIL import Image
D=pathlib.Path(__file__).resolve().parents[2]/'src/main/resources/assets/tensura_hearthwright/textures/entity/dragon_human'
COLORS={'c0':(90,200,235),'c1':(70,130,235),'c2':(80,190,90),'c3':(225,170,50),'c4':(240,110,40),'c5':(215,45,45),'c6':(190,80,230),'c7':(240,130,190),'c8':(140,90,50),'c9':(180,186,196),'c10':(60,60,70)}
for n,(r,g,b) in COLORS.items():
    im=Image.open(D/'eyes_storm.png').convert('RGBA')
    for x in (10,13): im.putpixel((x,13),(r,g,b,255)); im.putpixel((x,12),(r*3//5,g*3//5,b*3//5,255))
    im.save(D/f'eyes_{n}.png')
