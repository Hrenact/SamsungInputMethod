from pathlib import Path
import re
pat=re.compile(rb'->(?:sem[A-Z]|SEM_|sendBroadcastAsUser|registerReceiver\(|getService\(Ljava/lang/String;\)Landroid/os/IBinder;)|com\.samsung\.android\.honeyboard|/prism/sipdb|L(?:android/[^/]+/Sem|com/samsung/android/(?:knox/Sem|app/Sem|content/clipboard/Sem|os/Sem|view/Sem|tsp/Sem|feature/Sem|desktopmode/Sem|graphics/Sem|widget/Sem|cover/ICover|chimera/))')
files=[]
for p in Path('build/decoded').glob('smali*/**/*.smali'):
 b=p.read_bytes()
 if pat.search(b) or b'Landroid/provider/Settings$' in b:
  files.append(str(p))
print(len(files))
Path('build/candidates.txt').write_text('\n'.join(files),encoding='utf8')
