import os,re
def parse_ir(path):
    sigs=[];cur={}
    try: txt=open(path,encoding='utf-8',errors='replace').read()
    except: return []
    for line in txt.splitlines():
        line=line.strip()
        if not line or line.startswith('#') or ':' not in line:
            if line.startswith('#') and cur: sigs.append(cur);cur={}
            continue
        k,v=line.split(':',1);k=k.strip();v=v.strip()
        if k=='name':
            if cur: sigs.append(cur)
            cur={'name':v}
        elif cur is not None: cur[k]=v
    if cur: sigs.append(cur)
    return [s for s in sigs if 'name' in s and 'type' in s]
