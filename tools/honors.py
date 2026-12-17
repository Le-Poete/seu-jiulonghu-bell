from pathlib import Path as P
import json
root=P('res/data/seuraid/advancement')
tabs=[]
def tab(name,title,icon,desc):
 global entries,ns,ic
 entries=[];ns=name;ic=icon;tabs.append(entries)
 put(title,desc,"true")
def put(title,desc,check,icon=None,hidden=False):
 i=len(entries);rootid=ns+'/a00'
 ident=ns+'/a%02d'%i
 a=dict(title=title,description=desc,announce_to_chat=False,show_toast=i>0,icon=dict(id='minecraft:'+(icon or ic)),frame='challenge' if i in (4,8,11) else 'goal' if i and i%2==0 else 'task',hidden=hidden)
 dest=dict(criteria={'mark':{'trigger':'minecraft:impossible'}},display=a)
 if not i:a['background']='minecraft:gui/advancements/backgrounds/adventure'
 else:dest['parent']='seuraid:'+ns+'/a%02d'%(0 if i in(1,5,9)else i-1)
 p=root/(ident+'.json');p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(dest,ensure_ascii=False,indent=1),encoding='utf8')
 entries.append((ident,check,title,desc))
tab('enter','初入九龙湖','compass','失联后的第七个夜晚，找到金台。')
for name,desc,c,icn in [('钟声之外','完成一次撤离','s.wins>0','clock'),('银扣的秘密','成功带回第一次翻找记录','b.books>0','barrel'),('低头看看','取回第一次露天发现','b.delivered>0','apple'),('刚好放得下','取得后勤赠送的 2×2 安全箱','s.caseTier>=1','ender_chest'),('借过一下','乘校车后成功撤离','!b.stations.isEmpty()','minecart'),('选课结束','升至 9 级，解锁九门课','s.lv>=9','book'),('新的住址','完成钥匙核验','b.done.contains("m02")','tripwire_hook'),('第一晚','读完第一章','b.done.contains("m08")','writable_book'),('有些事会留下','带着失败记录再次出发并撤离','s.failures>0&&s.wins>0','heart_of_the_sea'),('失踪的班级','完成第二章','b.done.contains("m16")','spyglass'),('没有第九站','完成第三章','b.done.contains("m24")','recovery_compass')]:put(name,desc,c,icn)
tab('roads','穿校而过','map','七座出入口，八个行进方向。')
for i,name in enumerate('橘园 东门 南门 北门 钟山书院 梅园 兰园'.split()):put(name+'的晚风','从'+name+'完成撤离',f'b.exits[{i}]>0')
put('走完一圈','完成四条路线共八个方向的常规撤离','Arrays.stream(b.runs).allMatch(n->n>0)','recovery_compass')
for i,t in [(5,'借一把钥匙'),(20,'楼层索引'),(35,'熟悉的拐角')]:put(t,f'实地走访 {i} 个房间',f'b.places.size()>={i}','oak_door')
tab('found','拾光册','amethyst_shard','每件新带出的物资都会留下记录。')
for i,t in [(8,'鼓起来的口袋'),(30,'另一个抽屉'),(80,'无所不包'),(160,'开馆日')]:put(t,f'拾光册点亮 {i} 件物资',f'found(0,prizes.length)>={i}')
for i,t in [(5,'找零'),(50,'没有失主'),(120,'谁落下的'),(200,'露天考古学家')]:put(t,f'撤离局累计拾取 {i} 件散落物',f'b.delivered>={i}','bundle')
for i,t in [(40,'金扣变灰'),(150,'总有新抽屉'),(400,'一箱一世界')]:put(t,f'撤离局搜过 {i} 个不同容器点位',f'b.looted.size()>={i}','chest')
tab('combat','校园考验','shield','取得四座场馆的普通章与金章。')
for typ,prefix in [('seals','初次'),('advanced','金章')]:
 for i,t in enumerate(['闭馆之后','只选正确的','湖面如镜','最后一圈']):put(prefix+' · '+t,'撤离结算时取得'+['图书馆','纪忠楼','九曲桥','体育馆'][i]+prefix+'章',f's.{typ}[{i}]>0',['book','feather','prismarine_shard','golden_boots'][i])
