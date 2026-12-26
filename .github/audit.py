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
def lic(g,a,v,d=0):
    p=glob.glob(f'{C}/{g}/{a}/{v}/*/*.pom')
    if not p: return []
    r=ET.parse(p[0]).getroot(); ns=r.tag[:r.tag.find('}')+1]
    out=[(l.findtext(ns+'name'),l.findtext(ns+'url')) for l in r.iter(ns+'license')]
    par=r.find(ns+'parent')
    if not out and par is not None and d<4:
        return lic(*(par.findtext(ns+x) for x in ('groupId','artifactId','version')),d+1) or [('PARENT '+par.findtext(ns+'artifactId'),None)]
    return out
for g,a,v in sorted(coords):
    print('DEP',g,a,v,lic(g,a,v))
    for f in glob.glob(f'{C}/{g}/{a}/{v}/*/*'):
        if f.endswith(('.jar','.aar')) and '-sources' not in f:
            z=zipfile.ZipFile(f)
            for n in z.namelist():
                if re.search(r'(LICENSE|NOTICE|third_party)',n,re.I): print('FILE',a,n,z.getinfo(n).file_size)
