import subprocess, re, time, base64, sys, datetime, xml.etree.ElementTree as ET
PK='com.davi.meutreino'; falhas=[]
def adb(*a, b=False):
    r=subprocess.run(['adb',*a],capture_output=True); return r.stdout if b else (r.stdout+r.stderr).decode(errors='replace')
def sh(c): return adb('shell',c)
def nos():
    for _ in range(6):
        sh('uiautomator dump /sdcard/u.xml'); x=adb('exec-out','cat','/sdcard/u.xml')
        try: return list(ET.fromstring(x[x.index('<?xml'):]).iter('node'))
        except Exception: time.sleep(1)
    return []
def acha(t, exato=True, scroll=False):
    for i in range(9 if scroll else 4):
        for n in nos():
            for v in (n.get('text',''),n.get('content-desc','')):
                if v==t or (not exato and t in v): return n
        if scroll: sh('input swipe 540 1600 540 900 300')
        time.sleep(1)
def centro(n):
    a=list(map(int,re.findall(r'\d+',n.get('bounds')))); return (a[0]+a[2])//2,(a[1]+a[3])//2
def toca(t, **k):
    n=acha(t,**k)
    if n is None: falhas.append('nao achei '+t); print('FALHA nao achei',t); foto('falha-'+str(len(falhas))); return False
    sh('input tap %d %d'%centro(n)); time.sleep(1.5); return True
def confere(nome, ok):
    print('OK   ' if ok else 'FALHA', nome, flush=True)
    if not ok: falhas.append(nome); foto('falha-'+str(len(falhas)))
def foto(n):
    p=adb('exec-out','screencap','-p',b=True); s=base64.b64encode(p).decode()
    for i in range(0,len(s),4000): print('IMG',n+'.png',s[i:i+4000])
def abre(): sh(f'am start -W -n {PK}/.MainActivity'); time.sleep(3)
print(adb('install','antigo.apk')); abre()
print(adb('install','-r','app/build/outputs/apk/debug/app-debug.apk')); time.sleep(4); abre()
print('escala',sh('settings get global animator_duration_scale'))
def grava(n,acao,seg=5):
    p=subprocess.Popen(['adb','shell',f'screenrecord --time-limit {seg} --bit-rate 3000000 --size 540x1200 /sdcard/{n}.mp4']); time.sleep(1.2); acao(); p.wait(); time.sleep(1)
    adb('pull',f'/sdcard/{n}.mp4',n+'.mp4'); s=base64.b64encode(open(n+'.mp4','rb').read()).decode()
    for i in range(0,len(s),4000): print('IMG',n+'.mp4',s[i:i+4000])
n=acha('08:30 · Café da manhã',scroll=True); n=acha('13:00 · Depois do almoço',scroll=True); x,y=centro(n)
grava('bloco',lambda: sh('input tap 980 %d'%y))
toca('Treino'); toca('Iniciar treino'); toca('Agachamento no hack'); toca('Fácil'); toca('Salvar')
toca('Finalizar treino'); n=acha('Pular e finalizar'); c=centro(n)
grava('treino',lambda: sh('input tap %d %d'%c),7)
confere('festa do treino', acha('Treino feito!') is not None); toca('Continuar'); toca('Hoje'); time.sleep(1)
# completa o dia pela tela: marca cada bloco pendente
for _ in range(5): sh('input swipe 540 900 540 2000 200')
def pendentes():
    return [n for n in nos() if n.get('checkable')=='true' and n.get('checked')=='false' and centro(n)[0]>900 and centro(n)[1]<2200]
ult=None
for _ in range(40):
    p=pendentes()
    if p: sh('input tap %d %d'%centro(p[0])); time.sleep(.5)
    else: sh('input swipe 540 1700 540 900 300'); time.sleep(.6)
    if any('Dia 100%!'==n.get('text') for n in nos()): break
confere('dia 100%', acha('Dia 100%!') is not None); foto('dia100')
toca('Continuar'); toca('Dieta'); 
for _ in range(11): toca('+500 ml')  if acha('3,00 de 3,00 L') is None else None
foto('agua')
cr=adb('logcat','-d','-b','crash'); confere('sem travamentos', PK not in cr); print(cr[-3000:] if PK in cr else '')
print('RESUMO falhas:',falhas); sys.exit(1 if falhas else 0)
