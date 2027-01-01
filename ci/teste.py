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
toca('Treino'); foto('1-antes')
toca('Agachamento no hack'); confere('fora do treino so edita', acha('toque em Iniciar treino',exato=False) is not None); foto('2-edita'); toca('Cancelar')
toca('Upper A'); toca('Iniciar treino'); confere('treino iniciado', acha('0 de 8 exercícios') is not None); foto('3-iniciado')
toca('Supino reto com barra'); foto('4-registro')
toca('Salvar'); confere('sem dificuldade nao salva', acha('Como foi? Escolha para poder salvar') is not None)
toca('Fácil'); toca('Salvar'); confere('com dificuldade salva', acha('1 de 8 exercícios') is not None); foto('5-feito')
toca('Hoje'); n=acha('Em andamento · toque para voltar',scroll=True); confere('hoje mostra em andamento', n is not None); 
sh('am force-stop '+PK); abre(); toca('Treino'); confere('sessao continua ao reabrir', acha('1 de 8 exercícios') is not None)
toca('Finalizar treino'); confere('avisa o que falta', acha('Faltam 7 exercícios') is not None); foto('6-faltam')
toca('Pular e finalizar'); confere('resumo', acha('Treino finalizado') is not None); foto('7-resumo'); toca('Fechar')
confere('feito hoje', acha('Feito hoje') is not None)
toca('Corpo'); time.sleep(3); foto('8-corpo'); toca('Costas'); time.sleep(2); foto('9-costas')
sh('input swipe 300 700 700 700 400'); time.sleep(1); foto('a-girado')
toca('Dieta'); toca('Corpo'); time.sleep(2); foto('b-corpo-volta'); sh('input keyevent KEYCODE_HOME'); time.sleep(2); abre(); foto('c-segundo-plano')
sh('cmd uimode night yes'); time.sleep(3); toca('Corpo'); time.sleep(2); foto('d-escuro')
cr=adb('logcat','-d','-b','crash'); confere('sem travamentos', PK not in cr); print(cr[-3000:] if PK in cr else '')
print('RESUMO falhas:',falhas); sys.exit(1 if falhas else 0)
