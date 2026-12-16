from pathlib import Path
import subprocess as sp,zipfile,sys,os,shutil,secrets,hashlib
import manifest,patch
def find_sdk():
 for var in ('ANDROID_HOME','ANDROID_SDK_ROOT'):
  if os.environ.get(var):return Path(os.environ[var])
 local=Path('.android-sdk')
 if local.exists():return Path(local.read_text(encoding='utf-8-sig').strip())
 return Path(os.getenv('LOCALAPPDATA',Path.home()/'AppData/Local'))/'Android/Sdk'
sdk=find_sdk()
bt=sdk/'build-tools'/'36.1.0'
android=sdk/'platforms'/'android-36'/'android.jar'
def run(*args):sp.run(list(map(str,args)),check=True)
b=Path('build')
def compile_java():
 dest=b/'classes';dest.mkdir(exist_ok=True)
 src=[Path('src')/a for a in ['Compat.java','Ink.java','Clips.java','SemCscFeature.java','SemFloatingFeature.java','SemSystemProperties.java']]
 if not (b/'classes.dex').exists() or any(p.stat().st_mtime>(b/'classes.dex').stat().st_mtime for p in src):
  run('javac','-encoding','utf8','-source','8','-target','8','-bootclasspath',android,'-d',dest,*src)
  run(bt/'d8.bat','--lib',android,'--min-api','33','--output',b,*dest.rglob('*.class'))
def sign(apk,output):
 work=Path.home()/'.android'/'honeyboard-x80';work.mkdir(parents=True,exist_ok=True)
 ks=work/'local.p12';pw=work/'password'
 if not ks.exists():
  pw.write_text(secrets.token_hex(26))
  run('keytool','-genkeypair','-alias','x80','-keystore',ks,'-storepass:file',pw,'-keyalg','RSA','-keysize','3072','-validity','10000','-dname','CN=Local X80 Keyboard')
 run(bt/'zipalign.exe','-f','4',apk,b/'aligned.apk')
 run(bt/'apksigner.bat','sign','--ks',ks,'--ks-pass','file:'+str(pw),'--v4-signing-enabled','false','--out',output,b/'aligned.apk')
def build():
 if not android.is_file() or not (bt/'apksigner.bat').is_file():
  raise SystemExit('Set ANDROID_HOME to a Windows Android SDK with platform 36 and build-tools 36.1.0.')
 if 'install' in sys.argv and not os.environ.get('ANDROID_SERIAL'):
  raise SystemExit('Set ANDROID_SERIAL to the target X80 before using install.')
 Path('dist').mkdir(exist_ok=True)
 z=zipfile.ZipFile('original/SamsungKeyboard.apk')
 man,names=manifest.patch(z.read('AndroidManifest.xml'))
 patch.patch(names)
 if not Path('tools/Assemble.class').exists():run('javac','-cp','tools/apktool.jar','-d','tools','src/Assemble.java')
 run('java','-cp','tools;tools/apktool.jar','Assemble')
 cp='tools;tools/dexlib2.jar;tools/guava.jar'
 if not Path('tools/Split.class').exists():run('javac','-cp',cp,'-d','tools','src/Split.java')
 run('java','-Xmx3g','-cp',cp,'Split')
 compile_java()
 # Cache the unchanged entries so subsequent rebuilds only write the new dex files.
 base=b/'static.zip'
 if not base.exists() or 'full' in sys.argv:
  icons=zipfile.ZipFile('original/icons.zip')
  assert len(icons.namelist())==78 and icons.testzip() is None
  with zipfile.ZipFile(base,'w',compression=8,compresslevel=2) as w:
   w.write('original/OneUISans-VF.ttf','assets/fonts/OneUISans-VF.ttf')
   lib='libSDKRecognitionText.spensdk.samsung.so'
   w.write('original/'+lib,'lib/arm64-v8a/'+lib)
   for lang,md5 in [('zh_CN','2e948f26c7e6a039f0966d35995c98fa'),('en_US','65a2c85ed0600ccb75aa00b7f59a56b5')]:
    p=Path('original/HWRDB/data/hwr_'+lang+'.dat')
    assert hashlib.md5(p.read_bytes()).hexdigest()==md5
    w.write(p,'assets/hwrdb/'+p.name)
   for e in z.infolist():
    n=e.filename
    if n.endswith('.dex') or n=='AndroidManifest.xml' or (n.startswith('assets/dexopt/') or n.startswith('META-INF/') and n.upper().endswith(('.SF','.RSA','.DSA','.EC','.MF'))) or (n.startswith('lib/') and not n.startswith('lib/arm64-v8a/')):continue
    data=icons.read(n) if n.endswith('.bmp') else z.read(e)
    if n=='resources.arsc':
     def resname(s):return s.encode('utf-16le').ljust(256,b'\0')
     data=data.replace(resname(manifest.old),resname(manifest.pkg))
    w.writestr(n,data,compress_type=e.compress_type)
   for folder in ['sipdb']:
    for p in Path('original',folder).rglob('*'):
     if p.is_file():w.write(p,'assets/prism/'+p.relative_to('original').as_posix())
 apk=b/'unsigned.apk'
 shutil.copyfile(base,apk)
 with zipfile.ZipFile(apk,'a',compression=8,compresslevel=1) as w:
  w.writestr('AndroidManifest.xml',man)
  for n in ['classes.dex','classes2.dex','classes3.dex','classes4.dex']:
   w.write(b/('base-'+n),n)
  w.write(b/'patch.dex','classes5.dex')
  w.write(b/'classes.dex','classes6.dex')
 target=Path('dist/HoneyBoard-X80.apk')
 sign(apk,target)
 print(target,target.stat().st_size,hashlib.sha256(target.read_bytes()).hexdigest())
 if 'install' in sys.argv:
  device=['adb','-s',os.environ['ANDROID_SERIAL']]
  model=sp.check_output(device+['shell','getprop','ro.product.model'],text=True).strip()
  if model!='V2183A':raise SystemExit('Expected vivo X80 (V2183A).')
  run(*device,'install','-r',target)
if __name__=='__main__':build()
