from musculos import *
import matplotlib.pyplot as plt, sys
braco=(x>1.95)&(ta>-.35)&(oa>-.72)&(te<.06)&(y>3.6)
ante=(te>=.06)&(x>3)
perna=(tc>.05)&(y<1.45)&~ante
# ombro: capuz que termina em ponta no meio do braço
lim=.50-.42*np.abs(fa/np.maximum(ra,.01))**1.3
delt=(x>1.78)&(y>5.0)&(ta<lim)&(oa>-.30)&(y<7.1)&~((ta<-.28)&(oa<.3))
ang=np.degrees(np.arctan2(fa,np.maximum(oa,.02)))
pinta('Ombros',delt&(ang>28)); pinta('Ombros',delt&(ang<-28)); pinta('Ombros',delt)
pinta('Bíceps',braco&(ta>.2)&(ta<.93)&(fa>.02))
pinta('Tríceps',braco&(ta>.15)&(ta<.9)&(fa<=.02)&(oa>-.05)); pinta('Tríceps',braco&(ta>.15)&(ta<.9)&(fa<=.02))
# tronco, frente
tr=~braco&~ante&(y>.3)
frente=nz>-.05
pinta('Peito',tr&frente&(x>.05)&(x<2.45)&(y>4.62+.10*(x-1)**2)&(y<6.55-.10*x)&(z>.2))
ab=tr&frente&(z>.3)
ly=[1.35,2.72,3.32,3.9,4.55]
for a,b in zip(ly,ly[1:]): pinta('Abdômen',ab&(x>.045)&(x<.86-.0*y)&(y>a+.04)&(y<b-.04+.0*x)&(y<4.62-.28*x+.1))
pinta('Abdômen',tr&(nz>-.25)&(x>=.90)&(y>1.75+.25*(x-.9))&(y<4.35-.0*x)&(z>-.15))
# costas
cost=tr&(nz<.25)
trap=cost&(y<7.6)&(x<np.where(y>6.1,2.2-(y-6.1)*.75,.12+(y-3.9)*.85))&(y>3.9)&(z<.35)
pinta('Costas',trap&(x>.045))
pinta('Costas',cost&(y>5.35)&(y<6.5)&(x<2.5)&(x>.3)&(nz<0))
pinta('Costas',cost&(y>2.9+.9*np.clip(.8-x,0,1))&(y<=5.35)&(x>.05))
pinta('Costas',cost&(nz<-.2)&(y>1.95)&(y<=3.9)&(x>.045)&(x<.75))
# quadril e pernas
glu=(nz<.12)&(y>.42-.12*(x-.9))&(y<2.35-.25*np.abs(x-.9))&(x>.04)&(x<2.4)&(z<.15)&~ante&~braco
pinta('Glúteos',glu)
pinta('Short',(y>.25)&(y<1.75)&(nz>-.9)&(x<.10+.95*np.clip(y-.25,0,2))&~ante&~braco&(z>-.6))
cx=perna&(tc<1.02); af=np.degrees(np.arctan2(fc,oc))  # 0 = fora, 90 = frente, 180 = dentro
q=cx&(fc>-.12)&(tc<.93)
pinta('Quadríceps',q&(af>62)&(af<118)&(tc<.80)); pinta('Quadríceps',q&(af<=62)&(oc>0)&(tc<.9))
pinta('Quadríceps',q&(af>=118)&(tc>.52)); 
pinta('Posterior',cx&(fc<=-.12)&(tc>.2)&(tc<.97)&(oc>.02)); pinta('Posterior',cx&(fc<=-.12)&(tc>.2)&(tc<.97))
pn=(tp>.02)&(y<-2.8)
pinta('Panturrilha',pn&(fp_<.08)&(tp<.60)&(op>.0)); pinta('Panturrilha',pn&(fp_<.12)&(tp<.64)&(op<=.0))

