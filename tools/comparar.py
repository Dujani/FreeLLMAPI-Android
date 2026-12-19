#!/usr/bin/env python3
"""Comparación píxel por píxel captura ADB vs referencia (NON_STRICT: reescala)."""
import glob, json, math, os, sys
from PIL import Image
import numpy as np
refdir, capdir, out = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(out, exist_ok=True); res={}
def ssim(a,b):
    def st(x):
        h,w=x.shape; x=x[:h//8*8,:w//8*8].reshape(h//8,8,w//8,8); return x.mean((1,3)),x.var((1,3))
    ma,va=st(a); mb,vb=st(b); h,w=a.shape
    A=a[:h//8*8,:w//8*8].reshape(h//8,8,w//8,8); B=b[:h//8*8,:w//8*8].reshape(h//8,8,w//8,8)
    cov=((A-ma[:,None,:,None])*(B-mb[:,None,:,None])).mean((1,3)); C1=(.01*255)**2; C2=(.03*255)**2
    return float((((2*ma*mb+C1)*(2*cov+C2))/((ma**2+mb**2+C1)*(va+vb+C2))).mean())
for cap in sorted(glob.glob(capdir+'/*.png')):
    name=os.path.splitext(os.path.basename(cap))[0]
    refs=glob.glob(refdir+'/'+name+'*.webp')
    if not refs: continue
    r=Image.open(refs[0]).convert('RGB'); c=Image.open(cap).convert('RGB').resize(r.size)
    ra=np.asarray(r).astype(float); ca=np.asarray(c).astype(float); dif=np.abs(ra-ca)
    mse=float((dif**2).mean())
    lab=lambda a: np.stack([a.mean(2),a[:,:,0]-a[:,:,1],a[:,:,2]-a[:,:,1]],2)
    de=float(np.sqrt(((lab(ra)-lab(ca))**2).sum(2)).mean())
    res[name]={'deltae76':round(de,2),'ssim':round(float(np.mean([ssim(ra[:,:,i],ca[:,:,i]) for i in range(3)])),4),
      'psnr':round(10*math.log10(255**2/mse),2) if mse else 99,'mae':round(float(dif.mean()),2),'rmse':round(math.sqrt(mse),2),
      'pixeles_distintos_pct':round(float((dif.max(2)>16).mean()*100),2),'strict':False}
    mag=np.clip(dif.max(2)/255,0,1); heat=np.zeros((*mag.shape,3),dtype=np.uint8)
    heat[:,:,0]=(mag*255).astype(np.uint8); heat[:,:,1]=(np.clip(mag*2-.5,0,1)*255).astype(np.uint8)
    Image.fromarray(heat).save(os.path.join(out,name+'-diferencia.png'))
json.dump(res,open(os.path.join(out,'metricas-adb.json'),'w'),indent=1)
print(json.dumps(res,indent=1))
