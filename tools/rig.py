"""Build with moc3_emit and moc3_binary from Wzhang3912/image2live2d in PYTHONPATH/em."""
from em.moc3_emit import EmitMesh,EmitPart,EmitParam,build_moc3,default_canvas
from em.moc3_binary import write_moc3
from itertools import product
from math import exp,sin,cos
from pathlib import Path
import json
out=Path("assets/live")
rects=[(0,0,1148,1371),(80,3,439,494),(593,5,953,494),(1096,0,1456,494),(83,510,445,1009),(585,510,945,1009),(1075,542,1481,997),(83,5,516,628),(615,2,1162,625),(44,659,574,1275),(651,736,1134,1278)]
dims=[(1148,1371),(1536,1024),(1199,1312)]
names='Smile Blink Happy Wave Bowl Bite Nap Grab KickL KickR Land'.split()
params=[EmitParam('Param'+n,-1,1,0,[-1,0,1]) for n in ['AngleZ','HairSwing','Kick','Breath']]
meshes=[]
def ramp(t):
 t=min(1,max(t,0));return t*t*(3-2*t)
for i,(l,t,r,b) in enumerate(rects):
 tex=0 if i==0 else 1 if i<=6 else 2
 w,h=dims[tex]
 N=18; M=24
 grid=[(x/N,y/M) for y in range(M+1) for x in range(N+1)]
 uv=[((l+(r-l)*x)/w,(t+(b-t)*y)/h) for x,y in grid]
 faces=[]
 for y in range(M):
  for x in range(N):
   j=y*(N+1)+x
   faces.extend([(j,j+N+1,j+1),(j+1,j+N+1,j+N+2)])
 def pose(a,hair,kick,breath):
  for u,v in grid:
   x=(u-.5)*(r-l)/(b-t);y=v-.5
   # Rotate around neck, with a smooth falloff over collar and shoulders.
   head=1-ramp((v-.435)/.18)
   theta=.129*a*head
   X=x*cos(theta)-y*sin(theta)
   Y=x*sin(theta)+y*cos(theta)
   outer=ramp((abs(x)-.138)/.125)
   locks=outer*ramp((v-.46)/.22)*(1-ramp((v-.72)/.18))
   X+=hair*(.042*locks+.018*ramp((.17-v)/.15))
   Y+=hair*x*.061*locks
   if i in [7,8,9]:
    leg=ramp((v-.73)/.25)
    X+=.045*kick*leg
    Y-=.068*leg*ramp((abs(x)-.01)/.064)*max(0,kick*(1 if x>0 else -1))
    Y+=kick*.051*x*outer*exp(-((v-.56)/.15)**2)
   elif i==3:
    Y+=kick*.014*ramp((-x-.06)/.135)*ramp((v-.428)/.063)*exp(-((v-.50)/.11)**2)
   elif i in [4,5]:
    Y-=kick*.023*exp(-((x+.10)/.1)**2-((v-.56)/.08)**2)
   Y-=.016*breath*(1-ramp((v-.49)/.38))
   X+=x*.023*breath*exp(-((v-.55)/.19)**2)
   yield (2*X,-2*Y)
 axes=[0,1,2] if i in [3,4,5,7,8,9] else [0,1,3]
 forms=[]
 for values in product([-1,0,1],repeat=3):
  args=[0]*4
  for j,z in zip(axes,values[::-1]):args[j]=z
  forms.append(list(pose(*args)))
 meshes.append(EmitMesh('ArtMesh'+names[i],i,tex,uv,faces,axes,forms))
model=build_moc3(default_canvas(1000,1000,500),params,[EmitPart('Part'+n) for n in names],meshes)
(out/'Whale.moc3').write_bytes(write_moc3(model))
(out/'Whale.model3.json').write_text(json.dumps(dict(Version=3,FileReferences=dict(Moc='Whale.moc3',Textures=['rice.png','daily.png','lift.png']))))
