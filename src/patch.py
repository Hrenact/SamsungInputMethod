from pathlib import Path
import re,struct,hashlib,zlib
from manifest import old,pkg
out=Path('build/edit')
out.mkdir(exist_ok=True,parents=True)
bridge='Lport/Bridge;'
compat='Lport/Compat;'
java=Path('src/Compat.java').read_text(encoding='utf8')
external=set(Path('build/ext.txt').read_text(encoding='utf8').splitlines())
stubs={s:set() for s in external if re.match(r'L(android/.*(/Sem|\$Sem)|com/samsung/)',s) and not any(x in s for x in ['/feature/','/SemSystemProperties;','/honeyboard/','/spr/'])}
stubs[bridge]=set()
def default(sig,kind='static'):
 name=sig.split('(')[0]; params,ret=sig.split('(')[1].split(')')
 if name=='getInitialDensity':return 'invoke-static {}, Lport/Compat;->density()I\n    move-result v0\n    return v0'
 if name=='getInitialDisplaySize':return 'invoke-static {p1}, Lport/Compat;->size(Landroid/graphics/Point;)V\n    return-void'
 if ret=='V':return 'return-void'
 if name=='semIsDefaultFontStyle':return 'const/4 v0, 0x1\n    return v0'
 if ret in ['J','D']:return 'const-wide/16 v0, 0x0\n    return-wide v0'
 if ret[0] in 'L[':
  if name in ['getInstance','createInstance','getDesktopModeState','getKnoxInfoForApp','getApplicationRestrictions','semGetHoverPopup','build','getVisibleRect','semGetSemUserInfo','semGetDesktopModeState'] or ret=='Landroid/os/Bundle;':
   return f'new-instance v0, {ret}\n    invoke-direct {{v0}}, {ret}-><init>()V\n    return-object v0'
  if ret=='Ljava/lang/String;':return 'const-string v0, ""\n    return-object v0'
  if name=='semCreateWaveform':return 'invoke-static {p0,p1}, Lport/Compat;->semCreateWaveform(II)Landroid/os/VibrationEffect;\n    move-result-object v0\n    return-object v0'
  if params.startswith(ret) or name.startswith('set') and kind!='static' and ret.endswith('$Builder;'):return 'return-object p0'
  return 'const/4 v0, 0x0\n    return-object v0'
 return 'const/4 v0, 0x0\n    return v0'
def redirect(m):
 kind,rng,regs,owner,name,args,ret=m.groups()
 original=m[0]; sig=name+'('+args+')'+ret
 if owner in stubs:
  stubs[owner].add((kind,sig))
  return original
 if not owner.startswith('Landroid/'):return original
 if owner=='Landroid/os/SemSystemProperties;':return original.replace(owner,compat)
 if not (re.match('sem[A-Z]',name) or owner=='Landroid/os/ServiceManager;' and name=='getService' or name=='sendBroadcastAsUser' or
   owner=='Landroid/content/Context;' and name=='registerReceiver' and args.endswith(('IntentFilter;','Handler;'))):return original
 if kind!='static':
  if name=='semSetMarginsRelative':owner='Landroid/view/ViewGroup$MarginLayoutParams;'
  sig=name+'('+owner+args+')'+ret
 target=bridge
 if (' '+name+'(' in java and not (name=='semCreateWaveform' and args!='II')): target=compat
 if target==bridge:stubs[bridge].add(('static',sig))
 return f'invoke-static{rng or ""} {regs}, {target}->{sig}'
