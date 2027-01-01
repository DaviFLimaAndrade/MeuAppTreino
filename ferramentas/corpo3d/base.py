import numpy as np
D=__import__('os').environ.get('MAKEHUMAN','makehuman')+'/makehuman/data/'  # clone de github.com/makehumancommunity/makehuman
def carrega(pesos):
    V=[];F=[];g=None
    for l in open(D+'3dobjs/base.obj'):
        if l.startswith('v '): V.append(list(map(float,l.split()[1:4])))
        elif l.startswith('g '): g=l.split()[1]
        elif l.startswith('f ') and g=='body': F.append([int(x.split('/')[0])-1 for x in l.split()[1:]])
    V=np.array(V)
    for n,w in pesos:
        for l in open(D+'targets/macrodetails/'+n+'.target'):
            if l[0]=='#' or not l.strip(): continue
            i,x,y,z=l.split(); V[int(i)]+=w*np.array([float(x),float(y),float(z)])
    return V,F
def compacta(V,F):
    u=np.unique(np.concatenate([np.array(f) for f in F])); m=-np.ones(len(V),int); m[u]=np.arange(len(u))
    return V[u],[m[np.array(f)] for f in F]
def tri(F): return np.array([t for f in F for t in ([ [f[0],f[1],f[2]],[f[0],f[2],f[3]] ] if len(f)==4 else [f])])
def normais(V,T):
    n=np.cross(V[T[:,1]]-V[T[:,0]],V[T[:,2]]-V[T[:,0]]); N=np.zeros_like(V)
    for k in range(3): np.add.at(N,T[:,k],n)
    return N/np.maximum(np.linalg.norm(N,axis=1,keepdims=True),1e-9)
def render(V,T,N,C,ang,H=900,W=620,ymin=None,ymax=None):
    a=np.radians(ang); R=np.array([[np.cos(a),0,np.sin(a)],[0,1,0],[-np.sin(a),0,np.cos(a)]])
    P=V@R.T; M=N@R.T; y0=V[:,1].min() if ymin is None else ymin; y1=V[:,1].max() if ymax is None else ymax
    s=H*0.96/(y1-y0); X=P[:,0]*s+W/2; Y=H*0.98-(P[:,1]-y0)*s
    img=np.ones((H,W,3))*np.array([.96,.96,.98]); zb=np.full((H,W),-1e9)
    L1=np.array([.35,.5,.8]);L1/=np.linalg.norm(L1);L2=np.array([-.8,.2,.3]);L2/=np.linalg.norm(L2)
    sh=.30+.62*np.clip(M@L1,0,1)+.18*np.clip(M@L2,0,1)
    hv=L1+np.array([0,0,1]);hv/=np.linalg.norm(hv); sp=.18*np.clip(M@hv,0,1)**24
    col=np.clip(C*sh[:,None]+sp[:,None],0,1)
    for t in T:
        x=X[t];y=Y[t];z=P[t,2]
        d=(y[1]-y[2])*(x[0]-x[2])+(x[2]-x[1])*(y[0]-y[2])
        if abs(d)<1e-9: continue
        xa,xb=max(int(x.min()),0),min(int(x.max())+1,W-1); ya,yb=max(int(y.min()),0),min(int(y.max())+1,H-1)
        if xa>xb or ya>yb: continue
        gx,gy=np.meshgrid(np.arange(xa,xb+1),np.arange(ya,yb+1))
        u=((y[1]-y[2])*(gx-x[2])+(x[2]-x[1])*(gy-y[2]))/d; v=((y[2]-y[0])*(gx-x[2])+(x[0]-x[2])*(gy-y[2]))/d; w=1-u-v
        ok=(u>=-1e-4)&(v>=-1e-4)&(w>=-1e-4); zz=u*z[0]+v*z[1]+w*z[2]
        sub=zb[ya:yb+1,xa:xb+1]; ok&=zz>sub; sub[ok]=zz[ok]
        img[ya:yb+1,xa:xb+1][ok]=(u[...,None]*col[t[0]]+v[...,None]*col[t[1]]+w[...,None]*col[t[2]])[ok]
    return (img*255).astype(np.uint8)
