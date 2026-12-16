import zipfile, struct,re
from pathlib import Path
Path('build').mkdir(exist_ok=True)
z=zipfile.ZipFile('original/SamsungKeyboard.apk')
classes=set()
types=set()
methods=set()
fields=set()
strings=set()
for n in [i for i in z.namelist() if i.endswith('.dex')]:
 d=z.read(n)
 def val(i):return struct.unpack_from('<I',d,i)[0]
 def items(at,stride):
  return (val(at+4)+i*stride for i in range(val(at)))
 def string(p):
  while d[p]&128:p+=1
  return d[p+1:d.index(b'\0',p+1)].decode('utf-8','replace')
 s=[string(val(i)) for i in items(56,4)]
 strings.update(s)
 t=[s[val(i)] for i in items(64,4)]
 types.update(t)
 def typelist(i):
  return '' if not i else ''.join(t[x] for x in struct.unpack_from('<%dH'%val(i),d,i+4))
 protos=['('+typelist(val(i+8))+')'+t[val(i+4)] for i in items(72,12)]
 for i in items(80,8):
  c,ty,nm=struct.unpack_from('<HHI',d,i);fields.add(t[c]+'->'+s[nm]+':'+t[ty])
 for i in items(88,8):
  c,ty,nm=struct.unpack_from('<HHI',d,i);methods.add(t[c]+'->'+s[nm]+protos[ty])
 classes.update(t[val(i)] for i in items(96,32))
def save(name,vals):Path('build/'+name+'.txt').write_text('\n'.join(sorted(vals)),encoding='utf8')
save('ext',types-classes)
save('meth',methods)
save('fld',fields)
save('str',(x for x in strings if 2<len(x)<300))
save('sem',(x for x in methods|fields if x.split('->')[0] not in classes and (re.match('L(com/(samsung|sec)/|android/.*(Sem|Samsung))',x) or re.search(r'->(sem|SEM_|hidden_|SEC_|sec[A-Z])',x))))
