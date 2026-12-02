import json,os,re,subprocess,glob,urllib.request,zipfile,sys
cat=json.load(open('www/catalog.json'));ch=False
aapt=sorted(glob.glob(os.environ.get('ANDROID_HOME','/usr/local/lib/android/sdk')+'/build-tools/*/aapt2'))[-1]
for a in cat['apps']:
    p='www/icons/%s.png'%a['id']
    if os.path.exists(p) and a.get('icon'): continue
    urllib.request.urlretrieve(a['apk'],'/tmp/g.apk')
    out=subprocess.run([aapt,'dump','badging','/tmp/g.apk'],capture_output=True,text=True).stdout
    cands=re.findall(r"application-icon-(\d+):'([^']+\.png)'",out)
    cands.sort(key=lambda x:-int(x[0]))
    if not cands:
        m=re.search(r"icon='([^']+\.png)'",out); cands=[(0,m.group(1))] if m else []
    if not cands: print('no png icon for',a['id']);continue
    z=zipfile.ZipFile('/tmp/g.apk');open(p,'wb').write(z.read(cands[0][1]));a['icon']='icons/%s.png'%a['id'];ch=True;print('icon',a['id'],cands[0])
if ch: json.dump(cat,open('www/catalog.json','w'),ensure_ascii=False,indent=1)