inv=re.compile(r'invoke-(static|virtual|direct|interface|super)(/range)? (\{[^}\n]*\}), (L[^;\s]+;)->([^\s(]+)\(([^)\n]*)\)([^\s]+)')
def rewrite(text,names,c):
 if c in ('Lh60/c;','Lj11/y;'):
  text=text.replace('Landroid/graphics/Typeface;->createFromFile(Ljava/lang/String;)','Lport/Compat;->typeface(Ljava/lang/String;)')
 if c=='Ltl/a;':
  # No HoneyVoice service is installed on OriginOS. Avoid starting the locale downloader.
  text=re.sub(r'(?ms)^\.method public final k\(\)V.*?^\.end method','.method public final k()V\n    .locals 0\n    return-void\n.end method',text)
 if c=='Lag/v0;':
  for method,api in [('h','currentIme'),('i','enabledIme')]:
   text=re.sub(r'(?ms)^\.method public '+method+r'\(\)Ljava/lang/String;.*?^\.end method',f'''.method public {method}()Ljava/lang/String;
    .locals 1
    invoke-static {{}}, Lport/Compat;->{api}()Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method''',text)
 # The offline build declares neither phone, contacts, nor Internet permissions.
 if c=='Lc30/a;':
  text=re.sub(r'invoke-virtual \{[^}]+\}, Landroid/telephony/TelephonyManager;->listen\(Landroid/telephony/PhoneStateListener;I\)V','nop',text)
 if c=='Lg30/l;':
  text=re.sub(r'(?ms)^\.method public final n\(\)Z.*?^\.end method','.method public final n()Z\n    .locals 1\n    const/4 v0, 0x0\n    return v0\n.end method',text)
 if c.endswith('/service/HoneyBoardService;'):
  text=text.replace('.method public onCreate()V\n    .locals 3','.method public onCreate()V\n    .locals 3\n    invoke-static {p0}, Lport/Compat;->attach(Landroid/inputmethodservice/InputMethodService;)V')
 if c.endswith('/clipboard/stub/ClipBoardHandler;'):
  text=text.replace('invoke-virtual {p1}, Lcom/samsung/android/content/clipboard/SemClipboardManager;->isEnabled()Z\n\n    move-result p1','const/4 p1, 0x1')
 if c=='Lxr0/d;':
  text=text.replace(', 0x7dc\n',', 0x3eb\n')
 if c=='La20/a;':
  # Only offer keyboard languages mapped to one of the two embedded databases.
  lang='Lcom/samsung/android/honeyboard/base/languagepack/language/Language;'
  sig='.method public static final b('+lang+')Z'
  assert text.count(sig)==1
  text=re.sub(re.escape(sig)+r'(?s:.*?)\.end method',sig+f'''
    .locals 1
    invoke-static {{p0}}, La20/a;->a({lang})Ljava/lang/String;
    move-result-object v0
    invoke-static {{v0}}, Lport/Ink;->supports(Ljava/lang/String;)Z
    move-result v0
    return v0
.end method''',text)
 if c=='Lw0/a;':
  text=text.replace('Lj11/e;->f(Landroid/content/Context;Landroid/net/Uri;)Z','Lport/Clips;->readable(Landroid/content/Context;Landroid/net/Uri;)Z')
  text=text.replace('Lj11/e;->g(Landroid/content/Context;Landroid/net/Uri;Ljava/io/File;)Z','Lport/Clips;->copyImage(Landroid/content/Context;Landroid/net/Uri;Ljava/io/File;)Z')
 if c in ['Lw0/a;','Lq1/d;']:
  # Image history stays private. Do not share entries with the One UI launcher.
  text=re.sub(r'invoke-static \{[^}]*\}, Lw2/b;->c\(Landroid/content/Context;Landroid/net/Uri;Ljava/lang/String;\)V','nop',text)
 if c=='Lm3/r;':
  anchor='invoke-virtual {v0}, Landroid/app/Dialog;->show()V'
  assert text.count(anchor)==1
  text=text.replace(anchor,'''invoke-static {p0, v0}, Lport/Clips;->confirm(Landroid/view/View;Landroid/app/Dialog;)Z
    move-result v1
    if-nez v1, :shown
    return-void
    :shown''')
 if c=='Lm1/f0;':
  anchor='invoke-interface {p0, v0}, Lzm/c;->l(Ljava/lang/String;)Ljava/util/Set;'
  assert text.count(anchor)==1
  text=text.replace(anchor,'invoke-static {v0}, Lport/Clips;->categories(Ljava/lang/String;)Ljava/util/Set;')
 if c.endswith('/icecone/provider/RichcontentProvider;'):
  # The local provider is not exported. Only this installation's UID and package
  # can access the port's repository. No external Samsung clients are accepted.
  check='Lb11/b;->a(Landroid/content/Context;Ljava/lang/String;)Z'
  assert text.count(check)==6
  text=text.replace(check,'Lport/Clips;->isPrivateCaller(Landroid/content/Context;Ljava/lang/String;)Z')
 if c.endswith('/beehive/viewmodel/BeeHiveViewModel;'):
  anchor='    invoke-direct {p0, v2}, '+c+'->notSupportLongClick(Lcom/samsung/android/honeyboard/beehive/data/BeeItem;)Z'
  assert text.count(anchor)==1
  text=text.replace(anchor,'''
    invoke-virtual {v2}, Lcom/samsung/android/honeyboard/beehive/data/BeeItem;->getBeeId()Ljava/lang/String;
    move-result-object v0
    invoke-static {v0, p1}, Lport/Compat;->editMenu(Ljava/lang/String;Landroid/view/View;)Z
    move-result v0
    if-eqz v0, :normal_action
    return v0
    :normal_action
'''+anchor)
 if c.endswith('/beehive/data/BeeItem;'):
  # Standard Unicode emoji are local. Network permission stays absent from the manifest.
  text=text.replace('.method public isUsingNetwork()Z\n    .locals 0','''.method public isUsingNetwork()Z
    .locals 2
    invoke-virtual {p0}, Lcom/samsung/android/honeyboard/beehive/data/BeeItem;->getBeeId()Ljava/lang/String;
    move-result-object v0
    const-string v1, "expression"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :not_local
    const/4 v0, 0x0
    return v0
    :not_local''')
 if c=='Ltk/d;' or c.endswith(('Dialog;','/BeeHiveViewModel;')):
  text=text.replace(', 0x7dc\n',', 0x3eb\n')
 def literal(m):
  s=m[2]; val=s
  if s in names:val=names[s]
  elif s.startswith('content://'+old):val=s.replace(old,pkg,1)
  elif s.startswith(old+'.permission.'):val=s.replace(old,pkg,1)
  if s=='/prism/sipdb/':return 'invoke-static {}, Lport/Compat;->db()Ljava/lang/String;\n    move-result-object '+m[1]
  return m[0].replace('"'+s+'"','"'+val+'"')
 text=re.sub(r'const-string(?:/jumbo)? ([vp]\d+), "([^"\n]+)"',literal,text)
 text=inv.sub(redirect,text)
 def service(m):
  cls='L'+{'semclipboard':'com/samsung/android/content/clipboard/SemClipboardManager','sem_statusbar':'android/app/SemStatusBarManager','persona':'com/samsung/android/knox/SemPersonaManager','desktopmode':'com/samsung/android/desktopmode/SemDesktopModeManager'}[m[1]]+';'
  return 'new-instance '+m[2]+', '+cls+'\n    invoke-direct {'+m[2]+'}, '+cls+'-><init>()V'
 text=re.sub(r'const-string \w+, "(semclipboard|sem_statusbar|persona|desktopmode)"\s+invoke-virtual \{[^}]+\}, Landroid/content/Context;->getSystemService\(Ljava/lang/String;\)Ljava/lang/Object;\s+move-result-object (\w+)',service,text)
 text=re.sub(r'Landroid/provider/Settings\$(Secure|System|Global);->(getString|getInt|putString|putInt)\(',r'Lport/Compat;->\1\2(',text)
 consts={'SEM_PLATFORM_INT':'0x29a04','SEM_INT':'0xe12','SEM_FIRST_SDK_INT':'0x22','semDesktopModeEnabled':'0x1','semDisplayDeviceType':'0x0','semButtonShapeEnabled':'0x0'}
 text=re.sub(r'(?:sget|iget) (\w+), (?:\w+, )?Landroid/(?:os/Build\$VERSION|content/res/Configuration);->(\w+):I',lambda m:'const '+m[1]+', '+consts[m[2]] if m[2] in consts else m[0],text)
 text=re.sub(r'sget-object (\w+), Landroid/os/UserHandle;->SEM_ALL:Landroid/os/UserHandle;',r'invoke-static {}, Landroid/os/Process;->myUserHandle()Landroid/os/UserHandle;\n    move-result-object \1',text)
 if c.endswith('/HoneyBoardApplication;'):
  line='invoke-super {p0, p1}, Landroid/content/ContextWrapper;->attachBaseContext(Landroid/content/Context;)V'
  text=text.replace(line,line+'\n\n    invoke-static {p1}, Lport/Compat;->init(Landroid/content/Context;)V')
 return text
