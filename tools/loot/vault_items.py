"""Build the campus vault loot and its original 16 px sprites.

After catalog20.py and laptop_art.py, run python tools/loot/vault_items.py.
Use --check to verify without writing. Only this expansion's rows are managed.
"""
import argparse
import csv
import io
import json

from PIL import Image, ImageDraw

from laptop_art import ASSETS, GUIDE, RES, encoded, png


# id, title, grade, single-item resale, width, height, group, story
ITEMS = (
    (292, '纪忠楼监考袖章', 2, 280, 1, 1, '文体用品',
     '金线绣着一只钟。指针永远停在交卷前五分钟。'),
    (293, '停课通知底联', 3, 860, 1, 2, '文书资料',
     '复写纸印了两遍。好消息是明天停课，坏消息是明天补课。'),
    (294, '校车首班调度表', 4, 2210, 2, 1, '文书资料',
     '南门那一栏多停了两分钟。司机在等跑丢一只鞋的新生。'),
    (295, '恰好六十分的答卷', 5, 6880, 1, 2, '文书资料',
     '卷尾那一分旁写着“图画得好”。图是九曲桥。'),

    (296, '校印保管牌', 2, 320, 1, 1, '票券钥匙',
     '蓝瓷牌的边缘磕出一弯月牙，大小刚好能嵌进柜门的凹槽。'),
    (297, '九龙湖通宵钥匙', 3, 990, 1, 1, '纪念收藏',
     '挂牌写着“最后一个走的同学请关灯”。灯还亮着。'),
    (298, '校庆典礼指挥棒', 4, 2980, 1, 2, '文体用品',
     '轻敲三下，焦廷标馆空荡荡的后台传来了翻谱声。'),
    (299, '图书馆奠基银铲', 5, 9760, 2, 2, '纪念收藏',
     '铲面刻着图书馆的轮廓，天窗里还嵌着一粒九龙湖的砂。'),

    (300, '推免复试便签', 2, 330, 1, 1, '文书资料',
     '正面是七种自我介绍，背面只有一句“过了，梅园请客”。'),
    (301, '四号床限定手柄', 3, 940, 2, 1, '数码电子',
     '开始键磨白了。最后一次联机，四个人都没按退出。'),
    (302, '百团交接旗', 4, 2340, 1, 2, '纪念收藏',
     '历届会长都在背面签了名，最下面一行还留着空。'),
    (303, '单程登机牌', 3, 770, 1, 1, '票券钥匙',
     '去机场前又绕了一趟九曲桥。票根上夹着一片梧桐。'),
    (304, '论文终稿硬盘', 3, 1080, 1, 2, '数码电子',
     '外壳贴了七层“终稿”。最底下那张写着“今年一定”。'),
    (305, '留守者的空白毕业证', 5, 7440, 2, 1, '异常遗物',
     '日期是明天。姓名栏还空着，证件照却和你一模一样。'),

    (306, '精密游标卡尺', 2, 400, 1, 2, '工程材料',
     '卡爪停在三毫米。课设小车离通过验收就差这么多。'),
    (307, 'FPGA 开发板', 3, 1270, 2, 2, '工程材料',
     '拨到最后一档，八盏小灯依次亮起，模仿夜班校车报站。'),
    (308, '示波器', 4, 3380, 2, 3, '工程材料',
     '两根探头都悬在空中，屏上却跳着下课铃的波形。'),
    (309, '工程样片', 4, 1580, 1, 1, '工程材料',
     '封装盒上的手写编号已经排到三位数。终于有一枚能亮了。'),
    (310, '未公开的流片成果', 5, 7190, 1, 1, '工程材料',
     '显微镜下，芯片一角藏着一座连栏杆都有的九曲桥。'),

    (311, '尚未发生的毕业合照', 5, 9890, 2, 2, '异常遗物',
     '照片里有所有人。包括正在查看照片的你。'),
    (312, '迷你机要文件箱', 3, 950, 1, 1, '纪念收藏',
     '铜扣只有米粒大，按下去照样“咔哒”一声。'),
    (313, '迷你校级保密柜', 4, 2420, 1, 1, '纪念收藏',
     '小转盘背面刻着一圈年份，第一格是 1902。'),
    (314, '迷你毕业生行李箱', 3, 1120, 1, 1, '纪念收藏',
     '箱底贴着一张返校车票。日期那栏写着“随时”。'),
    (315, '迷你科研仪器箱', 4, 2380, 1, 1, '纪念收藏',
     '防震棉里嵌了一把更小的游标卡尺。'),
    (316, '迷你第十三号柜', 4, 3130, 1, 1, '纪念收藏',
     '关灯以后，柜门上的数字还会亮一会儿。'),
    (317, '封存科研仪器箱', 3, 0, 3, 3, '工程材料',
     '封签完整。里面传来一声金属轻响。成功撤离后自动拆封。'),
)
SOURCES = ('机要文件箱', '校级保密柜', '毕业生行李箱', '科研仪器箱', '第十三号柜')
OWNERS = ('保研学长', '游戏室友', '社团前会长', '出国学生', '延毕研究生', '神秘留守者')


