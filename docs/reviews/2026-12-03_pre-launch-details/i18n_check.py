import re,sys,xml.etree.ElementTree as ET
def load(p):
    t=ET.parse(p).getroot(); d={}
    for e in t:
        n=e.get('name'); 
        if e.get('translatable')=='false': d[n]=('NT',None); continue
        if e.tag=='string': d[n]=('s',''.join(e.itertext()))
        elif e.tag=='plurals': d[n]=('p',{i.get('quantity'):''.join(i.itertext()) for i in e})
        elif e.tag=='string-array': d[n]=('a',[''.join(i.itertext()) for i in e])
    return d
fmt=re.compile(r'%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?[sdfxXc%]')
def args(s):
    out=[]
    for m in fmt.finditer(s):
        if m.group(0)=='%%': continue
        out.append((m.group(1) or '?')+m.group(0)[-1])
    return sorted(out)
en=load(sys.argv[1]); he=load(sys.argv[2])
nt={k for k,v in en.items() if v[0]=='NT'}
miss=[k for k in en if k not in he and k not in nt]; extra=[k for k in he if k not in en]
print("EN keys",len(en),"(nontranslatable",len(nt),") HE keys",len(he))
print("Missing in iw:",len(miss),miss[:50]); print("Extra in iw:",len(extra),extra[:50])
bad=[]
for k,(t,v) in en.items():
    if k not in he or t=='NT': continue
    t2,v2=he[k]
    if t!=t2: bad.append((k,'type',t,t2)); continue
    if t=='s':
        if args(v)!=args(v2): bad.append((k,args(v),args(v2)))
    elif t=='p':
        ea=set(); [ea.update(args(x)) for x in v.values()]
        for q,x in v2.items():
            if set(args(x))-ea: bad.append((k,q,'iw arg not in en',args(x),sorted(ea)))
        if 'other' not in v2: bad.append((k,'no other in iw',list(v2)))
        miss_q={'one','two','other'}-set(v2)
        if miss_q: bad.append((k,'iw plural missing',sorted(miss_q)))
    elif t=='a':
        if len(v)!=len(v2): bad.append((k,'array len',len(v),len(v2)))
print("Format/plural/array mismatches:",len(bad))
for b in bad: print(" ",b)
# unpositioned multiple args
mul=[k for k,(t,v) in he.items() if t=='s' and len(args(v))>1 and any(a.startswith('?') for a in args(v))]
print("iw strings with >1 non-positional args:",len(mul),mul[:20])
