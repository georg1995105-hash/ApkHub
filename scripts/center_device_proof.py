#!/usr/bin/env python3
"""UI acceptance of the exact signed release on disposable Android emulators."""
import json, os, pathlib, re, subprocess, sys, time, xml.etree.ElementTree as ET
PKG='com.apkhub.app'
APK='signed/phantom-center.apk'
DEVICE=sys.argv[1]
OUT=pathlib.Path('center-proof'); OUT.mkdir(exist_ok=True)

def adb(*args, timeout=40):
    return subprocess.check_output(['adb', *args], stderr=subprocess.STDOUT, timeout=timeout).decode(errors='replace')
def shell(*args): return adb('shell', *args)
def screenshot(name):
    (OUT/(name+'.png')).write_bytes(subprocess.check_output(['adb','exec-out','screencap','-p'],timeout=20))
def nodes():
    for _ in range(4):
        try:
            shell('uiautomator','dump','/sdcard/center-window.xml')
            xml=shell('cat','/sdcard/center-window.xml')
            return list(ET.fromstring(xml).iter('node'))
        except (ET.ParseError,subprocess.SubprocessError):time.sleep(1)
    raise RuntimeError('UI dump unavailable')
def label(n):return n.get('text','') or n.get('content-desc','')
def click(n):
    box=list(map(int,re.findall(r'\d+',n.get('bounds',''))));assert len(box)==4 and box[2]>box[0] and box[3]>box[1], n.attrib
    shell('input','tap',str((box[0]+box[2])//2),str((box[1]+box[3])//2));time.sleep(.7)
def find(text, timeout=20, exact=True):
    end=time.monotonic()+timeout
    while time.monotonic()<end:
        for n in nodes():
            l=label(n)
            if (l==text if exact else text in l):return n
        time.sleep(.5)
    raise AssertionError('Missing UI label: '+text+'; visible labels: '+str([label(n) for n in nodes() if label(n)])[:800])
def tap(text,timeout=20,exact=True):click(find(text,timeout,exact))
def swipe(direction):
    raw=shell('wm','size');w,h=map(int,re.findall(r'(\d+)x(\d+)',raw)[-1]);x=int(w*.6)
    a,b=(int(h*.78),int(h*.25)) if direction=='down' else (int(h*.25),int(h*.78))
    shell('input','swipe',str(x),str(a),str(x),str(b),'330');time.sleep(.5)
def reveal(text):
    for _ in range(20):
        for n in nodes():
            if label(n)==text:return n
        swipe('down')
    raise AssertionError('Could not reveal '+text)
def open_app():
    shell('am','force-stop',PKG);shell('am','start','-W','-n',PKG+'/.MainActivity');find('Phantom Center',40)
def settings():tap('Настройки')
def confirm_install(previous=False):
    path='signed/predecessor.apk' if previous else APK
    code=os.environ['PREVIOUS_CODE'] if previous else os.environ['CODE']
    version=os.environ['PREVIOUS_VERSION'] if previous else os.environ['VERSION']
    assert 'Success' in adb('install','-r',path,timeout=90)
    result=shell('dumpsys','package',PKG)
    assert re.search(r'versionCode='+code+r'(?:\s|$)',result) and 'versionName='+version in result

def uid():
    raw=shell('pm','list','packages','-U',PKG)
    match=re.search(r'uid:(\d+)',raw)
    assert match,raw
    return match.group(1)

def open_downloads_file(name):
    # DocumentsUI may start at Recent, or at the existing Downloads directory.
    for _ in range(5):
        ns=nodes()
        matches=[n for n in ns if name==label(n) or name.removesuffix('.json')==label(n)]
        if matches:click(matches[0]);return
        roots=[n for n in ns if label(n) in ('Show roots','Open navigation drawer','Show navigation drawer','Browse files in other apps')]
        if roots:click(roots[0]);tap('Downloads',15);continue
        ds=[n for n in ns if label(n)=='Downloads']
        if ds:click(ds[0]);continue
        time.sleep(1)
    raise AssertionError('Could not open test backup in Android document picker')

def verify_apps():
    tap('Приложения');find('Migration Phantom',30);reveal('Migration Files');screenshot('imported-apps')

try:
    confirm_install(previous=True);old_uid=uid();shell('pm','grant',PKG,'android.permission.POST_NOTIFICATIONS');open_app();screenshot('initial-home')
    if DEVICE=='tv':
        confirm_install();assert uid()==old_uid;open_app()
        find('Android TV',20,False)
        # Android TV must actually move focus via the remote, not touch input.
        for key in ('KEYCODE_DPAD_UP','KEYCODE_DPAD_LEFT','KEYCODE_DPAD_DOWN','KEYCODE_DPAD_DOWN'):
            shell('input','keyevent',key);time.sleep(.4)
        focused=[label(n) for n in nodes() if n.get('focused')=='true'];assert focused,'No D-pad focus'
        # Compose puts focus on an unlabeled clickable parent and text on its child.
        # The previous actual TV XML confirmed Downloads was focused in the rail.
        for _ in range(12):
            ns=nodes()
            labels={label(child) for n in ns if n.get('focused')=='true' for child in n.iter('node') if label(child)}
            print('TV focused labels:',sorted(labels),flush=True)
            if 'Приложения' in labels:break
            key='KEYCODE_DPAD_UP' if labels.intersection({'Загрузки','Настройки'}) else 'KEYCODE_DPAD_DOWN' if 'Главная' in labels else 'KEYCODE_DPAD_LEFT'
            shell('input','keyevent',key);time.sleep(.45)
        else:raise AssertionError('Unable to reach Apps via D-pad')
        shell('input','keyevent','KEYCODE_DPAD_CENTER');find('Каталог GitHub-репозиториев',20,False);screenshot('tv-dpad-apps');confirm_install();open_app()
    else:
        # Old schema (version 1), including legacy settings and a saved OTA URL.
        fixture={'schemaVersion':1,'exportedAtEpochMs':1700000000000,'apps':[{'owner':'georg1995105-hash','repo':'Phantom','displayName':'Migration Phantom','packageName':'xyz.wraithnet.phantom','channel':'STABLE','otaManifestUrl':'https://github.com/georg1995105-hash/Phantom/releases/latest/download/phantom-ota-metadata.json'},{'owner':'georg1995105-hash','repo':'android-file-manager','displayName':'Migration Files','channel':'STABLE'}],'settings':{'themeMode':'GRAPHITE','defaultChannel':'STABLE','checkIntervalHours':12,'wifiOnlyUpdates':True,'selfUpdateRepo':'georg1995105-hash/ApkHub'}}
        f=OUT/'center-migration.json';f.write_text(json.dumps(fixture))
        adb('push',str(f),'/sdcard/Download/center-migration.json');shell('am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/center-migration.json')
        settings();click(reveal('Импорт JSON'));open_downloads_file('center-migration.json');verify_apps()
        # Upgrade the exact published predecessor to the exact candidate APK.
        confirm_install();assert uid()==old_uid;open_app()
        # A freshly imported, unchecked catalog must never claim all apps current.
        find('Проверены не все обновления',30);screenshot('incomplete-status')
        verify_apps();settings();click(reveal('Экспорт JSON'))
        # The Save button is the Android system document confirmation.
        tap('SAVE',20);time.sleep(2)
        # /sdcard is a symlink; find does not descend it by default.
        export='/sdcard/Download/apkhub-backup.json'
        deadline=time.monotonic()+25
        while True:
            try:
                raw=shell('cat',export)
                restored=json.loads(raw)
                break
            except (subprocess.CalledProcessError,json.JSONDecodeError):
                if time.monotonic()>=deadline:
                    print(shell('ls','-la','/sdcard/Download'),flush=True)
                    raise
                time.sleep(1)
        records={x['repo']:x for x in restored['apps']}
        for x in fixture['apps']:
            assert x['repo'] in records and records[x['repo']]['displayName']==x['displayName']
            assert records[x['repo']]['channel']==x['channel']
            if 'otaManifestUrl' in x: assert records[x['repo']]['otaManifestUrl']==x['otaManifestUrl']
        assert restored['settings']['selfUpdateRepo']==fixture['settings']['selfUpdateRepo'] and restored['settings']['themeMode']=='GRAPHITE'
        assert 'githubToken' not in raw; (OUT/'migration-roundtrip.json').write_text(json.dumps(restored,ensure_ascii=False,indent=2));screenshot('after-export')
    print('PASS exact signed APK, '+DEVICE+'; first-install/launch, '+('remote navigation' if DEVICE=='tv' else 'legacy JSON import, real signed upgrade, honest unchecked status and export roundtrip'))
finally:
    try:screenshot('final');(OUT/'window.xml').write_text(shell('cat','/sdcard/center-window.xml'))
    except Exception:pass
