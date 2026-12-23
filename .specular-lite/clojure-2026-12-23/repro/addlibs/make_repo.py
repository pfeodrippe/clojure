# Builds a small local Maven repository: one library "app" with N dependencies (empty jars).
import os,sys,zipfile
root,n=sys.argv[1],int(sys.argv[2]); g='com.example.quite.ordinary.group'; gp=g.replace('.','/')
def art(a,deps=()):
    d=f'{root}/{gp}/{a}/1.0.0'; os.makedirs(d,exist_ok=True)
    ds=''.join(f'<dependency><groupId>{g}</groupId><artifactId>{x}</artifactId><version>1.0.0</version></dependency>' for x in deps)
    open(f'{d}/{a}-1.0.0.pom','w').write(f'<project><modelVersion>4.0.0</modelVersion><groupId>{g}</groupId><artifactId>{a}</artifactId><version>1.0.0</version><dependencies>{ds}</dependencies></project>')
    with zipfile.ZipFile(f'{d}/{a}-1.0.0.jar','w') as z: z.writestr(f'{a}.txt','x')
libs=[f'library-number-{i:04d}' for i in range(n)]
for a in libs: art(a)
art(f'app-{n}',libs)
