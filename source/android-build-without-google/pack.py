import zipfile
src='/home/claude/handoffiU4t/CardScan-handoff/builds/CardScanTest.apk'; a=zipfile.ZipFile(src); o=zipfile.ZipFile('/tmp/cs/u.apk','w')
for i in a.infolist():
    d=a.read(i)
    if i.filename.startswith('assets/dexopt/'): print('drop',i.filename); continue   # speed profile tied to the old code file
    if i.filename=='classes3.dex': d=open('/tmp/cs/b9/classes3.dex','rb').read()
    if i.filename=='AndroidManifest.xml':
        n=0
        for enc in ('utf-16le','utf-8'):
            x,y=('0.7'.encode(enc),'0.9'.encode(enc)); L=(b'\x03\x00' if enc=='utf-16le' else b'\x03\x03'); z=(b'\0\0' if enc=='utf-16le' else b'\0'); c=d.count(L+x+z); n+=c; d=d.replace(L+x+z,L+y+z)
        print('version strings changed',n); assert n==1
    z=zipfile.ZipInfo(i.filename,(1981,1,1,1,1,2)); z.compress_type=i.compress_type; z.external_attr=i.external_attr; o.writestr(z,d)
o.close()
