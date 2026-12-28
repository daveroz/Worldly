"""Worldly's picture behind the top of every page (StageView, and the converter's head): the lines of the hours, running
out from the pole over the edge of night. The same picture every time it is run.

    python3 tools/ground.py        writes app/src/main/res/drawable-nodpi/ground.webp (needs numpy and Pillow)
"""
import os

import numpy as np
from PIL import Image
W,H=1080,1500
def h(c): return (np.array([int(c[i:i+2],16) for i in (1,3,5)],float)/255)**2.2
# its page, the dark of the light, the light (the accent), its warm edge and crest, and the far side
COLOURS=('#03100F','#1D2F2F','#476767','#6F846D','#C8B499','#0B1720')
y,x=np.mgrid[0:H,0:W].astype(float); u=(x+.5)/W; v=y/W
rng=np.random.default_rng(5)
def ease(q,a,b):
    k=np.clip((q-a)/(b-a),0,1); return k*k*(3-2*k)
def make(out):
    base,deep,mid,warm,hot,far=[h(c) for c in COLOURS]
    # a globe leaning toward us, its pole up right over the page; the hours are its meridians
    px,py=1.02,-.16
    dx,dy=u-px,v-py; r=np.hypot(dx,dy); th=np.arctan2(dy,-dx)            # 0 to the left, up to pi/2 straight down
    bend=th+.34*r+.05*r*r                                                 # each meridian curves as it runs down the globe
    a=np.ones((H,W,3))*base
    mix=lambda a,c,k: a+(c-a)*np.clip(k,0,1)[...,None]
    a=mix(a,far,ease(v,.2,1.1)*.8)
    # the edge of night: one soft band of day between two meridians, brightest at the pole
    t=bend-1.02; fade=np.exp(-(r/1.0)**2)
    band=np.where(t<0,np.exp(-(t/.17)**2),np.exp(-(t/.52)**1.6))
    a=mix(a,deep,np.exp(-(t/.75)**2)*.9*np.exp(-(r/1.7)**2)); a=mix(a,mid,band*(.35+.65*fade)*.85)
    a=mix(a,warm,np.exp(-((t+.02)/.13)**2)*np.exp(-(r/.75)**2)*.8); a=mix(a,hot,np.exp(-((t+.05)/.05)**2)*np.exp(-(r/.5)**2)*.55)
    a=mix(a,far,ease(t,.45,.95)*.5)
    k=bend/(np.pi/2)*46
    gy,gx=np.gradient(k); d=np.abs(k-np.round(k))/np.maximum(np.hypot(gx,gy),1e-4); b=np.mod(np.round(k),5)==0
    ln=np.clip(np.where(b,1.9,.95)/2+.5-d,0,1)*np.where(b,.17,.075)*(.45+.55*np.exp(-(r/.9)**2))*ease(r,.1,.28)
    a=mix(a,h('#E9E0D0'),ln)
    a=np.clip(a,0,1)**(1/2.2)+rng.normal(size=(H,W))[...,None]*.004
    Image.fromarray((np.clip(a,0,1)*255).astype('uint8')).save(out,quality=88)
if __name__=='__main__':
    make(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),'app/src/main/res/drawable-nodpi/ground.webp'))
