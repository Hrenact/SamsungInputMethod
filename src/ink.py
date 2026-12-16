"""Keep Samsung's keyboard and recognizer. Supply offline packs in place of
the One UI system handwriting package and its content provider."""
import re
base='Lcom/samsung/android/sdk/handwriting/'
rec=base+'Recognizer;'
mgr=base+'resources/HwrLanguageManager;'
pack=base+'resources/HwrLanguagePack;'
helper=base+'text/impl/LanguageRMHelper;'
loader='Lcom/samsung/android/sdk/pen/recogengine/preload/SpenTextLibraryLoader;'
listener=mgr[:-1]+'$OnUpdateListener;'
ctx='Landroid/content/Context;'
s='Ljava/lang/String;'
true='const/4 v0, 0x1\nreturn v0'
false='const/4 v0, 0x0\nreturn v0'
def call(fn,args='',obj=True):
 suffix='-object' if obj else ''
 return 'invoke-static {'+args+'}, Lport/Ink;->'+fn+'\nmove-result'+suffix+' v0\nreturn'+suffix+' v0'
update=f"""if-eqz p1, :done
const/4 v0, 0x0
invoke-interface {{p1, v0}}, {listener}->onComplete(I)V
:done
return-void"""
classes={
 rec:{
 'initialize('+ctx+')V':f"""const/4 v0, 0x2
sput v0, {rec}->mLibraryAbi:I
invoke-static {{v0}}, {base}common/HwrConfig;->setLibraryAbi(I)V
const/4 v0, 0x1
sput-boolean v0, {rec}->mIsSdkAvailable:Z
return-void""",
 'isTextRecognizerAvailable('+ctx+')Z':f"""invoke-static {{p0}}, {rec}->initialize({ctx})V
{true}"""},
 loader:{'loadRemoteLibrary('+ctx+')Z':call('load()Z',obj=False)},
 mgr:{
 '<init>('+ctx+')V':'invoke-direct {p0}, Ljava/lang/Object;-><init>()V\nreturn-void',
 'isSDKAvailable()Z':true,'close()V':'return-void',
 'getAvailableLanguage()['+s:call('locales()['+s),
 'get('+s+')'+pack:f"""invoke-static {{p1}}, Lport/Ink;->supports({s})Z
move-result v0
if-eqz v0, :missing
new-instance v0, {pack}
const/4 v1, 0x0
invoke-direct {{v0, v1}}, {pack}-><init>({base}resources/interfaces/LanguagePackInterface;)V
return-object v0
:missing
const/4 v0, 0x0
return-object v0""",
 'update('+listener+'Z)V':update,'update('+listener+')V':update},
 pack:{name+'()Z':(true if name=='isPreloaded' else false) for name in
       ['isPreloaded','isDownloaded','isDownloadInProgress','isCancelInProgress','isInstallable','isUpdateAvailable']},
 helper:{
 'getContentProviderClient()Landroid/content/ContentProviderClient;':'const/4 v0, 0x0\nreturn-object v0',
 'isContentProviderAvailable()Z':true,
 'getResourceBuffer('+s+s+')[B':call('buffer('+s+')[B','p1'),
 'getMD5StringOf('+s+')'+s:call('md5('+s+')'+s,'p1'),
 'getInstalledLanguageListByQuery()Ljava/util/List;':call('installed()Ljava/util/List;')}
}
def apply(text,c):
 for sig,body in classes.get(c,{}).items():
  text,n=re.subn(r'(?ms)^(\.method [^\n]* '+re.escape(sig)+r')\n.*?^\.end method',
       lambda m:m[1]+'\n    .locals 2\n    '+body.replace('\n','\n    ')+'\n.end method',text)
  assert n==1,(c,sig,n)
 return text