n=len(V); e=np.vstack([T[:,[0,1]],T[:,[1,2]],T[:,[2,0]]]); A=sp.coo_matrix((np.ones(len(e)),(e[:,0],e[:,1])),(n,n)).tocsr(); A=((A+A.T)>0).astype(float)
gA=np.asarray(A.sum(1)).ravel()
ee=sp.triu(A).tocoo(); L=np.linalg.norm(V[ee.row]-V[ee.col],axis=1); W=sp.coo_matrix((L,(ee.row,ee.col)),(n,n)).tocsr()
# preenche vãos: ponto sem músculo herda o mais próximo
dd,_,src=cg.dijkstra(W,directed=False,indices=np.where(M>0)[0],min_only=True,return_predecessors=True)
alc=np.full(n,.10)
alc[(y>4.2)&(y<6.45)&(x>.3)]=.9      # axila e base do peito
alc[(y>1.0)&(y<3.2)&(x>.8)&~ante]=.9 # cintura e quadril
alc[(nz<0)&(x<.1)&(y>1.9)&(y<7.3)]=.2
alc[(nz>0)&(y>1.2)&(y<5.2)&(x<1.6)]=.9
alc[ante]=.05
ok=(M==0)&(dd<alc)&(src>=0); M[ok]=M[src[ok]]
fora=(y>7.3)|(ante&(x>4.4))|(y<-6.9)
MULHER=len(sys.argv)>1 and sys.argv[1]=='mulher'
if MULHER:  # mesma malha, outro corpo: os músculos vêm do mapa acima
    PF=[('caucasian-female-young',.5),('african-female-young',.5),('universal-female-young-maxmuscle-averageweight',.65),('universal-female-young-averagemuscle-averageweight',.35),('proportions/female-young-maxmuscle-averageweight-idealproportions',1)]
    V,_=catmull(*compacta(*carrega(PF))); N=normais(V,T)
    x=np.abs(V[:,0]);y=V[:,1];z=V[:,2];nz=N[:,2]
    corpo_=~ante&~braco&(y<6.2)
    busto=corpo_&(y>2.9)&(y<4.9)&(z>.25)&(x<2.2)
    B=sp.diags(1/gA)@A
    # alisa o bico: superfície de curvatura mínima num disco, presa na borda
    import scipy.sparse.linalg as sl
    for s_ in (1,-1):
        cand=np.where(busto&(V[:,0]*s_>0))[0]; pico=cand[V[cand,2].argmax()]
        disco=np.linalg.norm(V-V[pico],axis=1)<.62
        I=[];Jx=[];Wt=[]
        for k in range(3):
            i,j,o=T[:,k],T[:,(k+1)%3],T[:,(k+2)%3]; a1=V[i]-V[o];b1=V[j]-V[o]
            ct=np.einsum('ij,ij->i',a1,b1)/np.maximum(np.linalg.norm(np.cross(a1,b1),axis=1),1e-9); ct=np.clip(ct,.05,8)
            I+=[i,j];Jx+=[j,i];Wt+=[ct,ct]
        Cw=sp.coo_matrix((np.concatenate(Wt),(np.concatenate(I),np.concatenate(Jx))),(n,n)).tocsr()
        Lp=Cw-sp.diags(np.asarray(Cw.sum(1)).ravel())
        ar=np.zeros(n); at=np.linalg.norm(np.cross(V[T[:,1]]-V[T[:,0]],V[T[:,2]]-V[T[:,0]]),axis=1)/6
        for k in range(3): np.add.at(ar,T[:,k],at)
        Q=(Lp.T@sp.diags(1/np.maximum(ar,1e-6))@Lp).tocsr(); d_=np.where(disco)[0]; f_=np.where(~disco)[0]
        V[d_]=sl.spsolve(Q[d_][:,d_].tocsc(),-(Q[d_][:,f_]@V[f_]))
    N=normais(V,T); nz=N[:,2]
    G['Cabelo']=12
    def veste(nome,m): i=prox[0];prox[0]+=1;grupo[i]=G[nome];M[m]=i
    decote=4.18+.28*np.clip(x-.2,0,1.2)**1.5
    top=corpo_&(x<2.05)&(((z>-.0)&(y>3.12)&(y<decote))|((z<=.0)&(y>3.12)&(y<3.75+.55*np.clip(1-x,0,1))))
    alca=corpo_&(y>3.9)&(np.abs(x-(1.02-.10*np.clip(y-4.3,0,2)*(z>0)-.55*np.clip(4.9-y,0,1)*(z<=0)))<.21)
    veste('Short',top|alca)
    veste('Cabelo',(y>6.15)&(x<1.2)&(y>np.where(z>.55,7.74-.55*x**2,np.where(z>.1,7.50-2.3*(.55-z),6.55)))&~((x>.62)&(y<7.15)&(z>-.15)))
    L=np.linalg.norm(V[ee.row]-V[ee.col],axis=1); W=sp.coo_matrix((L,(ee.row,ee.col)),(n,n)).tocsr()
