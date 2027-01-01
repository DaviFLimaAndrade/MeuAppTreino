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
foto('0-hoje')
toca('05:50 · Ao acordar'); n=acha('12:30 · Almoço',scroll=True)
sh('input swipe 540 900 540 1900 300'); time.sleep(1)
# bloco inteiro pela caixa do cabecalho "Depois do almoço"
n=acha('Escovar os dentes',scroll=True)
n=acha('13:00 · Depois do almoço',scroll=True)
if n is not None:
    x,y=centro(n); sh('input tap 980 %d'%y); time.sleep(.7); foto('1-festa-bloco'); confere('festa pequena', acha('Depois do almoço: completo!') is not None)
toca('Treino'); time.sleep(1); foto('2-fotos')
toca('Ver execução de Leg press'); time.sleep(.4); foto('3-foto-a'); time.sleep(1.0); foto('3-foto-b'); confere('foto grande', acha('Ilustração de referência',exato=False) is not None); toca('Fechar')
toca('Iniciar treino'); toca('Agachamento no hack'); toca('Fácil'); toca('Salvar')
toca('Finalizar treino'); 
n=acha('Pular e finalizar'); sh('input tap %d %d'%centro(n)); time.sleep(.9); foto('4-festa-treino'); time.sleep(.8); foto('5-festa-treino2')
confere('festa do treino', acha('Treino feito!') is not None); toca('Continuar'); confere('feito hoje', acha('Feito hoje') is not None)
toca('Corpo'); time.sleep(2); foto('6-homem'); toca('Mulher'); time.sleep(2); foto('7-mulher'); toca('Costas'); time.sleep(2); foto('8-mulher-costas')
sh('input swipe 300 700 560 700 400'); time.sleep(1); foto('9-mulher-girada')
sh('am force-stop '+PK); abre(); toca('Corpo'); time.sleep(2); foto('a-mulher-salva'); toca('Homem'); time.sleep(2); foto('b-homem')
cr=adb('logcat','-d','-b','crash'); confere('sem travamentos', PK not in cr); print(cr[-3000:] if PK in cr else '')
print('RESUMO falhas:',falhas); sys.exit(1 if falhas else 0)
