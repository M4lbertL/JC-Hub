#!/usr/bin/env python3
"""Build the two native plugins directly using pinned local SDK and library artifacts."""
import argparse, os, re, shutil, subprocess, tempfile
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import xml.etree.ElementTree as ET

ap=argparse.ArgumentParser()
for name in ('sdk','gradle','deps','out'):ap.add_argument('--'+name,required=True,type=Path)
args=ap.parse_args()
root=Path(__file__).resolve().parents[1]
sdk=args.sdk.resolve(); lib=args.gradle.resolve()/'lib'; deps=args.deps.resolve()
out=args.out.resolve();out.mkdir(parents=True,exist_ok=True)
bt=sdk/'build-tools/36.0.0'; android=sdk/'platforms/android-36/android.jar'
stdlib=lib/'kotlin-stdlib-2.0.21.jar'; key=root/'signing/preview-debug.keystore'
assert key.is_file(),'Restore original private key first'
def run(*xs):subprocess.run([str(x) for x in xs],check=True)
def jar_dir(p,dst):
 with ZipFile(dst,'w',ZIP_DEFLATED) as z:
  for f in sorted(p.rglob('*')):
   if f.is_file():z.write(f,f.relative_to(p))
def build(kind,w):
 auth=kind=='auth'; module='authenticator' if auth else 'pdf'
 p=root/'tools'/module/'src/main'; d=deps/kind
 pkg='com.jc.tools.'+module
 for n in ('aar','classes','dex','rjava'):(w/n).mkdir(parents=True)
 with ZipFile(d/('zxing.aar' if auth else 'pdfbox.aar')) as z:z.extractall(w/'aar')
 ET.register_namespace('android','http://schemas.android.com/apk/res/android')
 m=ET.parse(p/'AndroidManifest.xml');m.getroot().set('package',pkg)
 for node in list(m.getroot().find('application')):
  if node.get('{http://schemas.android.com/tools}node')=='remove':m.getroot().find('application').remove(node)
 m.write(w/'manifest.xml',encoding='unicode')
 run(bt/'aapt2','compile','--dir',p/'res','-o',w/'app.zip')
 link=[bt/'aapt2','link','-o',w/'base.apk','-I',android,'--manifest',w/'manifest.xml','--min-sdk-version','28','--target-sdk-version','36','--version-code','2','--version-name','0.1.1-plugin']
 aar=w/'aar/classes.jar'
 if auth:
  run(bt/'aapt2','compile','--dir',w/'aar/res','-o',w/'scanner.zip')
  run(*link,'--auto-add-overlay','--java',w/'rjava','--extra-packages','com.google.zxing.client.android','-R',w/'scanner.zip','-R',w/'app.zip')
  run('java','--module','jdk.compiler/com.sun.tools.javac.Main','-d',w/'classes',*(w/'rjava').rglob('R.java'))
  unused=('com/google/zxing/integration/android/IntentIntegrator','com/journeyapps/barcodescanner/CaptureActivity','com/journeyapps/barcodescanner/CaptureManager','com/journeyapps/barcodescanner/ScanContract','com/journeyapps/barcodescanner/ScanOptions')
  embedded=w/'embedded.jar'
  with ZipFile(aar) as z,ZipFile(embedded,'w',ZIP_DEFLATED) as dest:
   for n in z.namelist():
    if not n.startswith(unused):dest.writestr(n,z.read(n))
  jars=[embedded,stdlib,d/'core.jar']
  compilejars=[aar,stdlib,d/'core.jar']
 else:
  run(*link,'-A',w/'aar/assets',w/'app.zip')
  jars=[aar,stdlib,*sorted(d.glob('*.jar'))];compilejars=jars
 cp=os.pathsep.join(map(str,[android,*compilejars]))
 run('java','-Xmx1g','-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','17','-classpath',cp,'-d',w/'classes',*(p/'java').rglob('*.kt'))
 jar_dir(w/'classes',w/'app.jar')
 run(bt/'d8','--min-api','28','--lib',android,'--output',w/'dex',w/'app.jar',*jars)
 shutil.copyfile(w/'base.apk',w/'unsigned.apk')
 with ZipFile(w/'unsigned.apk','a',ZIP_DEFLATED,compresslevel=6) as dest:
  seen=set(dest.namelist())
  for f in sorted((w/'dex').glob('classes*.dex')):dest.write(f,f.name)
  for j in jars:
   with ZipFile(j) as z:
    for n in z.namelist():
     if n.endswith(('/','.class')) or n.startswith('META-INF/versions/') or n.upper().endswith(('.SF','.RSA','.DSA','.EC')) or n=='META-INF/MANIFEST.MF':continue
     target='META-INF/licenses/'+j.stem+'/'+n.split('/')[-1] if n.upper().split('/')[-1].startswith(('LICENSE','NOTICE','COPYRIGHT')) else n
     if target not in seen:dest.writestr(target,z.read(n));seen.add(target)
 final=out/('JCAuthenticator-0.1.1-Plugin.apk' if auth else 'JCPDF-0.1.1-Plugin.apk')
 run(bt/'zipalign','-f','-P','16','4',w/'unsigned.apk',w/'aligned.apk')
 run(bt/'apksigner','sign','--ks',key,'--ks-key-alias','androiddebugkey','--ks-pass','pass:YOUR_PASSWORD','--key-pass','pass:YOUR_PASSWORD','--out',final,w/'aligned.apk')
 run(bt/'apksigner','verify','--verbose','--print-certs',final)
 run(bt/'zipalign','-c','-P','16','4',final)
with tempfile.TemporaryDirectory(prefix='jc-plugin-build-') as tmp:
 for kind in ('pdf','auth'):build(kind,Path(tmp)/kind)
