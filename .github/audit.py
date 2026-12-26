import re,glob,os,zipfile,sys
import xml.etree.ElementTree as ET
tree=open('deps.txt').read()
coords=set()
for line in tree.splitlines():
    m=re.search(r'--- ([\w.\-]+):([\w.\-]+)(?::([\w.\-]+))?(?: -> (?:([\w.\-]+):([\w.\-]+):)?([\w.\-]+))?',line)
    if not m: continue
    g,a,v,g2,a2,v2=m.groups()
    ver=v2 or v
    if ver: coords.add((g2 or g,a2 or a,ver))
C=os.path.expanduser('~/.gradle/caches/modules-2/files-2.1')
import urllib.request
def pom(g,a,v):
    for base in ('https://dl.google.com/dl/android/maven2','https://repo1.maven.org/maven2'):
        try: return urllib.request.urlopen(f"{base}/{g.replace('.','/')}/{a}/{v}/{a}-{v}.pom",timeout=20).read()
        except Exception: pass
def lic(g,a,v,d=0):
    x=pom(g,a,v)
    if not x: return ['NOPOM']
    r=ET.fromstring(x); ns=r.tag[:r.tag.find('}')+1]
    out=[(l.findtext(ns+'name'),l.findtext(ns+'url')) for l in r.iter(ns+'license')]
    par=r.find(ns+'parent')
    if not out and par is not None and d<4:
        return lic(*(par.findtext(ns+k) for k in ('groupId','artifactId','version')),d+1)
    url=r.findtext(ns+'url') or r.findtext(ns+'scm/'+ns+'url')
    dev=r.findtext(ns+'organization/'+ns+'name') or r.findtext(ns+'developers/'+ns+'developer/'+ns+'name')
    return (out,url,dev)
for g,a,v in sorted(coords):
    print('DEP',g,a,v,lic(g,a,v))
    for f in glob.glob(f'{C}/{g}/{a}/{v}/*/*'):
        if f.endswith(('.jar','.aar')) and '-sources' not in f:
            z=zipfile.ZipFile(f)
            for n in z.namelist():
                if re.search(r'(LICENSE|NOTICE|third_party)',n,re.I): print('FILE',a,n,z.getinfo(n).file_size)
for f in glob.glob(f'{C}/com.google.android.datatransport/transport-runtime/*/*/*.aar'):
    print('TPL', zipfile.ZipFile(f).read('third_party_licenses.json'))
    for l in zipfile.ZipFile(f).read('third_party_licenses.txt').decode().splitlines()[:6]: print('TPL',l)
for f in glob.glob(f'{C}/com.google.mediapipe/*/*/*/*.aar'):
    z=zipfile.ZipFile(f); print('MP',os.path.basename(f),[n for n in z.namelist() if not n.endswith('.class')][:40])