# campos suaves por músculo (lados separados) e corte dos triângulos exatamente na fronteira
K0=M.max()+1; Mi=np.where((V[:,0]<0)&(M>0)&np.array([grupo[i]<11 for i in range(K0)])[M],M+K0,M); gi=np.array([grupo[i%K0] for i in range(2*K0)])
U=np.zeros((n,2*K0),np.float32); U[np.arange(n),Mi]=1
for _ in range(7): U=.4*U+.6*(A@U)/gA[:,None]
lab=U.argmax(1); srt=np.partition(U,-2,axis=1); marg=srt[:,-1]-srt[:,-2]
def rampa(d,l): u=np.clip(d/l,0,1); return u*u*(3-2*u)
gr=gi[lab]; musc=(gr>0)&(gr<11)
# relevo: músculo estufado no meio, sulco na borda
bd=ee.row[lab[ee.row]!=lab[ee.col]]; bd=np.unique(np.r_[bd,ee.col[lab[ee.row]!=lab[ee.col]]])
dist=cg.dijkstra(W,directed=False,indices=bd,min_only=True)
h=np.where(musc,np.where(gr==10,.075*rampa(dist,.22)-.03,.10*rampa(dist,.42)-.025),0)*(.6 if MULHER else 1)
h=np.where(gr==11,.035*rampa(dist,.08),h) if MULHER else h
h=np.where(gr==12,.13*rampa(dist,.18),h)
for _ in range(4): h=.4*h+.6*(A@h)/gA
V2=V+N*h[:,None]; N2=normais(V2,T)
# sombra de oclusão pela concavidade + linha fina na borda
conc=np.einsum('ij,ij->i',(A@V2)/gA[:,None]-V2,N2); 
for _ in range(2): conc=.5*conc+.5*(A@conc)/gA
ao=1-np.clip(conc*22,0,.45)
vp,vn,vs,vg,tt=[],[],[],[],[]; cache={}
def ponto(chave,p,nn,s,g):
    k=(chave,g)
    if k not in cache: cache[k]=len(vp); vp.append(p);vn.append(nn/np.linalg.norm(nn));vs.append(s);vg.append(g)
    return cache[k]
def linha(m,f): return 1 if f else 1-.42*(1-rampa(m,.55))
def vert(i,l): return ponto(i,V2[i],N2[i],ao[i]*(linha(marg[i],fora[i]) if gi[lab[i]]==gi[l] or True else 1),gi[l])
def corte(i,j,a,b,l):
    di=U[i,a]-U[i,b]; dj=U[j,a]-U[j,b]; u=np.clip(di/(di-dj),.02,.98) if di!=dj else .5
    if i>j: i,j,u=j,i,1-u
    f=fora[i] and fora[j]
    return ponto((i,j),V2[i]*(1-u)+V2[j]*u,N2[i]*(1-u)+N2[j]*u,(ao[i]*(1-u)+ao[j]*u)*linha(0,f),gi[l])