def stub(c,methods):
 iface=c.endswith(('Listener;','ICoverManager;'))
 parent='Ljava/lang/Object;'
 if '/clipboard/data/' in c and not c.endswith('/SemClipData;'):parent='Lcom/samsung/android/content/clipboard/data/SemClipData;'
 result='.class public '+('interface abstract ' if iface else '')+c+'\n.super '+parent+'\n'
 for ref in Path('build/sem.txt').read_text(encoding='utf8').splitlines():
  if ref.startswith(c+'->') and '(' not in ref:
   result+='.field public '+('static ' if '->TYPE_' in ref else '')+ref.split('->')[1]+'\n'
 if not iface:methods.add(('direct','<init>()V'))
 for kind,sig in sorted(methods):
  if iface:
   result+=f'\n.method public abstract {sig}\n.end method\n'
   continue
  mod='static ' if kind=='static' else ''
  if sig.startswith('<init>'):
   mod='constructor '
   code=f'invoke-direct {{p0}}, {parent}-><init>()V\n    return-void'
  else:code=default(sig,kind)
  result+=f'\n.method public {mod}{sig}\n    .locals 2\n    {code}\n.end method\n'
 return result
def patch(names,extra=()):
 import ink
 paths=set(Path('build/candidates.txt').read_text(encoding='utf8').splitlines())|set(extra)
 paths.add(str(Path('build/decoded/smali/o2/l.smali')))
 paths.add(str(Path('build/decoded/smali_classes2/a20/a.smali')))
 paths.update(str(Path('build/decoded',p)) for p in ['smali/q1/d.smali','smali/w0.1/a.smali'])
 paths.update(str(Path('build/decoded',p)) for p in ['smali_classes4/xr0/d.smali','smali/m3/r.smali','smali/m1/f0.smali'])
 paths.add(str(Path('build/decoded/smali_classes2/com/samsung/android/honeyboard/icecone/provider/RichcontentProvider.smali')))
 paths.update(str(Path('build/decoded/smali_classes3',key[1:-1]+'.smali')) for key in ink.classes)
 paths.add(str(Path('build/decoded/smali_classes2/ag/v0.smali')))
 paths.update(str(Path('build/decoded',item)) for item in ['smali_classes3/h60/c.smali','smali_classes4/j11/y.smali','smali_classes2/tl/a.smali'])
 paths.add(str(Path('build/decoded/smali_classes3/com/samsung/android/honeyboard/service/HoneyBoardService.smali')))
 for sub in ['c30/a','g30/l','tk/d','com/samsung/android/honeyboard/beehive/data/BeeItem','com/samsung/android/honeyboard/beehive/pp/IntegratedPpDialog','com/samsung/android/honeyboard/beehive/viewmodel/BeeHiveViewModel','com/samsung/android/honeyboard/base/permission/PermissionDeniedDialog','com/samsung/android/honeyboard/base/rts/ftu/AbsAgreementDialog']:
  paths.add(str(Path('build/decoded/smali_classes2',sub+'.smali')))
 files=[]; edited=set()
 def save(c,text):
  dest=out/(hashlib.md5(c.encode()).hexdigest()+'.smali')
  if not dest.exists() or dest.read_text(encoding='utf8')!=text:dest.write_text(text,encoding='utf8')
  files.append(str(dest))
 for path in sorted(paths):
  text=Path(path).read_text(encoding='utf8')
  c=text.split('\n',1)[0].split()[-1]
  modified=ink.apply(rewrite(text,names,c),c)
  if text!=modified:
   save(c,modified);edited.add(c)
 for c,methods in stubs.items():save(c,stub(c,methods))
 Path('build/assemble.list').write_text('\n'.join(files))
 Path('build/edits.txt').write_text('\n'.join(sorted(edited)))
 print('Patched',len(edited),'classes, supporting',len(stubs),'shims')
 return edited
