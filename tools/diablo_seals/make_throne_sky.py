"""Dithered blood-red gradient for the Abyssal Throne dome. Usage: make_throne_sky.py OUT_PNG"""
import sys
import numpy as np
from PIL import Image
W,H=512,512
rng=np.random.default_rng(7)
v=np.linspace(0,1,H)[:,None]  # 0 top of dome, 1 horizon
u=np.linspace(0,2*np.pi,W,endpoint=False)[None,:]
t=np.sqrt(1-v)
# tileable wisps
w=np.zeros((H,W))
for k,(fu,fv,amp) in enumerate([(3,2,.5),(7,5,.3),(13,9,.2),(23,17,.1)]):
    ph=rng.uniform(0,6.28,2)
    w+=amp*np.sin(fu*u+ph[0]+1.5*np.sin(fv*v*6.28+ph[1]))*np.cos(fv*v*3.14+ph[1])
w*=(1-np.abs(v-.6))
lo=np.array([150,8,26.]);hi=np.array([22,0,8.])
img=lo+(hi-lo)*t[...,None]
img=img*(1+.18*w[...,None])
img=img+rng.uniform(-1.6,1.6,img.shape)
out=np.clip(np.round(img),0,255).astype(np.uint8)
a=np.full((H,W,1),255,np.uint8)
Image.fromarray(np.concatenate([out,a],2),"RGBA").save(sys.argv[1])