for t0 in T:
    l=lab[t0]
    if l[0]==l[1]==l[2]: tt.append([vert(i,l[0]) for i in t0]); continue
    if len(set(l))==2:
        k=[i for i in range(3) if (l==l[i]).sum()==1][0]; p,q,r=t0[k],t0[(k+1)%3],t0[(k+2)%3]; a=lab[p];b=lab[q]
        tt.append([vert(p,a),corte(p,q,a,b,a),corte(p,r,a,b,a)])
        c1,c2=corte(p,q,a,b,b),corte(p,r,a,b,b); tt.append([c1,vert(q,b),vert(r,b)]); tt.append([c1,vert(r,b),c2])
    else:
        cen=V2[t0].mean(0);cn=N2[t0].mean(0); key=('c',)+tuple(t0)
        for k in range(3):
            p,q,r=t0[k],t0[(k+1)%3],t0[(k+2)%3]; a=lab[p]; c=ponto(key,cen,cn,.58,gi[a])
            x1=corte(p,q,a,lab[q],a);x2=corte(p,r,a,lab[r],a); tt.append([vert(p,a),x1,c]);tt.append([vert(p,a),c,x2])
vp=np.array(vp);vn=np.array(vn);vs=np.clip(np.array(vs),0,1);vg=np.array(vg);tt=np.array(tt)
if MULHER:  # coque: esfera achatada atrás da cabeça
    cen=np.array([0,7.55,-1.02]); raio=np.array([.52,.50,.46]); k0=len(vp); a_,b_=28,18; pv=[];pn=[];pt=[]
    for i in range(b_+1):
        for j in range(a_):
            th=np.pi*i/b_;ph=2*np.pi*j/a_; d=np.array([np.sin(th)*np.cos(ph),np.cos(th),np.sin(th)*np.sin(ph)]); ond=1+.035*np.sin(5*ph+6*th)
            pv.append(cen+d*raio*ond);pn.append(d/raio/np.linalg.norm(d/raio))
    for i in range(b_):
        for j in range(a_):
            p=i*a_+j;q=i*a_+(j+1)%a_; pt+=[[p,q,p+a_],[q,q+a_,p+a_]]
    pt=np.array(pt); 
    nn=np.cross(np.array(pv)[pt[:,1]]-np.array(pv)[pt[:,0]],np.array(pv)[pt[:,2]]-np.array(pv)[pt[:,0]]); s_=np.einsum('ij,ij->',nn,np.array(pn)[pt[:,0]])
    if s_<0: pt=pt[:,::-1]
    vp=np.vstack([vp,pv]);vn=np.vstack([vn,pn]);vs=np.r_[vs,np.full(len(pv),.95)];vg=np.r_[vg,np.full(len(pv),12)];tt=np.vstack([tt,pt+k0])
np.savez('corpo.npz',vp=vp,vn=vn,vs=vs,vg=vg,tt=tt)
if __name__=='__main__':
    print(len(vp),len(tt))
    P=np.array([[.72,.74,.79],[.85,.3,.3],[.25,.5,.9],[.95,.6,.2],[.3,.75,.4],[.6,.35,.8],[.2,.7,.75],[.85,.45,.65],[.55,.6,.2],[.9,.75,.2],[.7,.5,.35],[.27,.29,.34],[.24,.17,.14]])
    plt.imsave('r.png',np.hstack([render(vp,tt,vn,P[vg]*vs[:,None],a,W=700) for a in (0,50,130,180)]))
    plt.imsave('z.png',np.hstack([render(vp,tt,vn,P[vg]*vs[:,None],a,W=900,ymin=.5,ymax=9 if MULHER else 7.5) for a in (0,180)]))
    import struct
    c=np.array([0,(vp[:,1].max()+vp[:,1].min())/2,0]); q=(vp-c)/10
    b=np.zeros(len(vp),np.dtype([('p','<i2',3),('n','i1',3),('g','u1'),('s','u1'),('x','u1')]))
    b['p']=np.round(q*32767);b['n']=np.round(vn*127);b['g']=vg;b['s']=np.round(vs*255)
    assert b.itemsize==12 and np.abs(q).max()<1
    R='../../app/src/main/res/raw/'; import os; os.makedirs(R,exist_ok=True)
    d=struct.pack('<ii',len(vp),len(tt)*3)+b.tobytes()+tt.astype('<i4').tobytes(); open(R+('corpo_mulher.bin' if MULHER else 'corpo.bin'),'wb').write(d)
    import zlib; print(len(d),len(zlib.compress(d,9)), sorted(set(vg)))