def guide_fields(num):
    if 292 <= num <= 295:
        return SOURCES[0], '', '机要文件箱专属'
    if 296 <= num <= 299:
        return SOURCES[1], '', '校级保密柜专属'
    if 300 <= num <= 305:
        return SOURCES[2], '', f'箱主为{OWNERS[num-300]}'
    if 306 <= num <= 310:
        return SOURCES[3], '封存科研仪器箱', '可现场搜索，也可整箱带出'
    if num == 311:
        return SOURCES[4], '', '异常柜限定'
    if 312 <= num <= 316:
        return SOURCES[num-312], '', '迷你模型，可在公寓陈列，批售保留'
    if num == 317:
        return SOURCES[3], '', '潜行右键整箱带走，不可保护或出售，成功撤离自动拆封，不计入拾光册'
    raise ValueError(num)


def catalog():
    raw = (RES / 'prizes.json').read_bytes()
    catalog = json.loads(raw)
    assert len(catalog) >= 292, 'Generate 2.1.1 laptop_art.py entries first'
    assert all(p['id'] == i for i, p in enumerate(catalog))
    style = {p['t']: (p['tier'], p['color']) for p in catalog[:280]}
    assert [row[0] for row in ITEMS] == list(range(292, 318))
    data, labels = [], []
    for num, name, t, price, w, h, group, story in ITEMS:
        tier, color = style[t]
        area = w*h
        assert 0 < max(w, h) <= 3 and (area <= 6 or num == 317 and area == 9)
        data.append(dict(id=num, name=name, story=story, t=t, price=price,
                         base='prismarine_shard', color=color, tier=tier,
                         group=group, food=0, width=w, height=h))
        labels.append([num, name, group, tier, f'{w}×{h}', area, price,
                       round(price/area, 2), '', '', *guide_fields(num), story])

    if len(catalog) == 292:
        end = raw.rindex(b']')
        raw = raw[:end] + b',' + encoded(data)[1:-1] + raw[end:]
    elif catalog[292:318] != data:
        raise ValueError('Conflicting prize IDs 292–317')

    guide = GUIDE.read_bytes()
    buf = io.StringIO(newline='')
    csv.writer(buf).writerows(labels)
    records = list(csv.reader(io.StringIO(guide.decode('utf-8-sig'))))
    if len(records) == 293 and records[-1][0] == '291':
        assert guide.endswith(b'\n')
        guide += buf.getvalue().encode('utf-8')
    elif records[293:319] != list(csv.reader(io.StringIO(buf.getvalue()))):
        raise ValueError('Conflicting guide entries 292–317')
    assert json.loads(raw)[292:318] == data
    return {RES / 'prizes.json': raw, GUIDE: guide}


# Pixel grids below describe the original sprites directly. All are drawn on
# the native item lattice without filtering or scaling other assets.
PALETTE = {
    'K': '#0b172e', 'D': '#1e3151', 'N': '#18447e', 'B': '#297cca',
    'S': '#8199b3', 'L': '#b4d4e5', 'W': '#f4ffff', 'C': '#6ae6ed',
    'j': '#115368', 'J': '#12a999', 'M': '#79f8bc', 'o': '#753b31',
    'O': '#c46732', 'G': '#ffb538', 'Y': '#ffe99c', 'I': '#fffae7',
    'T': '#cfac79', 'A': '#9b7155', 'R': '#df3838', 'r': '#821f37',
    'P': '#ff9784', 'V': '#552c7c', 'v': '#9954d8', 'H': '#e4acff',
}


