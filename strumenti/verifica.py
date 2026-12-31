# Controllo indipendente: modelli CP-SAT scritti da zero, legge solo i file finali.
import json,sys,time
from multiprocessing import Pool
from ortools.sat.python import cp_model as cp
def two(m,vs,known,extra=None):
  """known deve essere soluzione; vietandola non deve restare nulla"""
  s=cp.CpSolver();s.parameters.num_workers=1;s.parameters.max_time_in_seconds=60
  h=m.clone();[h.add(h.get_int_var_from_proto_index(v.index)==k) for v,k in zip(vs,known)]
  if s.solve(h) not in(cp.OPTIMAL,cp.FEASIBLE):return 'soluzione salvata non valida'
  if extra and not extra(known):return 'soluzione salvata non connessa'
  def ban(vals):
    b=[]
    for v,k in zip(vs,vals):
      x=m.new_bool_var('');m.add(v!=k).only_enforce_if(x);b.append(x)
    m.add_bool_or(b)
  ban(known)
  while True:
    r=s.solve(m)
    if r==cp.INFEASIBLE:return None
    if r not in(cp.OPTIMAL,cp.FEASIBLE):return 'tempo scaduto'
    vals=[s.value(v) for v in vs]
    if extra and not extra(vals):ban(vals);continue
    return 'piu soluzioni'
def regine(p):
  n=p['n'];r=p['r'];m=cp.CpModel();x=[m.new_bool_var('') for _ in r]
  for i in range(n):
    m.add(sum(x[i*n:i*n+n])==1);m.add(sum(x[i::n])==1);m.add(sum(x[c] for c in range(n*n) if r[c]==chr(65+i))==1)
  for a in range(n-1):
    for b in range(n-1):m.add(x[a*n+b]+x[a*n+b+1]+x[a*n+n+b]+x[a*n+n+b+1]<=1)
  return two(m,x,[int(int(p['s'][i//n])==i%n) for i in range(n*n)])
def soleluna(p):
  n=p['n'];m=cp.CpModel();x=[m.new_bool_var('') for _ in range(n*n)]
  for i,g in enumerate(p['g']):
    if g!='.':m.add(x[i]==int(g))
  for l in [list(range(i*n,i*n+n)) for i in range(n)]+[list(range(i,n*n,n)) for i in range(n)]:
    m.add(sum(x[i] for i in l)==n//2)
    for a,b,c in zip(l,l[1:],l[2:]):m.add(x[a]+x[b]+x[c]>=1);m.add(x[a]+x[b]+x[c]<=2)
  for i in range(n*n):
    for s,d in((p['h'][i],1),(p['v'][i],n)):
      if s=='=':m.add(x[i]==x[i+d])
      if s=='x':m.add(x[i]!=x[i+d])
  return two(m,x,[int(c) for c in p['s']])
def percorso(p):
  n=p['n'];N=n*n;c=p['c'];m=cp.CpModel();o=[m.new_int_var(0,N-1,'') for _ in range(N)];K=max(c);at={v:i for i,v in enumerate(c) if v};arcs=[]
  for i in range(N):
    for d in(1,n):
      if d==1 and i%n==n-1 or d==n and i+n>=N:continue
      if int(p['w'][i])&(1 if d==1 else 2):continue
      for a,b in((i,i+d),(i+d,i)):
        l=m.new_bool_var('');arcs.append((a,b,l));m.add(o[b]==o[a]+1).only_enforce_if(l)
  arcs+=[(N,at[1],1),(at[K],N,1)];m.add_circuit(arcs);m.add(o[at[1]]==0);m.add(o[at[K]]==N-1)
  for k in range(1,K):m.add(o[at[k]]<o[at[k+1]])
  kn=[0]*N
  for t,i in enumerate(p['s']):kn[i]=t
  return two(m,o,kn)
def sudoku(p):
  m=cp.CpModel();x=[m.new_int_var(1,6,'') for _ in range(36)]
  for i in range(6):
    m.add_all_different(x[i*6:i*6+6]);m.add_all_different(x[i::6]);r,c=i//2*2,i%2*3;m.add_all_different([x[(r+a)*6+c+b] for a in(0,1) for b in(0,1,2)])
  for i,g in enumerate(p['g']):
    if g!='.':m.add(x[i]==int(g))
  return two(m,x,[int(c) for c in p['s']])
def rettangoli(p):
  n=p['n'];c=p['c'];m=cp.CpModel();v=[];R=[];cov=[[] for _ in c]
  for h in range(1,n+1):
    for w in range(1,n+1):
      for a in range(n-h+1):
        for b in range(n-w+1):
          k=[c[i*n+j] for i in range(a,a+h) for j in range(b,b+w)];k=[z for z in k if z]
          if k==[h*w]:
            x=m.new_bool_var('');v.append(x);R.append([a,b,h,w])
            for i in range(a,a+h):
              for j in range(b,b+w):cov[i*n+j].append(x)
  for z in cov:m.add_exactly_one(z)
  return two(m,v,[int(r in p['s']) for r in R])
def ponti(p):
  I=p['i'];m=cp.CpModel();pos={(r,c):j for j,(r,c,_) in enumerate(I)};E=[];v=[]
  for j,(r,c,_) in enumerate(I):
    for dr,dc in((0,1),(1,0)):
      a,b=r+dr,c+dc;cl=[]
      while a<p['n'] and b<p['n'] and (a,b) not in pos:cl.append((a,b));a+=dr;b+=dc
      if (a,b) in pos:E.append((j,pos[a,b],set(cl)));v.append(m.new_int_var(0,2,''))
  for j,(_,_,k) in enumerate(I):m.add(sum(x for e,x in zip(E,v) if j in e[:2])==k)
  for i,e in enumerate(E):
    for j,f in enumerate(E[:i]):
      if e[2]&f[2]:
        b=m.new_bool_var('');m.add(v[i]==0).only_enforce_if(b);m.add(v[j]==0).only_enforce_if(~b)
  def conn(vals):
    s={0};q=[0]
    while q:
      a=q.pop()
      for (x,y,_),z in zip(E,vals):
        if z and a in(x,y):
          o=x+y-a
          if o not in s:s.add(o);q.append(o)
    return len(s)==len(I)
  S={(a,b):k for a,b,k in p['s']};return two(m,v,[S.get(e[:2],0) for e in E],conn)
F=dict(regine=regine,soleluna=soleluna,percorso=percorso,sudoku=sudoku,rettangoli=rettangoli,ponti=ponti)
def job(a):
  try:return a[0],a[1],F[a[0]](a[2])
  except Exception as e:return a[0],a[1],'ERR '+repr(e)
if __name__=='__main__':
  for g in sys.argv[1:] or F:
    t=time.time();P=[json.loads(l) for l in open(f'app/src/main/assets/puzzle/{g}.jsonl') if l.strip()];u=len({json.dumps(p) for p in P})
    with Pool(2) as pool:r=pool.map(job,[(g,i,p) for i,p in enumerate(P)],chunksize=20)
    bad=[x for x in r if x[2]];print(g,len(P),'distinti',u,'problemi',len(bad),bad[:3],f'{time.time()-t:.0f}s',flush=True)
