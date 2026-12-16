"""Edit compiled manifest only. Keep the original view/layout resource IDs."""
import struct
old='com.samsung.android.honeyboard'
pkg='local.vivo.honeyboard'
service=old+'.service.HoneyBoardService'
settings=old+'.settings.common.HoneyBoardSettingsActivity'
def patch(data):
 def u32(b,pos): return struct.unpack_from('<I',b,pos)[0]
 def u16(b,pos): return struct.unpack_from('<H',b,pos)[0]
 def set32(b,pos,n): struct.pack_into('<I',b,pos,n)
 def set16(b,pos,n): struct.pack_into('<H',b,pos,n)
 pool=data[8:8+u32(data,12)]
 assert u16(pool,0)==1 and not u32(pool,12) and not u32(pool,16)&256
 strings=[]
 for i in range(u32(pool,8)):
  p=u32(pool,20)+u32(pool,28+4*i)
  strings.append(pool[p+2:p+2+2*u16(pool,p)].decode('utf16'))
 def st(index): return None if index==0xffffffff else strings[index]
 def intern(s):
  if s not in strings:strings.append(s)
  return strings.index(s)
 chunks=[]; pos=8+len(pool)
 while pos<len(data):
  size=u32(data,pos+4); c=bytearray(data[pos:pos+size]); pos+=size
  chunks.append(c)
 def desc(c):
  elem=st(u32(c,20))
  attrs=[c[o:o+20] for o in range(36,36+20*u16(c,28),20)]
  fields={st(u32(a,4)):st(u32(a,16)) for a in attrs if a[15]==3}
  return elem,attrs,fields
 perms=set(); authorities=set()
 for c in chunks:
  if u16(c,0)==258:
   elem,attrs,fields=desc(c)
   if elem=='permission': perms.add(fields['name'])
   if elem=='provider': authorities.add(fields['authorities'])
 def rename(v):
  return pkg+v[len(old):] if v.startswith(old) else pkg+'.'+v
 names={v:rename(v) for v in perms|authorities}
 names[old]=pkg
 names[old+'/.service.HoneyBoardService']=pkg+'/'+service
 new=[]; skip=0
 allowed={'android.permission.VIBRATE','android.permission.WAKE_LOCK','android.permission.MODIFY_AUDIO_SETTINGS','android.permission.FOREGROUND_SERVICE','android.permission.FOREGROUND_SERVICE_SPECIAL_USE','android.permission.RECEIVE_BOOT_COMPLETED','android.permission.ACCESS_NETWORK_STATE'}
 for c in chunks:
  tag=u16(c,0)
  if skip:
   skip+=(tag==258)-(tag==259);continue
  if tag==258:
   elem,attrs,fields=desc(c)
   name=fields.get('name','')
   if (elem.startswith('uses-permission') and name not in perms|allowed or
       elem=='provider' and 'HoneyIndexableSearchProvider' in name or
       elem=='service' and 'FakeHoneyBoard' in name or fields.get('process')==':writingtoolkit'):
    skip=1;continue
   clean=[]
   for a in attrs:
    k=st(u32(a,4)); val=fields.get(k)
    if k=='sharedUserId':continue
    def put(s):
     idx=intern(s)
     set32(a,8,idx);a[15]=3;set32(a,16,idx)
    if elem=='application' and k=='label':put('三星键盘 · X80')
    elif k=='authorities' or k=='package' or k in ['permission','readPermission','writePermission'] or (k=='name' and elem in ['permission','uses-permission']):
     if val in names:put(names[val])
    elif k=='exported' and elem=='provider':set32(a,16,0)
    clean.append(a)
   c=c[:36]+b''.join(clean)
   set16(c,28,len(clean));set32(c,4,len(c))
  new.append(c)
 buf=bytearray(); offsets=bytearray()
 for s in strings:
  offsets.extend(struct.pack('<I',len(buf)))
  b=s.encode('utf-16le')
  buf.extend(struct.pack('<H',len(b)//2)+b+b'\0\0')
 buf.extend(bytes(-len(buf)%4))
 newpool=bytearray(pool[:28])+offsets+buf
 set32(newpool,4,len(newpool));set32(newpool,8,len(strings));set32(newpool,20,28+len(offsets))
 out=bytearray(data[:8])+newpool+b''.join(new);set32(out,4,len(out))
 return bytes(out),names