def sprite(num):
    pixels = {}

    def point(x, y, color):
        assert 1 <= x <= 14 and 1 <= y <= 14, (num, x, y)
        if color == '.':
            pixels.pop((x, y), None)
        else:
            pixels[x, y] = color

    def stamp(x, y, *rows):
        for j, row in enumerate(rows):
            for i, color in enumerate(row):
                if color != ' ':
                    point(x+i, y+j, color)

    def rect(x1, y1, x2, y2, shade):
        for x in range(x1, x2+1):
            for y in range(y1, y2+1):
                point(x, y, shade)

    def glint(x, y):
        stamp(x-1, y-1, ' W ', 'YWY', ' W ')

    if num == 292:  # Red armband, gold braid, clock with one minute left.
        stamp(2, 2,
              ' ooAAAAAAoo ', 'oTrrrrrrrroA', 'PYYYYYYYYYGO',
              'PRRROGGORRRr', 'PRROGIIGORRr', 'PRRGIKKIGRRr',
              'PRRGIIKIGRRr', 'PRROGIIGORRr', 'PRRROGGORRRr',
              'PRRRRRRRRRRr', 'YYYYYYYYYYGO', 'rRRRRRRRRRro',
              ' oorrorrroo ')
    elif num == 293:  # Carbon copy with a torn margin.
        stamp(4, 3,
              'LLLLLLSSS', 'LBBBBBBBS', 'LNNBBBBBS', 'LNNNNNBBS',
              'LBBBBBBBS', 'LBNNNNBBS', 'LBBBBBBBS', 'LNNBNNNBS',
              'LBBBBBBBS', 'LNNNNNNBS', 'LBBBBBBBS', 'SNNSNNSNS')
        stamp(2, 1,
              'WWWWWWW  ', 'WSIIIIWLT', 'WINNNIWTT', 'WSIIIIIIT',
              'WICCCCIIT', 'WSIIIIWIT', 'WISSSSIIT', 'WSIIISWIT',
              'WIIIIRRRT', 'WSIIIRIRT', 'WIIIIRRRT', 'LTSTTTTST')
        rect(1, 3, 2, 3, 'G')
        rect(1, 5, 2, 5, 'O')
    elif num == 294:  # Folding timetable and a miniature bus stop diagram.
        stamp(1, 3,
              ' WWLLLLWWLLLL ', 'WBBBNNBBNNBBBL', 'WICCCCTICCCCTL',
              'WIIISIYIIISITL', 'WNNNSNNNNNSITL', 'WIYCSICITISITL',
              'WIYCSICITISITL', 'WSSSSSSSSSSSTL', 'WIIIIITIIIIITL',
              'LTYYTTYYTTYYTA')
        stamp(8, 7, ' YYYYG ', 'YGCCNGO', 'YGLLBGO', 'YGGGGGO', 'OWGOOWO', ' D  D  ')
        point(2, 7, 'R')
        point(6, 7, 'R')
    elif num == 295:  # Oversized red "60" mark and the pupil's bridge sketch.
        stamp(3, 1,
              'WWWWWWWWSS', 'WLSLSSLLWW', 'WIITIIIITL',
              'WIIIIIIIIL', 'WIIIIIIIIL', 'WIIIIIIIIL', 'WIIIIIIIIL',
              'WIIIIIIIIL', 'WIIIIIIIIL', 'WISSSIILIL',
              'WIIILLIILR', 'WINNNIIRRL', 'WIJIJNJRTL', 'LTYYTYYTTA')
        stamp(4, 4, ' RR RRR ', 'R   R R ', 'RRR R R ', 'R R R R ', 'RRR RRR ')
        stamp(10, 10, '   R', '  R ', 'RR  ')
        glint(12, 2)
    elif num == 296:  # Cobalt enamel token and brass eyelet.
        stamp(3, 1,
              '   YYG    ', '  YG OG   ', '  YG GO   ', '  OGGGO   ',
              ' YYYYYYYG ', 'YGCBBBCBGO', 'YCBNNNNBGO', 'YBNNYGNBGO',
              'YBNGYGGNGO', 'YBNNYGNBGO', 'YBNNYYNBGO', ' OGNNNNGO ',
              '  OGYGGO  ', '    OO    ')
        point(4, 6, 'W')
    elif num == 297:  # Crescent-shaped key bow on a cobalt cord.
        stamp(1, 1,
              '  BB       YY ', ' B  B    YY   ', '  B  B  YG  G ',
              '   B  BYGO  GG', '    B BOOGGGGO', '     BBYGGOOO ',
              '      YGO     ', '     YGO      ', '    YGO       ',
              '   YGOGO      ', '  YGO  O      ', ' YGOGO        ',
              'YGO O         ', 'OO            ')
        glint(8, 3)
    elif num == 298:  # Ivory conductor's baton with red lanyard.
        stamp(1, 1,
              '             W', '            WL', '           WL ',
              '          WL  ', '         WL   ', '        WL    ',
              '       WL     ', '      YG      ', '     GGO      ',
              '    NDY RRR   ', '   BNDRR  R   ', '  BND R  R    ',
              ' YGO   RR     ', ' OO           ')
        glint(10, 5)
    elif num == 299:  # Ceremonial silver trowel with a library colonnade.
        stamp(1, 1,
              '           GGO', '          GRAO', '         GrrO ',
              '        YoRO  ', '       YGGo   ', '   WS  GLG    ',
              '  LWWLLS G    ', '  WWCCWSL     ', ' LWBWBBWWS    ',
              ' WLNLNNLWLS   ', 'WLBBBBBLLS    ', 'WLLLLLSSS     ',
              'WLLSSS        ', 'LSS           ')
        glint(5, 6)
    elif num == 300:  # A yellow note pinched by a paperclip, with a line of ticks.
        stamp(2, 2,
              '   WLL      ', 'YYWGGGSYYYYG', 'GIWYWOSIIIIY',
              'GIWLWSYIIIIY', 'GIILLYIIGGGY', 'GIYYYYYYYYYG',
              'GIBBBBBBIYYG', 'GIYYYYYYYJYG', 'GIBBBBYMJJYG',
              'GIYYYYYJJYOG', 'GIYYYGGGGOO ', 'GOOOOOGGOO  ')
    elif num == 301:  # Asymmetric thumbstick caps and coloured A/B buttons.
        stamp(1, 3,
              '  LLL    LLL  ', ' WLLLWWWWLLLW ', 'WCLDCLLLLCVCWL',
              'LLDKDLSSTrLRLL', 'LLLDLSCCSLGLLL', 'LCBBLNJJNLBBCL',
              'LCNNBLSLLBNNSL', 'LSNNLS..SLNNLS', 'LBLS      SLBL',
              'SBL        LBS', 'SS          SS')
    elif num == 302:  # A swallow-tail flag with hand-stitched gold trim.
        stamp(2, 1,
              ' Y          ', 'GYGRPPPRrr  ', ' OYRRYRRPPPr', ' GWGYYGRRRGG',
              ' OYYIYYRRGO ', ' GGRYGRrO   ', ' OYRRRRGGo  ', ' GYGGrrrrRGG',
              ' OYYYGGGGRRr', ' G     rrrr ', ' O          ', ' G          ',
              ' O          ', ' G          ')
    elif num == 303:  # A boarding pass, plane and clipped-off ticket stub.
        stamp(1, 3,
              'NNNNNNNNNBNNNN', 'BBBBBBBBBCBBBB', 'WIIINIIIISTYYL',
              'WIIINNIIISTYYL', 'WNNNNNNNNTTYTL', ' WWINNIIISYYT ',
              'WIIINIIIISWTYL', 'WIIIIIIIISYYTL', 'WDIDDDIDISSBBL',
              'WIIIIIIIISTYYL', 'LLLSLLLLLSLLLS')
        point(11, 6, 'R')
        point(12, 6, 'R')
    elif num == 304:  # Portable disk with stacked revision labels, one curled up.
        stamp(3, 1,
              ' SSSSSSSS ', 'SLDDDDDDDS', 'LCBBBNCNND', 'LNNBNNNNND',
              'LIYYYYYGSD', 'LGTAAAAAOD', 'L GIIIIIID', 'L LGTTTTTD',
              'LWYYYYYYID', 'LWRRRRRYID', 'LWIIIIITYD', 'LNNNNNNNND',
              'LCNDDDDMND', 'SDDDDDDDDS')
        rect(4, 8, 4, 8, 'C')
    elif num == 305:  # Diploma with a missing line and a silhouette.
        stamp(1, 3,
              'rRPPPPPRPPPPPr', 'RGYYYYYYYYYYGr', 'RYIYGGGGGGIIYr',
              'RYIIIIIIIIIYYr', 'RYINGNIIIIIIYr', 'RYINNNIILLIIYr',
              'RYINNNSIIIIYYr', 'RYIIIISIRRRYYr', 'RYIISSSIRIRYYr',
              'rGGYYYYYRRRGGr', 'orrrrrrrrrrrro')
        stamp(3, 6, 'CCC', 'CBC', 'CNC', 'NBN')
        glint(12, 3)
    elif num == 306:  # Caliper with opposing jaws and a brass slider.
        stamp(1, 2,
              '  W   W       ', ' WL   LW      ', ' WL   LWGO    ',
              'WWWWWWWWWWWWWW', 'LSDLDGYYGSDLDL', 'LLSSSOGGOSSSSS',
              ' WL   LW      ', ' WL   LW      ', ' WL   LW      ',
              '  W   W       ', '  L   L       ')
    elif num == 307:  # FPGA board with exposed I/O pins and an FPGA in a QFP.
        stamp(1, 2,
              'YJGGGGGGGGGGGJ', 'WJDDDDDDDDDDDJ', 'JMDJJGJGJMJJKj',
              'LWMYGSGSGYJMJj', 'SWJGDDDDDGOMGj', 'LWSSDBDBDSJMJj',
              'SWJGDDDLDGJMSj', 'LWSSDDDDDSJMjM', 'JMMYGSGSGYJMKj',
              'JMJJMJMGJJMGJj', 'WGOGGOOOOGOOJG', 'GDDDDDDDDDDDDj',
              'jMMMMMMMMMMMjJ')
    elif num == 308:  # A two-channel scope with a floating trigger trace.
        stamp(1, 2,
              '  DDDDDDDDDD  ', '  D        D  ', 'WWWWWWWWWWWLLL',
              'LNNNNNNNNLSSSL', 'LDjDjDjDjLWYDL', 'LCjDCDjDCLSDSL',
              'LDCCDCDCDLWBDL', 'LDjDjCCDjLSDSL', 'LDGGGGGGDLWGSL',
              'LDDDDDDDDLSSSL', 'LWWLLLLLLLSSSS', 'SDDSSDSSDSSSSS',
              ' DD        DD ')
    elif num == 309:  # Engineering sample under a stepped copper heat spreader.
        stamp(2, 2,
              ' GOGOGOGOGO ', 'GLSSSSSSSLSG', 'OLNNNNNNNNSO',
              'GSNYGYYYONSG', 'OSNGOYYYGNSO', 'GSNYYYGYONSG',
              'OSNYYGWYONSO', 'GSNGGOOOONSG', 'OSNOOOOONNSO',
              'GSNNNNNNNNSG', 'OLSSSSSSSLSO', ' OGOGOGOGOG ')
        glint(10, 4)
    elif num == 310:  # Iridescent wafer, broken gold dies and a red fiducial.
        stamp(1, 1,
              '    WWWLLS    ', '  WWLLCCCCHH  ', ' WCLLBCCHHHvH ',
              ' WBCBNBBvHvVN ', 'LCCYGGGOGGOVVD', 'LCBGWYYOYGGVVD',
              'CBBOGOOOOYOvVI', 'LBvGYGYOGYGVID', 'SHvOYGGOGOOIDD',
              'SVVGOOOOGGYIDD', ' SVVHvvvvIIIW ', ' HvVvHYPPRRRR ',
              '   HHPROOOOR  ', '    RRrRRr    ')
        glint(10, 3)
        glint(3, 10)
    elif num == 311:  # Ghost group photograph. The tallest person is a cutout.
        stamp(1, 1,
              'WWWWWWWWWWWWWL', 'WBBBBCCBBBBBBS', 'WCCCLWWLLCCCCS',
              'WBCLWWWWLLLCBS', 'WKKKKrrKKKKKKS', 'WNTTNrWrNTTNNS',
              'WAPPNWrrNPPANS', 'WNKKNDWWDKKKNS', 'WKIWKWKKWKWIKS',
              'WKGGKWRRWKGGKS', 'WKDKKWKKWKDKKS', 'WIIIIIIIIIIIIS',
              'WIIIIIIIIRRIIS', 'LLLLLLLLLLLLLS')
    elif num == 312:  # University blue case, brass clasps and gilt auditorium.
        stamp(1, 2,
              '     GGGG     ', '    GS  SG    ', ' CBBBWWWWBBBC ',
              'CBNNNNGGNNNNNB', 'BNNNNGYYGNNNNN', 'BNNNOOYYOONNNN',
              'BNDNGNGGNGNDNN', 'DYGNYYYYYYNGYD', 'DYODDDDDDDDOYD',
              'BODNNNNNNNNDON', 'BDNNNNNNNNNNDN', 'SSDNNNNNNNNDSS')
    elif num == 313:  # Ivory safe with emblem, side lever and an inset dial.
        stamp(2, 1,
              ' WWWWWWWWWL ', 'WLLYLLLLYTLS', 'WSSSSSSSSSTS',
              'WSIINNYIISTS', 'WSIIYGYIISTS', 'WSIIIIIIISTS', 'WSIIGGGIISTS',
              'WSIGWYGOISDS', 'WSIGYDrOISDS', 'WSIGOOGOIDDS', 'WSIIIOIIISTS',
              'WSSSSSSSSSTS', 'LTTTTTTTTTTS', ' DD      DD ')
    elif num == 314:  # Burgundy case with leather straps and travel stickers.
        stamp(2, 1,
              '    LSSS    ', '    D  D    ', '    L  L    ', ' OPRRRRRRRO ',
              'PRTORRRROTRr', 'RoAOYRRRAARr', 'ROAOYYRRAAor', 'RGYoRRRRGYrr',
              'RGOorrRRGOCr', 'RTOoRRROCWWr', 'RTOoRRRROCor', 'oOOorrrrOOoo',
              ' DDRooooRDD ', ' DD      DD ')
    elif num == 315:  # Shockproof flight case. Yellow atom and edge guards.
        stamp(1, 3,
              ' SLLSSSSSSLLS ', 'LSGDDDDDDDDGSL', 'LKSDGDDGGDDSSL',
              'SDDDDGGOODDDDS', 'SDDGOOYYOGGDDS', 'KDGDDGGGGDDGDK',
              'LDGGOODDOOGGDL', 'SKSDDDDDDDDSKS', 'SGYLLGGGGLLYGS',
              'SKODDGGGGDDOKS', 'LSSDDDKKDDSSSL', ' DDDDDDDDDDDD ')
    elif num == 316:  # Locker with a 1 and 3 stencil.
        stamp(3, 1,
              'LLLLLLLLLS', 'LjjjjjjjDS', 'LjJJJJJJDS',
              'LYYYYYYYTS', 'LYDYDDDYTS', 'LYDYYYDYTS', 'LYDYDDDYTS',
              'LYDYYYDYTS', 'LYDYDDDYTS', 'LjJJJJJJDS',
              'LjJJJJTGDS', 'LjJJJJODDS', 'LjJJJJJJDS', 'SDDDDDDDDS')
    elif num == 317:  # Full-size sealed cargo with a numbered red tamper strip.
        stamp(1, 1,
              '    SLLLLS    ', '    D    D    ', 'WLSLLSSSSSLLSW',
              'LSDDDDDDDDDDSL', 'SDGGKKDDKKGGDS', 'DLGGKKDDKKGGLD',
              'DKDSDDDSSDSDKD', 'WRRPRRRPRRPRRW', 'rRRPPWPPWPPPRr',
              'WDDSDDDSSDSDDW', 'SKDGGGGGGGGDKS', 'SKDGGDDGGDDDKS',
              'LSSDDDDDDDDSSL', 'WLLSLLLLLLSLLW')
    else:
        raise ValueError(num)

    # One-pixel ink silhouette leaves tiny hardware crisp on both slot colours.
    im = Image.new('RGBA', (16, 16))
    draw = ImageDraw.Draw(im)
    for x, y in pixels:
        draw.point([(x-1, y), (x+1, y), (x, y-1), (x, y+1)], fill=PALETTE['K'])
    for pos, color in pixels.items():
        draw.point(pos, fill=PALETTE[color])
    return im


def assets():
    files = catalog()
    seen = set()
    for num, *_ in ITEMS:
        model = f'seuraid:item/p{num}'
        item = dict(model=dict(type='minecraft:model', model=model))
        faces = dict(parent='minecraft:item/generated', textures=dict(layer0=model))
        icon = sprite(num)
        assert icon.size == (16, 16) and icon.getbbox() and icon.tobytes() not in seen
        seen.add(icon.tobytes())
        files[ASSETS / f'items/p{num}.json'] = encoded(item)
        files[ASSETS / f'models/item/p{num}.json'] = encoded(faces)
        files[ASSETS / f'textures/item/p{num}.png'] = png(icon)
    return files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    files = assets()
    changes = [path for path, data in files.items() if not path.exists() or path.read_bytes() != data]
    if args.check and changes:
        raise SystemExit(f'Asset mismatch: {changes}')
    for path in changes:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(files[path])
    print(f'Validated {len(ITEMS)} vault items, {len(changes)} changed files.')


if __name__ == '__main__':
    main()
