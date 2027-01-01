from base import *
import scipy.sparse as sp, scipy.sparse.csgraph as cg
PES=[('caucasian-male-young',.5),('african-male-young',.5),('universal-male-young-maxmuscle-averageweight',1),('proportions/male-young-maxmuscle-averageweight-idealproportions',1)]
V0,F0=carrega(PES)
J={};g=None
for l in open(D+'3dobjs/base.obj'):
    if l.startswith('g '): g=l.split()[1]
    elif l.startswith('f ') and g.startswith('joint-'): J.setdefault(g[6:],set()).update(int(x.split('/')[0])-1 for x in l.split()[1:])
J={k:V0[list(v)].mean(0) for k,v in J.items()}
V,F=compacta(V0,F0)
def catmull(V,F):
    F=[list(f) if len(f)==4 else list(f) for f in F]; n=len(V)
    fp=np.array([V[f].mean(0) for f in F]); E={}
    for i,f in enumerate(F):
        for a,b in zip(f,f[1:]+f[:1]): E.setdefault((min(a,b),max(a,b)),[]).append(i)
    ek={e:i for i,e in enumerate(E)}; ep=[];bd={}
    for (a,b),fs in E.items():
        if len(fs)==2: ep.append((V[a]+V[b]+fp[fs[0]]+fp[fs[1]])/4)
        else: ep.append((V[a]+V[b])/2); bd.setdefault(a,[]).append(b); bd.setdefault(b,[]).append(a)
    Q=np.zeros_like(V);R=np.zeros_like(V);c=np.zeros(n);m=np.zeros(n)
    for i,f in enumerate(F):
        for a in f: Q[a]+=fp[i]; c[a]+=1
    for a,b in E:
        mid=(V[a]+V[b])/2; R[a]+=mid;R[b]+=mid;m[a]+=1;m[b]+=1
    c_=c[:,None]; nv=(Q/c_+2*R/m[:,None]+(c_-3)*V)/c_
    for a,bs in bd.items(): nv[a]=V[a]*.75+V[bs].sum(0)/len(bs)*.25
    G=[]
    for i,f in enumerate(F):
        k=len(f)
        for j in range(k):
            a,b,p=f[j],f[(j+1)%k],f[j-1]
            G.append([a,n+len(ep)+i and n+ek[(min(a,b),max(a,b))],n+len(ep)+i,n+ek[(min(a,p),max(a,p))]])
    return np.vstack([nv,np.array(ep),fp]),G
V,F=catmull(V,F); T=tri(F); N=normais(V,T)
x=np.abs(V[:,0]); y=V[:,1]; z=V[:,2]; nz=N[:,2]; nx=N[:,0]*np.sign(V[:,0])
S=np.c_[x,y,z]
def osso(a,b):
    A=J[a].copy();B=J[b].copy();A[0]=abs(A[0]);B[0]=abs(B[0]); d=B-A;L=np.linalg.norm(d);d/=L
    t=(S-A)@d; r=S-A-t[:,None]*d; f=np.array([0,0,1.])-d[2]*d; f/=np.linalg.norm(f); o=np.cross(f,d); o*=np.sign(o[0]) or 1
    return t/L, r@f, r@o, np.linalg.norm(r,axis=1)
ta,fa,oa,ra=osso('l-shoulder','l-elbow'); te,_,_,re_=osso('l-elbow','l-hand')
tc,fc,oc,rc=osso('l-upper-leg','l-knee'); tp,fp_,op,rp=osso('l-knee','l-ankle')
G={'Nenhum':0,'Peito':1,'Costas':2,'Ombros':3,'Bíceps':4,'Tríceps':5,'Quadríceps':6,'Posterior':7,'Glúteos':8,'Panturrilha':9,'Abdômen':10,'Short':11}
M=np.zeros(len(V),int); grupo={0:0}; prox=[1]
def pinta(nome,mask,so_vazio=True):
    i=prox[0];prox[0]+=1;grupo[i]=G[nome]; M[mask&((M==0)|(not so_vazio))]=i
if __name__=='__main__':
    for k in ['l-shoulder','l-elbow','l-hand','l-upper-leg','l-knee','l-ankle','neck','pelvis','l-clavicle','l-scapula']: print(k,J.get(k))
    print(len(V),len(T))
