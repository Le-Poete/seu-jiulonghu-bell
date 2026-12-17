"""Original 16px item sprites, drawn from geometric pixel primitives."""
from catalog20 import *
from PIL import Image,ImageDraw
def icon(item,f):
 i=item['id'];t=item['t']
 im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im)
 dark,ink,white,gold,cream,red,teal,blue,brown,glow='#13213a','#304a69','#f1faf3','#ffbc52','#ffe7b0','#d65249','#45c1bb','#579ee5','#975537','#9bf9ec'
 palettes=['ee7c6c fde5c7 c86169 ee9589 64b7c9 65cab0','ab7ad8 4287bf 6594c9 47b9c9 b084de','c97741 eb934a e55946 cca659 c15e3e','75a6c8 6bb9a6 e08465 e1af5e','d9b874 90c6dc e4b86f 71b3b0 dfa565','5783bb 72c5bf 6379bb 61aac1','b47749 d89b51 53a8b3 759bbb','ef785a ec9c46 5bb3d9 5fcda4','cf8762 8bc8cf b77976 dcb463','328c97 bb8650 5b7ca6 c4a045']
 n=sum(i>=x for x in (140,156,172,188,204,220,236,252,266))
 palette=palettes[n].split()
 rgb=bytes.fromhex(palette[i%len(palette)])
 c=tuple(min(255,max(0,b+(i*13+j*11)%29-12)) for j,b in enumerate(rgb))
 s=tuple(int(b*.65) for b in c)
 a=tuple(int(b*.5+127) for b in c)
 accent=(white,teal,blue,'#cfa6ff',gold,'#ff7467')[t]
 def r(x,y,u,v,col,bd=dark):d.rectangle((x,y,u,v),fill=col,outline=bd)
 def b(x,y,u,v,col):r(x,y,u,v,col,None)
 def e(x,y,u,v,col,bd=dark):d.ellipse((x,y,u,v),fill=col,outline=bd)
 def l(*args):d.line(args[:-1],fill=args[-1])
 def p(*args):d.polygon(args[:-1],fill=args[-1],outline=dark)
 def gleam(x,y):b(x-1,y,x+1,y,cream);b(x,y-1,x,y+1,white)
 def cross(x,y):b(x-2,y,x+2,y,red);b(x,y-2,x,y+2,red);b(x,y,x,y,white)
 if f in ['patch','band','scarf','fold','cuff']:
  p(1,6,9,2,14,8,6,13,1,10,c);l(2,7,9,3,a);l(5,12,13,8,s)
  p(4,5,9,3,12,8,7,11,white)
  if n==0:cross(8,7)
  if f in ['scarf','band','fold']:l(1,10,1,14,3,14,4,12,ink);l(2,11,2,13,c)
  if f=='fold':l(5,6,10,9,gold);l(6,5,11,8,gold)
  if f=='cuff':r(1,7,4,11,accent)
 elif f in ['roll','tape','loop','disc','dial','ball','globe','fruit','clock','orbit','medal','fan','core']:
  if f in ['ball','globe','fruit','core','fan','medal']:e(2,2,13,13,c);e(4,3,8,5,a,None);l(5,12,10,12,12,9,s)
  elif f in ['roll','tape']:e(2,3,13,14,s);e(2,1,13,11,c);e(4,2,11,9,a,None);e(5,3,10,8,ink);e(6,5,9,7,cream,None);p(8,11,13,8,15,10,11,13,c)
  else:
   e(1,1,14,14,gold if t>=4 else c);e(3,3,12,12,cream if f=='clock' else ink)
   if f in ['orbit','loop']:e(4,4,11,11,(0,0,0,0),s);l(3,4,5,2,a)
  if f=='disc':e(5,5,10,10,c);b(7,7,8,8,cream);l(4,4,5,3,white);l(10,12,12,10,a)
  if f=='orbit':l(0,12,14,3,teal);gleam(11,5)
  if f in ['clock','dial']:
   r(6,0,9,2,gold);l(7,5,7,8,10,7,red if f=='clock' else glow)
   if f=='dial':l(4,9,10,6,accent);b(7,7,8,8,white)
  if f=='ball':p(5,6,8,4,10,6,9,10,6,10,ink);l(3,5,6,7,ink);l(8,9,9,13,ink)
  if f=='fruit':l(7,3,8,1,brown);p(8,2,11,0,13,1,10,4,teal)
  if f=='globe':p(3,11,7,6,12,11,teal);r(3,12,12,14,gold);gleam(9,5)
  if f=='fan':r(6,11,9,15,a);e(4,5,7,9,a);e(7,6,11,9,cream);e(6,3,9,7,white)
  if f=='medal':p(3,0,6,0,9,5,5,5,red);p(10,0,13,0,11,5,7,5,blue);e(3,4,12,14,gold);e(5,6,10,12,c);gleam(8,9)
  if f=='core':r(4,4,11,11,ink);r(6,6,9,9,glow);l(2,7,5,7,gold);l(10,7,14,7,gold)
 elif f in ['pack','kit','case','basket','box','hub','chassis','keycap','camera','motor','screen','scan']:
  if f in ['kit','case','basket','pack']:r(4,1,11,6,a);b(6,3,9,4,(0,0,0,0))
  r(1,4,14,13,c);b(2,11,13,12,s);l(2,5,13,5,a);l(2,6,2,10,a)
  if f in ['pack','kit','box','case','basket','keycap']:
   l(1,7,14,7,dark);r(6,6,9,9,gold)
   if f=='basket':
    for x in (2,5,8,11):l(x,8,x+1,12,cream)
    l(2,10,13,10,brown)
   elif f=='pack':r(3,8,12,12,a)
   elif f=='case':r(3,5,5,12,cream);r(10,5,12,12,cream);b(2,13,4,14,ink);b(11,13,13,14,ink)
   elif f=='keycap':r(3,3,12,10,a);l(5,7,5,8,10,8,10,7,dark)
   if n==0:r(4,5,11,12,white);cross(7,8)
  elif f=='hub':
   for j in range(3):r(3+j*4,7,5+j*4,10,ink);b(4+j*4,8,4+j*4,8,gold)
   b(2,12,6,12,teal)
  elif f=='chassis':
   for x in (1,11):
    for y in (2,10):r(x,y,x+3,y+4,ink)
   r(6,6,9,11,gold)
  elif f in ['camera','motor']:
   r(3,2,7,4,ink);e(5,4,13,12,s);e(7,6,11,10,ink);l(8,7,9,7,glow);b(2,6,3,7,white)
   if f=='motor':l(7,8,14,8,gold);r(13,7,14,10,cream)
  else:
   r(2,5,13,11,ink);l(3,8,5,8,6,6,8,10,10,7,12,7,glow)
   if f=='scan':r(10,2,13,4,red if n==0 else gold)
   b(3,12,6,12,white)
 elif f in ['vial','carton','cup','flask','radio','lamp','metronome','cone']:
  if f in ['metronome','cone','lamp']:
   p(2,12,6,2,9,2,13,12,c);r(1,12,14,14,s);l(5,7,10,7,white)
   if f=='metronome':l(7,12,10,2,gold);r(8,4,11,6,cream)
   elif f=='lamp':b(5,8,10,11,cream);b(6,9,9,10,white)
  else:
   if f=='flask':r(9,5,14,11,gold);r(10,7,12,9,(0,0,0,0))
   if f in ['vial','flask']:r(5,1,10,4,s);r(4,4,11,14,a);b(5,9,10,13,c);l(6,5,6,12,white)
   else:
    p(2,4,13,4,11,14,4,14,c);r(2,3,13,5,a)
    if f=='cup':l(8,4,9,1,12,1,teal)
    if f=='carton':p(3,3,5,1,10,1,12,3,cream)
   if f=='radio':r(4,0,5,4,ink);r(5,6,10,9,glow);l(6,11,9,11,dark)
   else:
    r(5,7,10,11,white);l(6,9,9,9,teal)
    if n==0:cross(8,9)
 elif f in ['ticket','paper','book','card','map','stamp','plate','letter','calendar','film','grid']:
  x,y=((3,1) if item['height']>item['width'] else (1,3));X,Y=15-x,15-y
  r(x,y,X,Y,c);r(x+1,y+1,X-1,Y-1,cream if f not in ['film','plate','grid'] else ink,None)
  if f=='book':b(x+1,y+1,x+2,Y-1,s);l(x+4,y+3,X-2,y+3,ink);l(x+4,y+5,X-3,y+5,c);b(X-3,Y-2,X-2,Y+1,red)
  elif f=='letter':l(x+1,y+1,7,9,X-1,y+1,brown);r(6,7,9,10,red);b(7,8,8,8,gold);l(2,11,5,9,c);l(10,9,13,11,c)
  elif f=='calendar':
   b(x+1,y+1,X-1,y+2,red)
   for u in (4,7,10):b(u,y-1,u,y+1,ink);b(u,8,u+1,9,s)
  elif f in ['grid','map']:
   for q in (4,7,10):l(q,4,q,11,s);l(2,q,13,q,s)
   l(3,9,6,8,9,10,11,6,white if f=='grid' else red)
  elif f in ['film','stamp','card']:
   r(x+2,y+2,X-2,Y-2,a);p(x+2,Y-2,7,6,X-2,Y-2,s);b(9,5,10,6,gold)
   if f=='film':
    for j in range(4,12,2):b(2,j,2,j,white);b(13,j,13,j,white)
  else:
   for q in range(y+2,Y-1,2):l(x+2,q,X-4,q,white if f=='plate' else s)
   r(X-4,Y-4,X-2,Y-2,accent)
   if f=='ticket':
    for q in range(y,Y,2):b(10,q,10,q,s)
    b(1,7,2,8,(0,0,0,0));b(13,7,14,8,(0,0,0,0))
 elif f in ['rod','blade','caliper','mic','key','racket','twist','horn']:
  p(1,12,11,2,14,5,4,15,c);l(3,12,11,4,a)
  if f=='key':e(7,0,15,8,gold);e(9,2,13,6,(0,0,0,0));l(3,11,6,14,gold);l(5,9,8,12,gold)
  elif f in ['mic','racket']:
   e(6,0,15,9,a);e(8,2,13,7,s)
   for k in (3,5,7):l(8,k,13,k,cream)
   if f=='racket':l(9,2,9,7,c);l(12,2,12,7,c)
  elif f=='blade':p(5,8,8,3,14,1,12,7,8,11,white);l(9,7,12,4,teal)
  elif f=='horn':p(4,8,6,2,14,10,8,12,gold);l(7,4,12,9,cream)
  elif f=='twist':
   for j in (3,6,9):l(j,13-j,j+3,16-j,cream)
  elif f=='caliper':l(4,4,10,10,ink);l(7,1,13,7,ink);r(5,7,8,10,white)
  else:r(9,2,13,6,accent)
 elif f in ['dish','bowl','cake']:
  p(1,7,14,7,11,13,4,13,c);l(4,12,11,12,s)
  if f=='cake':r(2,5,13,10,cream);l(3,8,12,8,red);e(6,2,9,5,red)
  else:
   e(1,4,14,10,white);e(2,5,13,9,brown,None)
   for j in (4,7,10):e(j-1,5,j+1,7,cream,None);b(j,8,j,8,teal if i%2 else gold)
   if f=='dish':l(7,6,14,1,gold);l(9,7,15,2,gold)
 elif f in ['bridge','steps','pavilion','hanger','umbrella']:
  if f=='bridge':r(1,7,14,12,c);e(4,8,11,16,(0,0,0,0));l(1,7,4,5,11,5,14,7,gold);l(1,13,14,13,teal)
  if f=='steps':
   for j in range(3):r(j*4+1,10-j*4,5+j*4,13,c);l(2+j*4,11-j*4,4+j*4,11-j*4,a)
  if f=='pavilion':
   r(2,12,13,14,cream);r(3,6,5,12,c);r(10,6,12,12,c);r(1,5,14,7,s);p(0,6,7,1,15,6,c);l(1,5,14,5,gold)
  if f=='hanger':l(5,4,6,2,9,2,10,4,8,6,8,7,ink);l(1,11,8,6,14,11,1,11,s);l(2,12,13,12,c)
  if f=='umbrella':l(7,1,7,13,9,14,11,12,ink);p(0,8,3,4,7,2,12,4,15,8,c);l(7,2,4,8,a);l(8,2,11,8,s)
 elif f in ['chip','plug','buds','clip']:
  if f in ['chip','plug']:
   for q in (3,6,9,12):b(q,1,q,14,gold);b(1,q,14,q,gold)
   r(2,3,13,12,c);r(4,5,11,10,ink);l(5,6,8,6,white);b(9,8,10,9,glow)
   if f=='plug':r(4,0,11,4,white);b(6,1,6,2,ink);b(9,1,9,2,ink)
  if f=='buds':
   l(4,5,4,10,8,13,11,10,11,5,s);l(8,13,8,15,ink);e(1,2,6,7,white);e(9,2,14,7,c);b(3,4,4,5,s);b(11,4,12,5,white)
  if f=='clip':r(4,1,11,11,ink);r(6,3,9,9,(0,0,0,0));p(1,7,14,7,11,14,4,14,c);b(3,8,12,9,a)
 elif f=='bell':p(1,12,4,9,4,4,7,2,11,4,11,9,14,12,c);r(6,12,9,14,gold);l(3,11,12,11,cream);l(5,5,5,8,a);r(6,0,9,3,gold)
 elif f=='shoe':p(1,5,6,4,10,8,14,9,14,12,1,12,c);l(1,11,13,11,white);l(6,8,8,6,cream);l(8,9,10,7,cream)
 elif f=='wedge':p(1,12,4,5,14,12,c);l(2,11,13,11,s)
 elif f=='whistle':r(5,4,14,8,c);e(1,4,9,12,a);e(3,6,7,10,s);b(10,5,11,6,white)
 elif f=='palette':
  e(1,2,14,13,cream);e(9,8,13,12,(0,0,0,0))
  for x,y,col in [(5,4,red),(9,4,teal),(3,7,blue),(5,10,gold)]:b(x,y,x+1,y+1,col)
 elif f=='bow':p(1,3,8,7,14,3,14,12,7,9,1,12,c);r(6,6,9,9,a)
 elif f=='leaf':p(7,14,1,7,4,7,2,2,7,5,9,1,11,5,15,4,12,10,8,12,gold);l(7,14,8,6,brown);l(8,10,3,5,s);l(8,10,13,6,s)
 else:raise ValueError(f)
 if t>=4:gleam(12,2)
 if t==5:gleam(2,12)
 if n==1:b(0,5,0,6,teal);b(14,9,15,9,glow);b(3,1,3,1,glow)
 return im
def sprites():
 items,styles=read();seen={}
 for i,f in styles.items():
  im=icon(items[i],f);signature=im.tobytes()
  assert im.getbbox() and signature not in seen,(i,seen.get(signature))
  seen[signature]=i
  im.save(out/'assets'/'seuraid'/'textures'/'item'/f'p{i:03d}.png',optimize=True)
 print(len(styles),'unique textures,',len(set(styles.values())),'base silhouettes')
if __name__=='__main__':sprites()