for n,t in [(10,'铃响十回'),(80,'别怕影子'),(240,'夜班守门人')]:put(t,f'成功撤离的行动中累计驱散 {n} 只异怪',f'b.guardCount>={n}','bell')
tab('echo','异常记录','echo_shard','给无法解释的现象编号。')
for i,t in enumerate(['抓住星光','潮声留影']):put(t,'首次成功完成'+['穹顶来信','九曲回潮'][i],f's.opWins[{i}]>0')
put('谁在写字','在纪忠楼发现巨翼掠过的前兆','b.dragon>0','feather',True)
put('举一反三','三次记录纪忠楼上空的异常','b.dragon>=3','dragon_breath',True)
for i,t in enumerate(['初弦星图','毕业星象仪','第12909封信','返潮样片','九曲水纹玻璃','潮声放映机']):put(t,'获得行动奖品「'+t+'」',f's.gallery[{118+i}]','nautilus_shell',i in(2,5))
put('第一个样本','带回一件异常遗物','b.samples>0','end_crystal')
tab('memory','百年校史','writable_book','循校史道路拓印，在旧物中认识东大。')
for i,t in enumerate(['三江','两江','南高','南工']):put(t+'旧印','完成第 '+str(i+1)+' 次路碑拓印',f's.road>={i+1}||s.gallery[115]','feather')
for i,t in [(1,'第一件档案'),(5,'案卷成册'),(12,'二十年前'),(20,'止于至善')]:put(t,f'带出 {i} 件不同的周年藏品',f'found(96,116)>={i}','book')
for i,t in enumerate(['三江筹学笺','吴健雄光谱卡','六朝松纪念章']):put(t,'收藏「'+t+'」',f's.gallery[{[96,102,113][i]}]','gold_nugget')
tab('home','留守者公寓','blue_bed','打开房门，一件件填满属于你的房间。')
for i,t in enumerate(['搬进来吧','多一盏灯','一墙之隔','长夜有家']):put(t,'建成第 '+str(i+1)+' 阶公寓',f'homeStage()>={i+1}')
for n,t in [(1,'玻璃之后'),(4,'一整排'),(8,'私人展览'),(16,'珍藏满室')]:put(t,f'同时陈列 {n} 件实物',f'homeExhibits()>={n}','item_frame')
for n,t in [(1,'一顿夜宵'),(10,'认真过日子'),(30,'属于自己的答案')]:put(t,f'完成至少 {n} 项校园支线',f'completedType(2)>={n}','lantern')
tab('hard','压铃挑战','clock','带着额外限制平安回去。')
for field,n,t,desc in [('quiet',1,'悄悄走过','不击杀'),('quiet',10,'没惊动谁','不击杀'),('unhurt',1,'衣角未湿','无伤'),('unhurt',10,'毫发无损','无伤'),('late',1,'铃声里','最后三十秒'),('fast',1,'赶上下一节','前十分钟'),('walks',20,'一步一步','不坐校车'),('perfect',5,'绝境逢生','极限难度')]:put(t,desc+'撤离 '+str(n)+' 次',f'b.{field}>={n}')
for n,t in [(3,'三连胜'),(7,'一周平安'),(15,'稳稳当当')]:put(t,f'完成 {n} 连续撤离',f's.record>={n}','golden_apple')
tab('ties','八方来信','name_tag','记住那些替你亮着灯的人。')
for i,t in enumerate('校卫队 科研联合组 校医院 后勤保障组 学生自治会 校史档案组 地下交易网络 未知组织'.split()):put(t+'的朋友','在'+t+'达到可靠声望',f'rank({i})>=2')
put('回信已寄出','作出一次分支抉择','!b.decisions.isEmpty()','feather')
put('八方会签','各方委托均完成三项','careerTier()==8','paper')
put('联合保管人','完成联合保管委托','s.book.done.contains("joint")','ender_chest')
tab('tales','校园传说','note_block','短短二十分钟，也能遇见有意思的事。')
for i,t in enumerate(['今天也没迟到','跑完就回家','百团新生','快递到了','请再唱一首','前排有人吗','书脊上的字','谁的准考证','阿姨留了灯','车棚有回声','盘点结束']):put(t,'完成「'+['早八危机','还差一次跑操','百团大战','快递到件','毕业歌会返场','期末周占座','书脊上的暗号','找回准考证','食堂留灯','拆下车铃','橘园盘点'][i]+'」并撤离',f'b.events[{i}]>0','note_block',i>=6)
assert [len(a) for a in tabs]==[12]*10
P('Honors.inc').write_text('''
Set<String> honored=new HashSet<>();int nextMedal;
int completedType(int t){int n=0;for(Quest q:stories)if(q.category==t&&s.book.done.contains(q.id))n++;return n;}
void honor(String n,boolean condition){
 if(!condition||honored.contains(n))return;
 var a=server.getAdvancements().get(key("seuraid:"+n));
 if(a==null)return;
 var list=p.getAdvancements();
 if(list.getOrStartProgress(a).isDone()){honored.add(n);return;}
 boolean root=n.endsWith("/a00");
 if(!root&&(tick<nextMedal||post!=null||study!=null||sheet!=null||p.containerMenu!=p.inventoryMenu))return;
 if(list.award(a,"mark")){honored.add(n);if(!root)nextMedal=tick+80;}
}
void medalTick(){var b=s.book;
'''+''.join(' honor("'+n+'",'+test+');\n' for tab in tabs for n,test,*_ in tab)+'}\n',encoding='utf8')
P('medals.json').write_text(json.dumps([row for a in tabs for row in a],ensure_ascii=False),encoding='utf8')

