# Runs in GitHub Actions after "npx cap add android".
import base64, json, os, re, shutil
from PIL import Image, ImageDraw

app = 'android/app'
APPID = os.environ.get('LIDO_APP_ID', 'com.walidadel.lidostore2')
pkgdir = app + '/src/main/java/' + APPID.replace('.', '/')
cfg = json.load(open('admob.json'))
cfg = cfg['live'] if cfg.get('mode') == 'live' else cfg['test']

# native plugin + MainActivity + file provider paths
os.makedirs(pkgdir, exist_ok=True)
for f in os.listdir(pkgdir):
    if f.endswith('.java'):
        os.remove(os.path.join(pkgdir, f))
shutil.copy('native/LidoStorePlugin.java', pkgdir + '/LidoStorePlugin.java')
shutil.copy('native/MainActivity.java', pkgdir + '/MainActivity.java')
shutil.copy('native/UpdateWorker.java', pkgdir + '/UpdateWorker.java')
for _f in ('LidoStorePlugin', 'MainActivity', 'UpdateWorker'):
    _p = pkgdir + '/' + _f + '.java'
    _t = open(_p, encoding='utf-8').read().replace('package com.walidadel.lidostore;', 'package ' + APPID + ';')
    open(_p, 'w', encoding='utf-8').write(_t)
shutil.copy('google-services.json', app + '/google-services.json')
vp = 'android/variables.gradle'
v = open(vp).read()
if 'rgcfaIncludeGoogle' not in v:
    v = v.replace('ext {', 'ext {\n    rgcfaIncludeGoogle = true', 1)
    open(vp, 'w').write(v)
os.makedirs(app + '/src/main/res/xml', exist_ok=True)
shutil.copy('native/file_paths.xml', app + '/src/main/res/xml/lido_file_paths.xml')

# manifest
mp = app + '/src/main/AndroidManifest.xml'
m = open(mp, encoding='utf-8').read()
perms = ['com.google.android.gms.permission.AD_ID', 'android.permission.INTERNET', 'android.permission.POST_NOTIFICATIONS']
for p in perms:
    if p not in m:
        m = m.replace('</manifest>', '    <uses-permission android:name="%s" />\n</manifest>' % p)
# only the store's own apps may be queried (no QUERY_ALL_PACKAGES)
if '<queries>' not in m:
    pk = ''.join('<package android:name="%s"/>' % p for p in ['com.walidadel.neonpharaoh', 'com.walidadel.ropeuntangle', 'com.walidadel.pharaohroll', 'com.walidadel.salati', 'com.walidadel.kahraba'])
    m = m.replace('</manifest>', '    <queries>' + pk + '</queries>\n</manifest>')
add = '''<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" android:value="%s"/>
    </application>''' % cfg['appId']
if 'com.google.android.gms.ads.APPLICATION_ID' not in m:
    m = m.replace('</application>', add, 1)
open(mp, 'w', encoding='utf-8').write(m)

# icon (pre-rendered, Cairo font)
im = Image.open('icon.png').convert('RGBA')
res = app + '/src/main/res'
shutil.rmtree(res + '/mipmap-anydpi-v26', ignore_errors=True)
for dn, p in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)]:
    pdir = '%s/mipmap-%s' % (res, dn)
    os.makedirs(pdir, exist_ok=True)
    r = im.resize((p, p), Image.LANCZOS)
    for n in ('ic_launcher.png', 'ic_launcher_round.png', 'ic_launcher_foreground.png'):
        r.save(pdir + '/' + n)

# signing (key lives in GitHub Secrets only)
b64 = os.environ.get('LIDO_KEYSTORE_B64', '').strip()
if not b64 or not os.environ.get('LIDO_KEY_PASS'):
    raise SystemExit('MISSING SECRETS: LIDO_KEYSTORE_B64 and LIDO_KEY_PASS')
open(app + '/lido.keystore', 'wb').write(base64.b64decode(b64))
gp = app + '/build.gradle'
g = open(gp, encoding='utf-8').read()
if 'lidoSign' not in g:
    g += '''

android {
    signingConfigs {
        lidoSign {
            storeFile file('lido.keystore')
            storePassword System.getenv('LIDO_KEY_PASS')
            keyAlias 'lido'
            keyPassword System.getenv('LIDO_KEY_PASS')
            enableV1Signing true
            enableV2Signing true
            enableV3Signing true
        }
    }
    buildTypes {
        release { signingConfig signingConfigs.lidoSign }
    }
}
'''
if 'androidx.work:work-runtime' not in g:
    g += "\n\ndependencies {\n    implementation 'androidx.work:work-runtime:2.9.1'\n    implementation 'com.google.guava:guava:31.1-android'\n}\n"
vc = os.environ.get('GITHUB_RUN_NUMBER', '1')
g = re.sub(r'versionCode \d+', 'versionCode ' + vc, g)
g = re.sub(r'versionName "[^"]*"', 'versionName "1.0.' + vc + '"', g)
open(gp, 'w', encoding='utf-8').write(g)
print('patched, build', vc)
