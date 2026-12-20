"""Build and validate SEU Bell v2/3.1 core data schemas:
- res/catalog.json          (126 collectibles + consumables + keycards + trade parts + 0..317 legacy migration)
- res/containers.json       (T0..T3 10 container families + graduate suitcase rules & drop curves)
- res/keycard_rooms.json    (10 locked keycard rooms anchored to real res/jiulong.json coordinates)
- res/contacts_economy.json (8 contacts gifting, affinity tiers, keycard exchange & story unlocks)

Run:
    python -B tools/loot/build_catalog_v2.py
    python -B tools/loot/build_catalog_v2.py --check
"""
from __future__ import annotations

import argparse
import json
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "res"

TIERS = {
    0: ("实用", "#d7e4f1"),
    1: ("精选", "#70e5a1"),
    2: ("稀有", "#54bcff"),
    3: ("珍藏", "#d4a1ff"),
    4: ("传说", "#ffc85d"),
    5: ("至宝", "#ff5a5f"),
    6: ("秘宝", "#ff2e93"),
}

SERIES_META = {
    "life_cats": {"name": "梅桃橘兰 · 校园烟火与猫", "order": 1, "favContact": 3},
    "club_stage": {"name": "焦廷标与赛场 · 社团与青春星光", "order": 2, "favContact": 4},
    "hardcore_eng": {"name": "硬核工科 · 电子、机械与超算", "order": 3, "favContact": 1},
    "century_hist": {"name": "百年文脉 · 校史与建筑藏品", "order": 4, "favContact": 5},
    "bell_anomaly": {"name": "铃响异常 · 校园怪谈与时空造物", "order": 5, "favContact": 7},
    "miniatures": {"name": "匠心微缩 & 纪念秘宝", "order": 6, "favContact": 6},
}

# Set completion bonuses (non-punitive cosmetic / prestige rewards)
COLLECTION_SETS = [
    {"id": "four_gardens_badges", "name": "四园珐琅套章", "series": "life_cats", "reward": "解锁公寓墙饰「四园木框画」"},
    {"id": "campus_cats_4", "name": "九龙湖猫猫四连拍", "series": "life_cats", "reward": "解锁客厅书桌「校园猫窝摆件」"},
    {"id": "club_emblems_4", "name": "四大社团器物徽章", "series": "club_stage", "reward": "解锁小满隐藏来信《百团散场后》"},
    {"id": "steam_boxes_3", "name": "校园 Steam 实体三部曲", "series": "hardcore_eng", "reward": "解锁书房陈设「复古主机卡带架」"},
    {"id": "four_eras_cards", "name": "四校沿革铜版明信片", "series": "century_hist", "reward": "解锁沈苇隐藏来信《四牌楼来电》"},
    {"id": "anomaly_low_set", "name": "异常怪谈初探集", "series": "bell_anomaly", "reward": "解锁第九席「异象微光台灯」"},
    {"id": "vault_minis_5", "name": "五款可开合微缩箱柜", "series": "miniatures", "reward": "解锁成就「掌中九龙湖」与公寓全箱共振"},
    {"id": "prestige_pillars", "name": "九龙湖镇馆奇珍录", "series": "bell_anomaly", "reward": "授予「至善策展人」金色荣誉铭牌"},
]

# Helper for concise item rows
# Collectibles: (key, legacyId, name, series, setId, tier, w, h, price, displayMode, questGroups, favContacts, pools, flags, story)
COLLECTIBLES_RAW = [
    # --- 谱系一：梅桃橘兰 · 校园烟火与猫 (22) ---
    ("c001_plum_badge", 271, "梅园青梅珐琅徽章", "life_cats", "four_gardens_badges", 1, 1, 1, 85, "2d_corkboard", ["food"], [3], ["wardrobe", "express"], [], "镀铜梅枝浮雕配青绿烤漆，背刻梅园序号。"),
    ("c002_peach_badge", None, "桃园桃花珐琅徽章", "life_cats", "four_gardens_badges", 1, 1, 1, 85, "2d_corkboard", ["food"], [3], ["wardrobe", "express"], [], "粉白渐变珐琅桃花配单车轮辐纹。"),
    ("c003_orange_badge", None, "橘园金橘珐琅徽章", "life_cats", "four_gardens_badges", 1, 1, 1, 85, "2d_corkboard", ["dorm"], [3], ["wardrobe", "express"], [], "亮橙立体橘瓣徽章，边缘有一处俏皮缺口。"),
    ("c004_orchid_badge", None, "兰园幽兰珐琅徽章", "life_cats", "four_gardens_badges", 1, 1, 1, 85, "2d_corkboard", ["dorm"], [3], ["wardrobe", "express"], [], "靛蓝素兰叶片造型，背面带金属别针。"),
    ("c005_canteen_clip", 7, "老食堂复古铝制饭票夹", "life_cats", "", 1, 1, 1, 110, "2d_corkboard", ["food"], [3], ["wardrobe", "loose_hi"], [], "银白铝夹内夹着三张盖了红戳的旧年饭票。"),
    ("c006_gate_keychain", 266, "东大老校门铜制钥匙扣", "life_cats", "", 1, 1, 1, 95, "2d_corkboard", ["dorm"], [0, 3], ["wardrobe", "express"], [], "沉甸甸的黄铜浮雕大礼堂穹顶牌。"),
    ("c007_sakura_tumbler", 8, "梅园春樱热变色随行杯", "life_cats", "", 2, 1, 2, 340, "2d_corkboard", ["food"], [3], ["loose_hi", "wardrobe", "flight"], [], "遇热显现六朝松剪影的磨砂保温杯，吸管系着小纸松。"),
    ("c008_cat_library", 267, "猫猫拍立得 · 图书馆睡猫", "life_cats", "campus_cats_4", 2, 1, 1, 220, "2d_corkboard", ["dorm"], [3, 4], ["loose_hi", "wardrobe", "express"], [], "橘猫枕着《高数》在阳光窗台打盹的特写相纸。"),
    ("c009_cat_peach_black", None, "猫猫拍立得 · 桃园车棚小黑", "life_cats", "campus_cats_4", 2, 1, 1, 220, "2d_corkboard", ["dorm"], [3, 4], ["wardrobe", "express", "suitcase"], [], "绿眼黑猫蹲在单车车篮里探头的夜拍。"),
    ("c010_cat_rain_calico", None, "猫猫拍立得 · 雨天三花", "life_cats", "campus_cats_4", 2, 1, 1, 220, "2d_corkboard", ["dorm"], [3, 4], ["wardrobe", "express", "drawer"], [], "屋檐下甩水珠的三花猫，边框贴着小鱼贴纸。"),
    ("c011_cat_lawn_cow", None, "猫猫拍立得 · 草坪奶牛猫", "life_cats", "campus_cats_4", 2, 1, 1, 220, "2d_corkboard", ["dorm"], [3, 4], ["wardrobe", "flight", "express"], [], "翘着一条尾巴遮住镜头的傲娇奶牛猫。"),
    ("c012_bridge_fan", 54, "手绘九曲桥檀木折扇", "life_cats", "", 2, 3, 1, 520, "2d_corkboard", ["club"], [3, 5], ["flight", "suitcase", "drawer"], [], "细长檀木扇骨，展开是水墨九曲桥长卷。"),
    ("c013_alumni_band", 35, "校友返校鎏金编织手环", "life_cats", "", 2, 1, 1, 260, "2d_corkboard", ["dorm"], [3, 4], ["suitcase", "wardrobe"], [], "蓝金双股编织带配刻着入学年份的黄铜扣。"),
    ("c014_dorm_plate", 268, "宿舍门牌手绘搪瓷板", "life_cats", "", 2, 2, 1, 380, "2d_corkboard", ["dorm"], [3], ["wardrobe", "suitcase"], [], "蓝底白字带磨损掉漆的旧宿舍门号牌，每位数字都描过色。"),
    ("c015_wax_seal_box", 278, "四园火漆主题印章礼盒", "life_cats", "", 3, 2, 1, 1050, "3d_pedestal", ["dorm"], [3, 5], ["flight", "strongbox"], [], "天鹅绒木盒内嵌黄铜手柄与四枚不同园徽铜头。"),
    ("c016_snow_globe", 275, "毕业季草坪水晶雪景球", "life_cats", "", 3, 2, 2, 2100, "3d_pedestal", ["dorm"], [2, 3], ["flight", "suitcase", "strongbox"], [], "透明球内微缩大草坪与摇动即飘起的学士帽。"),
    ("c017_brass_clock", 186, "兰园复古铜壳机械座钟", "life_cats", "", 3, 1, 2, 1180, "3d_pedestal", ["dorm"], [2, 3], ["suitcase", "strongbox"], [], "带夜光涂层的绿面双铃老闹钟，静夜滴答作响。"),
    ("c018_chef_bowl", 11, "主厨退休铭文青瓷纪念碗", "life_cats", "", 3, 2, 2, 1960, "3d_pedestal", ["food"], [3], ["flight", "strongbox"], [], "龙泉青瓷质感大碗，碗底阳刻“晚归留饭”。"),
    ("c019_slide_box", 272, "校园四季胶片幻灯片盒", "life_cats", "", 3, 2, 1, 1120, "2d_corkboard", ["archive"], [3, 5], ["drawer", "suitcase", "flight"], [], "可推拉观片器配十二帧九龙湖四季正片。"),
    ("c020_cat_album", 34, "全校猫猫档案胡桃木影集", "life_cats", "", 4, 2, 2, 4200, "3d_pedestal", ["dorm"], [3, 4], ["flight", "strongbox"], ["glint"], "厚实胡桃木壳精装本，每页都有猫名与喂养手记。"),
    ("c021_garden_bookends", 269, "四园四季纯铜书立套装", "life_cats", "", 4, 3, 1, 3600, "3d_pedestal", ["archive"], [3, 5], ["strongbox", "flight"], ["glint"], "两尊铸铜亭台造型厚重书挡，把书页稳稳夹住。"),
    ("c022_garden_musicbox", 171, "四园风物微缩八音盒", "life_cats", "", 5, 3, 2, 14800, "3d_pedestal", ["food", "dorm"], [3], ["strongbox", "flight"], ["glint", "music_interact"], "梅桃橘兰四格精雕微缩景，开启后内部校车小模型随音乐绕行。"),

    # --- 谱系二：焦廷标与赛场 · 社团与青春星光 (23) ---
    ("c023_guitar_picks", 49, "吉他社铜质三角拨片盒", "club_stage", "club_emblems_4", 1, 1, 1, 90, "2d_corkboard", ["club"], [4], ["wardrobe", "express"], [], "吉他琴头造型小铁盒，内有三枚刻字铜拨片。"),
    ("c024_astro_pendant", None, "天文社黄铜星图吊坠", "club_stage", "club_emblems_4", 1, 1, 1, 95, "2d_corkboard", ["club"], [4], ["wardrobe", "drawer"], [], "可微转的双层黄铜旋转星盘小吊坠。"),
    ("c025_mystery_loupe", None, "推理社黄铜放大镜挂饰", "club_stage", "club_emblems_4", 1, 1, 1, 90, "2d_corkboard", ["club"], [4], ["drawer", "express"], [], "拇指大小真光学凸透镜，手柄刻着社团暗码。"),
    ("c026_aero_propeller", None, "航模社木制螺旋桨胸针", "club_stage", "club_emblems_4", 1, 1, 1, 105, "2d_corkboard", ["club", "tech"], [1, 4], ["toolbox", "express"], [], "榉木精细打磨的迷你双叶螺旋桨胸针。"),
    ("c027_nightrun_set", 69, "校运会编号夜光环套装", "club_stage", "", 1, 2, 1, 160, "2d_corkboard", ["sport"], [0, 4], ["wardrobe", "flight"], [], "三只不同荧光色的参赛限定腕带装进透明盒。"),
    ("c028_singer_pin", 56, "十佳歌手微型话筒银别针", "club_stage", "", 2, 1, 1, 240, "2d_corkboard", ["club"], [4], ["flight", "wardrobe"], [], "精致复古电容麦造型银领针，别在胸口刚刚好。"),
    ("c029_clapperboard", 260, "焦廷标馆黄铜场记板", "club_stage", "", 2, 2, 1, 440, "2d_corkboard", ["club"], [4], ["flight", "drawer"], [], "黑白木纹配黄铜合页，写着“毕业大戏 · 第7幕”。"),
    ("c030_sprint_medal", 240, "校运会百米纯铜纪念牌", "club_stage", "", 2, 1, 1, 280, "2d_corkboard", ["sport"], [0, 4], ["wardrobe", "loose_hi"], [], "红蓝绶带配跑步雕塑浮雕铜牌。"),
    ("c031_swim_weight", 247, "游泳馆水波琉璃镇纸", "club_stage", "", 2, 1, 1, 260, "2d_corkboard", ["sport"], [4], ["wardrobe", "flight"], [], "透明蓝琉璃方块内封存着凝固气泡与泳道线。"),
    ("c032_concert_ticket", 58, "毕业歌会烫金副券完整票", "club_stage", "", 2, 2, 1, 460, "2d_corkboard", ["club"], [4], ["flight", "suitcase"], [], "副券完整未撕的激光防伪金箔门票装框件。"),
    ("c033_metronome", 244, "合唱团复古黄铜节拍器", "club_stage", "", 2, 1, 2, 480, "2d_corkboard", ["club"], [4], ["flight", "drawer"], [], "经典金字塔木壳配黄铜摆锤，停在合唱的速度。"),
    ("c034_grad_note_card", 300, "推免复试祝福金属书签卡", "club_stage", "", 2, 1, 1, 310, "2d_corkboard", ["study"], [4], ["suitcase", "drawer"], [], "金属蚀刻备忘卡，背面只有一句“过了，梅园请客”。"),
    ("c035_tlr_camera", 81, "复古银黑双反胶片相机", "club_stage", "", 3, 2, 1, 1350, "3d_pedestal", ["parcel", "club"], [4, 5], ["flight", "strongbox", "loose_hi"], [], "经典立式双镜头胶片机，底片仓里只剩一场夕阳。"),
    ("c036_trumpet_mouthpiece", 248, "铜管乐团镀金小号嘴礼盒", "club_stage", "", 3, 1, 2, 1150, "3d_pedestal", ["club"], [4], ["flight", "strongbox"], [], "深蓝绒布盒中静卧着锃亮的镀金黄铜号嘴。"),
    ("c037_signed_ball", 249, "校队全员签名实心纪念球", "club_stage", "", 3, 2, 2, 2280, "3d_pedestal", ["sport"], [0, 4], ["flight", "strongbox"], [], "带亚克力展示底座的签名竞赛用球，每块拼皮挤满名字。"),
    ("c038_bed4_gamepad", 301, "四号床限定白色联机手柄", "club_stage", "", 3, 2, 1, 1240, "3d_pedestal", ["dorm"], [4], ["suitcase", "wardrobe"], [], "开始键磨白了。最后一次联机，四个人都没按退出。"),
    ("c039_club_photobook", 59, "百团大战复古胶片画册", "club_stage", "", 3, 2, 2, 2350, "3d_pedestal", ["club"], [4], ["flight", "suitcase"], [], "厚实方正的硬壳布面摄影集，末页留给未成立的社团。"),
    ("c040_rc_glider", None, "航模社木骨遥控滑翔机", "club_stage", "", 4, 3, 2, 6400, "3d_pedestal", ["club", "tech"], [1, 4], ["flight", "toolbox", "strongbox"], ["glint"], "完整翼展轻木蒙皮滑翔机大件，机翼涂装 SEU-2026。"),
    ("c041_conductor_baton", 298, "校庆典礼象牙白鎏金指挥棒", "club_stage", "", 4, 1, 2, 2980, "3d_pedestal", ["club"], [4, 5], ["flight", "strongbox"], ["glint"], "轻敲三下，焦廷标馆空荡的后台传来翻谱声。"),
    ("c042_gold_mic", 250, "十佳歌手纯金麦架摆件", "club_stage", "", 4, 1, 2, 2850, "3d_pedestal", ["club"], [4], ["flight", "strongbox"], ["glint"], "金色金属网罩复古话筒，网罩里夹着一片彩带。"),
    ("c043_club_banner_box", 302, "百团创始鎏金交接锦旗匣", "club_stage", "", 4, 1, 2, 2740, "3d_pedestal", ["club"], [4], ["suitcase", "strongbox"], ["glint"], "历届会长都在背面签了名，最下面一行还留着空。"),
    ("c044_gramophone", 251, "焦廷标馆黄铜留声机&母盘", "club_stage", "", 5, 2, 2, 11800, "3d_pedestal", ["club"], [4], ["strongbox", "flight"], ["glint", "music_interact"], "经典黄铜喇叭留声机配金黑胶母盘，走近响起湖畔现场倒数。"),
    ("c045_champion_trophy", 71, "全国竞赛纯金冠军奖杯", "club_stage", "", 5, 2, 3, 15600, "3d_pedestal", ["sport", "club"], [0, 4], ["strongbox", "flight"], ["glint"], "占六格的庞然重器，纯金奖座底部刻着全队昵称。"),

    # --- 谱系三：硬核工科 · 电子、机械与超算 (25) ---
    ("c046_switch_tester", 207, "透明机械键盘试轴器", "hardcore_eng", "", 1, 1, 1, 115, "2d_corkboard", ["tech"], [1], ["server", "express"], [], "透明亚克力底座嵌着四颗蓝红青茶轴，按下去咔哒响。"),
    ("c047_pcb_ruler", None, "镀金蚀刻电路板纪念尺", "hardcore_eng", "", 1, 1, 2, 175, "2d_corkboard", ["tech"], [1], ["toolbox", "server", "drawer"], [], "黑金 PCB 工艺直尺，印着封装参考与九曲桥走线。"),
    ("c048_gyro_fidget", None, "全金属微型陀螺仪摆件", "hardcore_eng", "", 1, 1, 1, 120, "2d_corkboard", ["tech"], [1], ["toolbox", "express"], [], "黄铜与不锈钢三轴同心圆环桌面玩具，一拨转半分钟。"),
    ("c049_steam_bus", 284, "Steam《梅园末班车》实体盒", "hardcore_eng", "steam_boxes_3", 1, 1, 1, 130, "2d_corkboard", ["tech"], [1, 4], ["server", "wardrobe"], [], "驾驶模拟典藏铁盒。全寝室还差一个成就：准点到站。"),
    ("c050_proctor_armband", 292, "纪忠楼考务镀金监考袖章", "hardcore_eng", "", 1, 1, 1, 145, "2d_corkboard", ["study"], [0, 1], ["drawer", "wardrobe"], [], "金线绣着一只钟，指针永远停在交卷前五分钟。"),
    ("c051_diy_handheld", None, "复古透明紫课设掌机", "hardcore_eng", "", 2, 1, 2, 460, "2d_corkboard", ["tech"], [1, 4], ["server", "suitcase", "express"], [], "透明紫壳可见自焊绿色 PCB，开机画面是宿舍四人。"),
    ("c052_walkman", 209, "银蓝复古磁带随身听", "hardcore_eng", "", 2, 1, 2, 490, "2d_corkboard", ["dorm"], [1, 4], ["wardrobe", "suitcase", "loose_hi"], [], "透明小窗可见磁带卷轴，里面还留着迎新歌单。"),
    ("c053_mini_tesla", None, "迷你桌面特斯拉线圈", "hardcore_eng", "", 2, 1, 2, 540, "2d_corkboard", ["tech"], [1], ["toolbox", "server"], [], "紫铜绕组配金属放电顶球，暗处偶闪微弱电弧。"),
    ("c054_nixie_clock", None, "辉光管（Nixie）桌面小钟", "hardcore_eng", "", 2, 2, 1, 580, "2d_corkboard", ["tech"], [1], ["server", "toolbox", "loose_hi"], [], "橙红暖光数字管配胡桃木底座，通宵机房的桌面灯塔。"),
    ("c055_steam_star", 285, "Steam《九曲观星台》双人盒", "hardcore_eng", "steam_boxes_3", 2, 1, 1, 295, "2d_corkboard", ["tech"], [1, 4], ["server", "wardrobe"], [], "蓝色双碟装纪念盒。一人读星图，一人捞湖中倒影。"),
    ("c056_steel_caliper", 306, "精密全钢游标卡尺（典藏盒）", "hardcore_eng", "", 2, 3, 1, 690, "2d_corkboard", ["tech"], [1], ["toolbox", "instrument"], [], "红木盒装高精度卡尺，卡爪停在验收差的三毫米。"),
    ("c057_3d_auditorium", 45, "3D 打印微缩大礼堂白模", "hardcore_eng", "", 3, 2, 2, 2150, "3d_pedestal", ["tech"], [1, 5], ["toolbox", "flight"], [], "光固化精细树脂白模，连每一根柱廊都一丝不苟。"),
    ("c058_raid_array", 304, "四盘位金属热插拔存储阵列", "hardcore_eng", "", 3, 2, 1, 1420, "3d_pedestal", ["tech"], [1], ["server", "suitcase"], [], "外壳贴了七层“终稿”，四颗蓝灯还在规律闪烁。"),
    ("c059_survey_drone", None, "四旋翼折叠测绘无人机", "hardcore_eng", "", 3, 2, 2, 2480, "3d_pedestal", ["tech"], [1], ["toolbox", "flight"], [], "炭黑机身配橙色桨叶，曾航拍过清晨无人的九龙湖。"),
    ("c060_med_monitor", 139, "校医院便携生命监护仪", "hardcore_eng", "", 3, 2, 2, 2620, "3d_pedestal", ["food"], [2], ["med_case", "strongbox"], [], "硬质白色便携监护终端，屏幕平稳跳动晨光心电波。"),
    ("c061_laser_prism", 216, "高精度激光测距棱镜仪", "hardcore_eng", "", 3, 2, 1, 1360, "3d_pedestal", ["tech"], [1], ["toolbox", "instrument"], [], "黑黄双目光学测距仪，第一次标定选在九曲桥边。"),
    ("c062_steam_clubs", 286, "Steam《百团夜航》铁盒典藏", "hardcore_eng", "steam_boxes_3", 3, 1, 1, 680, "2d_corkboard", ["tech", "club"], [1, 4], ["server", "suitcase"], [], "带原声小碟的限量铁盒，片尾滚满社团同学的名字。"),
    ("c063_fpga_rig", 307, "强耦合 FPGA 亮灯验证整机", "hardcore_eng", "", 4, 2, 2, 4600, "3d_pedestal", ["tech"], [1], ["server", "instrument", "strongbox"], ["glint"], "密密麻麻排针与八盏流水 LED，拨到末档模仿校车报站。"),
    ("c064_oscilloscope", 308, "双通道数字波形示波器", "hardcore_eng", "", 4, 2, 3, 6800, "3d_pedestal", ["tech"], [1], ["instrument", "toolbox", "strongbox"], ["glint"], "两根探头悬空，屏幕上却跃动着下课铃的正弦波。"),
    ("c065_astro_camera", 218, "深空天文冷冻制冷相机", "hardcore_eng", "", 4, 2, 2, 5410, "3d_pedestal", ["tech"], [1], ["flight", "server", "strongbox"], ["glint"], "阳极氧化红金属冷机外壳，镜头盖背面写着“今晚少云”。"),
    ("c066_carbon_chassis", 230, "竞赛全碳纤维无人车底盘", "hardcore_eng", "", 4, 3, 2, 6200, "3d_pedestal", ["tech"], [1], ["toolbox", "instrument"], ["glint"], "全碳纤底盘配激光雷达支架，轮胎还粘着赛道纸屑。"),
    ("c067_chip_sample", 309, "工程加密晶圆小样盒", "hardcore_eng", "", 4, 1, 1, 1580, "3d_pedestal", ["tech"], [1], ["server", "instrument"], ["glint"], "手写编号排到三位数，终于有一枚能稳定点亮了。"),
    ("c068_wafer_12inch", 310, "未公开 12 寸光刻流片晶圆盒", "hardcore_eng", "", 5, 2, 2, 12400, "3d_pedestal", ["tech"], [1], ["instrument", "server", "strongbox"], ["glint"], "防静电盒里全尺寸彩虹硅晶，显微电路中藏着一座九曲桥。"),
    ("c069_hpc_gpu_core", 219, "九龙湖超算水冷多卡核心", "hardcore_eng", "", 5, 2, 2, 11600, "3d_pedestal", ["tech"], [1], ["server", "strongbox", "loose_hi"], ["glint"], "紫铜水冷头配多卡算力矩阵，散热片夹着“答辩前勿拔”。"),
    ("c070_quantum_interferometer", 235, "科研级高精度量子干涉仪", "hardcore_eng", "", 5, 2, 3, 15200, "3d_pedestal", ["tech"], [1], ["instrument", "strongbox"], ["glint"], "铝镁合金防震箱内嵌镀金光学谐振腔与微弱红斑激光。"),

    # --- 谱系四：百年文脉 · 校史与建筑藏品 (25) ---
    ("c071_card_sanjiang", 96, "三江学堂复刻铜版明信片", "century_hist", "four_eras_cards", 1, 1, 1, 100, "2d_corkboard", ["archive"], [5], ["drawer"], ["anniversary"], "1902 年三江师范学堂筹备旧影，卡纸烫铜压纹。"),
    ("c072_card_liangjiang", 97, "两江师范复刻铜版明信片", "century_hist", "four_eras_cards", 1, 1, 1, 100, "2d_corkboard", ["archive"], [5], ["drawer"], ["anniversary"], "青砖牌坊烫银线稿，右上角印着两江藏书邮戳。"),
    ("c073_card_nangao", 98, "南高师复刻铜版明信片", "century_hist", "four_eras_cards", 1, 1, 1, 100, "2d_corkboard", ["archive"], [5], ["drawer"], ["anniversary"], "1915 年南京高等师范学校老校舍线稿配绿邮齿。"),
    ("c074_card_nangong", 104, "南工院复刻铜版明信片", "century_hist", "four_eras_cards", 1, 1, 1, 100, "2d_corkboard", ["archive"], [5], ["drawer"], ["anniversary"], "1952 年南京工学院大礼堂草图版画卡。"),
    ("c075_envelope_1988", 105, "1988 复名实寄纪念封", "century_hist", "", 1, 2, 1, 190, "2d_corkboard", ["archive"], [5], ["drawer", "express"], ["anniversary"], "1988 年 5 月恢复东南大学校名时的实寄邮戳封。"),
    ("c076_mengfang_mark", 100, "孟芳图书馆黄铜镂空书签", "century_hist", "", 2, 1, 1, 290, "2d_corkboard", ["archive"], [5], ["drawer", "flight"], ["anniversary"], "纪念 1923 年孟芳图书馆落成的精雕窗花黄铜书签。"),
    ("c077_tag_2006", 108, "2006 迁入九龙湖铜行李牌", "century_hist", "", 2, 1, 1, 280, "2d_corkboard", ["archive"], [5], ["suitcase", "drawer"], ["anniversary"], "2006 年首批本科生从浦口迁入九龙湖时的金属牌。"),
    ("c078_jtb_stub", 111, "焦廷标首演烫金纪念铜票根", "century_hist", "", 2, 1, 1, 310, "2d_corkboard", ["archive", "club"], [4, 5], ["flight", "drawer"], ["anniversary"], "重磅金属纪念票根，装下许多东大人的第一次登台。"),
    ("c079_pine_amber", 113, "六朝松琥珀树脂切片镇纸", "century_hist", "", 2, 1, 1, 340, "2d_corkboard", ["archive"], [5], ["drawer", "flight"], ["anniversary"], "晶莹琥珀块内封存着一片四牌楼苍翠六朝松枝。"),
    ("c080_campus_map_v1", 106, "九龙湖第一代折叠手绘舆图", "century_hist", "", 2, 2, 2, 880, "2d_corkboard", ["archive"], [5], ["drawer", "flight"], ["anniversary"], "2003 年新校区规划征集启动时的复古折叠大蓝图。"),
    ("c081_bridge_silver", 112, "毕业纪念铜框九曲留影", "century_hist", "", 2, 2, 1, 520, "2d_corkboard", ["archive"], [5], ["suitcase", "drawer"], ["anniversary"], "银盐黑白照片镶嵌铜边框，桥面转弯处多了一片湖。"),
    ("c082_suspend_notice", 293, "停课通知复写红印底联盒", "century_hist", "", 3, 1, 2, 1080, "2d_corkboard", ["study"], [0, 5], ["drawer", "strongbox"], [], "复写纸印了两遍：好消息明天停课，坏消息明天补课。"),
    ("c083_belltower_statue", 273, "老钟楼微缩铜铸摆件", "century_hist", "", 3, 1, 2, 1260, "3d_pedestal", ["archive"], [5], ["flight", "strongbox"], [], "尖顶古铜钟楼小雕塑，每天清晨指针轻轻一跳。"),
    ("c084_rare_book", 94, "绝版图书馆皮面藏书", "century_hist", "", 3, 2, 2, 2180, "3d_pedestal", ["archive"], [5], ["drawer", "flight", "strongbox"], [], "烫金皮面书脊，扉页后贴着一整排跨越半世纪的借阅日期。"),
    ("c085_bingwen_medallion", 99, "秉文先生铜质纪念浮雕大章", "century_hist", "", 3, 1, 1, 760, "2d_corkboard", ["archive"], [5], ["strongbox", "drawer"], ["anniversary"], "纪念郭秉文倡导创办国立东南大学的天鹅绒盒大铜章。"),
    ("c086_boarding_crystal", 303, "毕业生单程登机牌水晶座", "century_hist", "", 3, 1, 1, 770, "2d_corkboard", ["parcel"], [5], ["suitcase", "flight"], [], "去机场前绕了一趟九曲桥，票根里压着一片梧桐叶。"),
    ("c087_clock_escapement", 203, "老钟楼外露黄铜擒纵机芯", "century_hist", "", 4, 2, 2, 4500, "3d_pedestal", ["archive", "tech"], [1, 5], ["strongbox", "flight"], ["glint"], "透明罩内精密齿轮缓慢咬合的复古黄铜机芯。"),
    ("c088_yang_scroll", 103, "杨廷宝手绘建筑蓝图紫檀筒", "century_hist", "", 4, 1, 3, 3850, "3d_pedestal", ["archive"], [5], ["strongbox", "flight"], ["glint", "anniversary"], "1933 年中央大学图书馆扩建手稿复刻卷轴，紫檀铜箍装。"),
    ("c089_wu_spectrum", 102, "吴健雄金箔纪念光谱校准板", "century_hist", "", 4, 2, 1, 2680, "3d_pedestal", ["archive", "tech"], [1, 5], ["instrument", "strongbox"], ["glint", "anniversary"], "纪念 1934 年物理系校友吴健雄的深蓝绒盒分光面板。"),
    ("c090_lwz_seal", 109, "李文正馆藏朱砂玉石大印", "century_hist", "", 4, 1, 3, 3420, "3d_pedestal", ["archive"], [5], ["strongbox", "flight"], ["glint", "anniversary"], "2007 年李文正图书馆开馆纪念寿山石长方大印。"),
    ("c091_zhishan_seal", 115, "止于至善纯金方印", "century_hist", "", 5, 2, 2, 11200, "3d_pedestal", ["archive"], [5], ["strongbox"], ["glint", "anniversary"], "纯金铸造的沉重校训大方印，刻四校沿革碑文。"),
    ("c092_silver_spade", 299, "图书馆奠基雕花银铲", "century_hist", "", 5, 2, 2, 11800, "3d_pedestal", ["archive"], [5], ["strongbox"], ["glint"], "镀银雕花铲面镌刻李文正馆轮廓，天窗嵌着一粒九龙湖砂。"),
    ("c093_ncu_plaque", 101, "中央大学鎏金铜铸校牌", "century_hist", "", 5, 3, 2, 14500, "3d_pedestal", ["archive"], [5], ["strongbox"], ["glint", "anniversary"], "1928 年国立中央大学复古铜铸匾额，厚重霸气占六格。"),
    ("c094_lwz_diorama", 276, "李文正图书馆全息微缩沙盘", "century_hist", "", 5, 3, 2, 15400, "3d_pedestal", ["archive"], [5], ["strongbox", "flight"], ["glint"], "亚克力罩下精密建筑沙盘，二楼阅览室真的亮着暖黄小灯。"),
    ("c095_bluegold_watch", 279, "九龙湖蓝金镂空怀表", "century_hist", "prestige_pillars", 6, 1, 2, 18500, "3d_pedestal", ["archive"], [5, 6], ["strongbox"], ["glint", "prestige_red"], "镂空蓝金表壳，内盖镌刻着“铃响之前见”。极罕见秘宝。"),

    # --- 谱系五：铃响异常 · 校园怪谈与时空造物 (22) ---
    ("c096_late_clock", 140, "永远晚一分钟响的黄铜小钟", "bell_anomaly", "anomaly_low_set", 1, 1, 1, 145, "2d_corkboard", ["study"], [7], ["drawer", "express"], ["anomaly_sample"], "每到整点，它比墙上的钟晚响一次，秒针逆走。"),
    ("c097_two_moons_clip", 142, "双月亮夜班车票玻璃夹", "bell_anomaly", "anomaly_low_set", 1, 1, 1, 160, "2d_corkboard", ["parcel"], [7], ["wardrobe", "loose_hi"], ["anomaly_sample"], "永不干涸的湿润票面上，班次栏挤着两轮满月。"),
    ("c098_return_compass", 143, "总是指向来路的折返罗盘", "bell_anomaly", "anomaly_low_set", 2, 1, 1, 360, "2d_corkboard", ["dorm"], [0, 7], ["wardrobe", "loose_hi"], ["anomaly_sample"], "不管你怎么转身，猩红表针永远死死指着身后。"),
    ("c099_reverse_rain", 144, "逆雨滴玻璃沙漏", "bell_anomaly", "anomaly_low_set", 2, 1, 2, 520, "2d_corkboard", ["tech"], [2, 7], ["drawer", "med_case", "flight"], ["anomaly_sample"], "液滴违反重力，从瓶底缓缓向上空飘落。"),
    ("c100_yesterday_chalk", 141, "朝向昨天书写的粉笔盒", "bell_anomaly", "", 2, 2, 1, 440, "2d_corkboard", ["study"], [7], ["drawer"], ["anomaly_sample"], "用它在黑板写下的字迹，笔顺总是倒着指向昨日。"),
    ("c101_windless_chime", 145, "无风自鸣的玻璃风铃", "bell_anomaly", "", 2, 1, 2, 590, "2d_corkboard", ["dorm"], [7], ["flight", "suitcase"], ["anomaly_sample"], "静室无风时，耳边会忽然响起半声清脆的下课铃。"),
    ("c102_backlight_mirror", 149, "背对光才显影的银框小镜", "bell_anomaly", "", 2, 1, 2, 640, "2d_corkboard", ["archive"], [7], ["wardrobe", "suitcase"], ["anomaly_sample"], "正对窗户一片空白，背对光才看得见合照里的站立剪影。"),
    ("c103_ownerless_print", 146, "无主脚印石膏拓模", "bell_anomaly", "", 3, 2, 1, 1380, "3d_pedestal", ["archive"], [0, 7], ["flight", "strongbox"], ["anomaly_sample"], "石膏板上陷着一只带湿润湖泥的鞋印，从湖心走来。"),
    ("c104_echo_cassette", 148, "录着未说出口道别的透明磁带", "bell_anomaly", "", 3, 2, 1, 1290, "2d_corkboard", ["club"], [4, 7], ["flight", "suitcase"], ["anomaly_sample"], "没有放进播放器，透明壳里的磁带卷仍在自己缓缓空转。"),
    ("c105_extra_stair", 147, "多出一阶的楼梯木雕模型", "bell_anomaly", "", 3, 2, 2, 2360, "3d_pedestal", ["tech"], [7], ["flight", "strongbox"], ["anomaly_sample"], "怎么数都是十三阶的诡异螺旋木梯，总比图纸多出一阶。"),
    ("c106_floating_key", 151, "空教室铜质钥匙悬空架", "bell_anomaly", "", 3, 1, 2, 1460, "3d_pedestal", ["study"], [0, 7], ["drawer", "strongbox"], ["anomaly_sample"], "齿纹勾出一整排空座椅，铜钥匙微微悬离木架半寸。"),
    ("c107_tide_glass", 122, "九曲水纹逆光玻璃砖", "bell_anomaly", "", 4, 2, 2, 4200, "3d_pedestal", ["archive"], [7], ["strongbox"], ["glint", "event_award"], "逆光看，四角刻着二十年前的校门水纹。"),
    ("c108_star_orrery", 119, "毕业双环星象仪（初弦版）", "bell_anomaly", "", 4, 2, 2, 3900, "3d_pedestal", ["archive"], [7], ["strongbox"], ["glint", "event_award"], "转动黄铜底座，微缩星光正好落在大草坪正中。"),
    ("c109_stop_nine", 150, "第九站悬浮黄铜站牌", "bell_anomaly", "", 4, 1, 3, 3850, "3d_pedestal", ["parcel"], [0, 7], ["strongbox", "locker13"], ["glint", "anomaly_sample"], "全校巴士时刻表上永远找不到的神秘“第九站”站牌。"),
    ("c110_week8_book", 153, "永远不点名的周八课程簿", "bell_anomaly", "", 4, 2, 2, 4100, "3d_pedestal", ["study"], [7], ["strongbox"], ["glint", "anomaly_sample"], "厚重黑皮烫银金边笔记本，封底印着“周八永远不点名”。"),
    ("c111_letter_12909", 120, "第 12909 封火漆时空密匣", "bell_anomaly", "", 5, 1, 2, 10800, "3d_pedestal", ["archive"], [7], ["locker13", "strongbox"], ["glint", "event_award"], "至善亭寄来的最后一封暗红火漆密信匣，收件人是你。"),
    ("c112_blank_diploma", 305, "留守者的空白镀金毕业证", "bell_anomaly", "", 5, 2, 1, 11400, "3d_pedestal", ["archive"], [7], ["suitcase", "strongbox"], ["glint", "anomaly_sample"], "日期写着明天，姓名栏空白，证件照却和你一模一样。"),
    ("c113_future_photo", 311, "尚未发生的毕业合照（银框）", "bell_anomaly", "", 5, 2, 2, 13600, "3d_pedestal", ["archive"], [7], ["locker13"], ["glint", "anomaly_sample"], "第十三号柜必出核心大红：照片里有所有人，包括正看它的你。"),
    ("c114_tide_projector", 123, "潮声手摇铜制放映机", "bell_anomaly", "", 5, 3, 2, 16200, "3d_pedestal", ["club"], [7], ["strongbox"], ["glint", "event_award"], "摇动手柄，重看九龙湖启用以来的二十个夏天。"),
    ("c115_dusk_loop", 154, "暮色回环（莫比乌斯双环仪）", "bell_anomaly", "prestige_pillars", 6, 2, 2, 22000, "3d_pedestal", ["archive"], [7], ["strongbox", "locker13"], ["glint", "anomaly_sample", "prestige_red"], "双环永不停止交错旋转，落日金光一次又一次升起。极罕见秘宝。"),
    ("c116_lake_heart", 116, "九龙湖之心（潮汐水晶体）", "bell_anomaly", "prestige_pillars", 6, 3, 2, 26000, "3d_pedestal", ["archive"], [7], ["strongbox", "locker13"], ["glint", "prestige_red"], "晶莹蓝水多面体，内部封存着随真实潮汐涨退的湖水。对标海洋之泪。"),
    ("c117_zero_bell", 155, "第零声钟（原初悬浮铜钟核）", "bell_anomaly", "prestige_pillars", 6, 2, 3, 36000, "3d_pedestal", ["archive"], [7], ["strongbox", "locker13", "instrument"], ["glint", "anomaly_sample", "prestige_red", "hourly_chime"], "全游镇馆之巅。指针尚未走动，整片湖面已随它的轻鸣苏醒。"),

    # --- 谱系六：匠心微缩 & 纪念秘宝 (9) ---
    ("c118_mini_bike", 27, "微缩公共自行车合金车模", "miniatures", "", 1, 1, 1, 125, "2d_corkboard", ["sport"], [3, 6], ["wardrobe", "express"], [], "经典蓝白东大校园小单车合金摆件，车轮可轻拨转动。"),
    ("c119_mini_bus", 294, "微缩“小白”校园巴士车模", "miniatures", "", 2, 2, 1, 480, "2d_corkboard", ["parcel"], [3, 6], ["flight", "suitcase", "loose_hi"], [], "精致还原九龙湖接驳小白车涂装与前挡风班次牌。"),
    ("c120_mini_dispatch", 312, "迷你档案文件箱（可开合）", "miniatures", "vault_minis_5", 3, 1, 1, 1100, "3d_pedestal", ["archive"], [6], ["drawer"], ["no_safe", "animated_mini"], "铜扣只有米粒大，展柜走近照样“咔哒”一声弹开。"),
    ("c121_mini_suitcase", 314, "迷你毕业生行李箱（可开合）", "miniatures", "vault_minis_5", 3, 1, 1, 1250, "3d_pedestal", ["dorm"], [6], ["suitcase"], ["no_safe", "animated_mini"], "走近自动半掀箱盖，箱底贴着日期写着“随时”的车票。"),
    ("c122_mini_strongbox", 313, "迷你双门保险柜（可开合）", "miniatures", "vault_minis_5", 4, 1, 1, 2800, "3d_pedestal", ["archive"], [6], ["strongbox"], ["glint", "no_safe", "animated_mini"], "小转盘背面刻着一圈年份，第一格是 1902。"),
    ("c123_mini_instrument", 315, "迷你科研运输箱（可开合）", "miniatures", "vault_minis_5", 4, 1, 1, 2950, "3d_pedestal", ["tech"], [1, 6], ["instrument"], ["glint", "no_safe", "animated_mini"], "防震棉里嵌了一把更小的游标卡尺，走近自动开盖。"),
    ("c124_mini_locker13", 316, "迷你第十三号柜（可开合）", "miniatures", "vault_minis_5", 4, 1, 1, 3600, "3d_pedestal", ["archive"], [6, 7], ["locker13"], ["glint", "no_safe", "animated_mini"], "关灯以后，柜门上的数字 13 还会微微发亮一会儿。"),
    ("c125_bronze_bridge", 277, "铜铸九曲桥长卷镇纸", "miniatures", "", 4, 3, 1, 3900, "3d_pedestal", ["archive"], [5, 6], ["flight", "strongbox"], ["glint"], "每一弯都单独刻了一道水纹的沉重纯铜案头重器。"),
    ("c126_seven_star_medal", 291, "千禧年纪念 · 七星奖章", "miniatures", "prestige_pillars", 6, 1, 2, 0, "3d_pedestal", [], [], [], ["glint", "no_safe", "unsellable", "milestone_only", "prestige_red"], "攻克算力工作站七大难题后的唯一至高荣耀，不可出售。"),
]

# Non-collectible functional items (do NOT enter Museum)
# (key, legacyId, name, domain, tier, w, h, price, extra_dict, questGroups, pools, story)
FUNCTIONAL_RAW = [
    # --- A. 局内战备口粮 (6) ---
    ("food_riceball", 0, "早八便携饭团", "CONSUMABLE", 0, 1, 1, 25, {"food": 5, "heal": 1, "stackMax": 4}, ["food"], ["loose_std"], "梅园窗口顺手揣的早八口粮，快捷回体力，不占藏品格。"),
    ("food_soymilk", 2, "温热豆浆杯", "CONSUMABLE", 0, 1, 1, 30, {"food": 4, "heal": 1, "stackMax": 4}, ["food"], ["loose_std"], "杯壁还暖，跑图路上快速补水回饱食。"),
    ("food_egg_pancake", 6, "桃园加蛋煎饼", "CONSUMABLE", 1, 1, 1, 65, {"food": 8, "heal": 2, "stackMax": 3}, ["food"], ["loose_std"], "双蛋满酱的热煎饼，吃一份能顶半场穿校。"),
    ("food_sport_drink", 65, "冰镇电解质饮", "CONSUMABLE", 1, 1, 1, 75, {"food": 4, "speedSec": 20, "stackMax": 3}, ["sport", "food"], ["loose_std", "med_case"], "补水并附带 20 秒轻快疾跑，绕开异怪必备。"),
    ("food_hot_coffee", 166, "六点半美式热咖", "CONSUMABLE", 2, 1, 1, 120, {"food": 3, "speedSec": 35, "clearSlow": True, "stackMax": 2}, ["food"], ["loose_std", "drawer"], "赶早班车提神利器，解除减速并提升 35 秒机动。"),
    ("food_bento_box", 10, "食堂夜班大餐盒", "CONSUMABLE", 2, 2, 1, 220, {"food": 16, "heal": 4, "stackMax": 1}, ["food"], ["loose_std"], "留给晚归人的满格热量盒饭，一顿补满状态。"),

    # --- A. 战术医疗补给 (6) ---
    ("med_patch", 124, "快速止血敷贴", "CONSUMABLE", 0, 1, 1, 35, {"heal": 4, "medCooldown": 6, "stackMax": 4}, ["food"], ["med_case", "loose_std"], "3 秒内快速止血回复 4 点生命。"),
    ("med_bandage", 125, "战术弹力绷带", "CONSUMABLE", 1, 1, 1, 70, {"heal": 6, "medCooldown": 7, "stackMax": 3}, ["sport"], ["med_case", "wardrobe"], "校医院标配宽绷带，稳妥回复 6 点生命。"),
    ("med_ice_pack", 126, "去负重冷敷贴", "CONSUMABLE", 1, 1, 2, 130, {"heal": 3, "ignoreOverweightSec": 45, "medCooldown": 8, "stackMax": 2}, ["sport"], ["med_case", "wardrobe"], "45 秒内无视 48 格以上超重减速，背大红撤离神器。"),
    ("med_field_kit", 134, "校医野战急救包", "CONSUMABLE", 2, 2, 1, 260, {"heal": 10, "medCooldown": 10, "stackMax": 1}, ["food"], ["med_case"], "扎实回血 10 点，面对区域首领时的保底血线。"),
    ("med_adrenaline", 138, "高浓度提神针剂", "CONSUMABLE", 3, 1, 1, 520, {"heal": 8, "speedSec": 30, "ignoreOverweightSec": 30, "medCooldown": 10, "stackMax": 2}, ["food"], ["med_case", "strongbox"], "注射后立刻回血并进入 30 秒高机动状态，绝境冲撤离点利器。"),
    ("med_eyedrops", 136, "清神防暗影滴眼液", "CONSUMABLE", 2, 1, 1, 210, {"heal": 2, "clearDarkness": True, "resistDarkSec": 60, "medCooldown": 8, "stackMax": 2}, ["food"], ["med_case", "drawer"], "驱散第十三号柜与异怪施加的暗影失明效果。"),

    # --- B. 10 张多耐久门禁房卡 + 4 种常规通行票 (14) ---
    ("key_closed_stack_red", 92, "闭架特藏红卡", "KEYCARD", 5, 1, 1, 4600, {"maxUses": 3, "roomId": "r00", "cardTier": "red"}, ["archive"], ["wardrobe", "drawer", "express"], "开启「r00 李文正·闭架书库」红卡密室（3 次耐久，可进安全箱）。"),
    ("key_supercomp_red", None, "超算枢纽红卡", "KEYCARD", 5, 1, 1, 4800, {"maxUses": 3, "roomId": "r32", "cardTier": "red"}, ["tech"], ["wardrobe", "server", "express"], "开启「r32 信息·电子实验室」红卡密室（3 次耐久，可进安全箱）。"),
    ("key_jtb_vip_red", 53, "VIP 调音室红卡", "KEYCARD", 5, 1, 1, 4400, {"maxUses": 3, "roomId": "r17", "cardTier": "red"}, ["club"], ["wardrobe", "flight", "express"], "开启「r17 焦廷标馆·演出后台」红卡密室（3 次耐久，可进安全箱）。"),
    ("key_jizhong_red", None, "纪忠禁闭档案红卡", "KEYCARD", 5, 1, 1, 4500, {"maxUses": 3, "roomId": "r04", "cardTier": "red"}, ["study"], ["wardrobe", "drawer"], "开启「r04 纪忠·讲义室密档间」红卡密室（3 次耐久，可进安全箱）。"),
    ("key_clinic_gold", None, "特药隔离库金卡", "KEYCARD", 4, 1, 1, 2200, {"maxUses": 4, "roomId": "r31", "cardTier": "gold"}, ["food"], ["wardrobe", "med_case"], "开启「r31 校医院·恢复室」金卡密室（4 次耐久）。"),
    ("key_cleanroom_gold", None, "无尘超净间金卡", "KEYCARD", 4, 1, 1, 2400, {"maxUses": 4, "roomId": "r53", "cardTier": "gold"}, ["tech"], ["wardrobe", "toolbox"], "开启「r53 电工电子·焊接工坊」金卡密室（4 次耐久）。"),
    ("key_champion_gold", None, "冠军密库金卡", "KEYCARD", 4, 1, 1, 2300, {"maxUses": 4, "roomId": "r21", "cardTier": "gold"}, ["sport"], ["wardrobe", "flight"], "开启「r21 体育馆·冠军展厅」金卡密室（4 次耐久）。"),
    ("key_zhongshan_gold", 261, "钟山暗室金卡", "KEYCARD", 4, 1, 1, 2250, {"maxUses": 4, "roomId": "r57", "cardTier": "gold"}, ["archive"], ["wardrobe", "drawer"], "开启「r57 钟山·印谱室」金卡密室（4 次耐久）。"),
    ("key_coldroom_purple", None, "食堂冷库紫卡", "KEYCARD", 3, 1, 1, 950, {"maxUses": 2, "roomId": "r13", "cardTier": "purple"}, ["food"], ["wardrobe", "express"], "开启「r13 橘园·后厨秘库」紫卡密室（2 次耐久，新人友好）。"),
    ("key_clubvault_purple", None, "百团总库紫卡", "KEYCARD", 3, 1, 1, 980, {"maxUses": 2, "roomId": "r48", "cardTier": "purple"}, ["club"], ["wardrobe", "express"], "开启「r48 大活·海报总仓」紫卡密室（2 次耐久）。"),
    ("pass_campus_card", 32, "校园一卡通", "KEYCARD", 2, 1, 1, 0, {"raidOnly": True, "noSafe": True, "busPass": True}, [], ["wardrobe", "drawer", "express", "loose_std"], "当局有效，站台刷卡乘校车，限乘一次。"),
    ("pass_no_run", 70, "免跑操撤离券", "KEYCARD", 3, 1, 1, 520, {"altExitPass": True}, ["sport"], ["wardrobe", "drawer", "flight"], "提交即可开启金色条件撤离点。"),
    ("pass_parcel_code", 76, "东门加急提货码", "KEYCARD", 1, 1, 1, 120, {"eventTicket": "parcel"}, ["parcel"], ["express", "wardrobe"], "东门快递站加急提货凭证。"),
    ("pass_locker13_beacon", None, "十三号柜共鸣信标", "KEYCARD", 4, 1, 1, 1800, {"boostLocker13": True}, ["archive"], [], "仅从第九席处兑换：携带出击使本局第十三号柜刷新率提升至 75%。"),

    # --- C. 工贸与科研流通件 (20 + 4 API + 1 GPU + 1 Sealed = 26) ---
    ("part_fiber_patch", 231, "单模光纤跳线", "TRADE_PART", 1, 1, 1, 165, {}, ["tech"], ["server", "toolbox"], "湖蓝色接口跳线，机房与工作站常用通信零件。"),
    ("part_micro_servo", 226, "高精度微型舵机", "TRADE_PART", 1, 2, 1, 210, {}, ["tech"], ["toolbox", "express"], "航模与机器人底盘核心驱动件。"),
    ("part_usb_hub", 208, "工业七口集线器", "TRADE_PART", 1, 2, 1, 180, {}, ["tech"], ["server", "drawer"], "带独立开关的铝壳集线器。"),
    ("part_powerbank", 28, "快充大容量移动电源", "TRADE_PART", 1, 2, 1, 175, {}, ["dorm"], ["wardrobe", "express"], "通宵图书馆必备，还剩四格满电。"),
    ("part_micro_sd", 213, "高速加密存储卡", "TRADE_PART", 2, 1, 1, 320, {}, ["tech"], ["server", "drawer", "wardrobe"], "卡套里藏着实验原始波形数据。"),
    ("part_walkie", 214, "社团双频对讲机", "TRADE_PART", 2, 1, 2, 420, {}, ["club"], ["flight", "wardrobe"], "迎新频道至今还能听见轻微电流声。"),
    ("part_solder_station", 229, "便携恒温实验焊台", "TRADE_PART", 2, 2, 2, 780, {}, ["tech"], ["toolbox"], "焊接工坊主力器材，台面还留着一颗锡珠。"),
    ("part_hdd_encrypted", 44, "防震加密移动硬盘", "TRADE_PART", 2, 1, 1, 340, {}, ["tech"], ["server", "drawer"], "贴着“真的终稿”标签的金属硬盘。"),
    ("part_action_cam", 215, "广角运动记录仪", "TRADE_PART", 2, 2, 1, 560, {}, ["sport"], ["flight", "wardrobe"], "防抖镜头清晰录下了夜骑回廊。"),
    ("part_lab_logbook", 201, "加密手写实验日志", "TRADE_PART", 3, 2, 2, 1280, {}, ["study", "tech"], ["drawer", "server", "instrument"], "第三十七次试验旁画着笑脸，唐栩高价收购。"),
    ("part_lake_bathymetry", 202, "九龙湖底等深线测绘图", "TRADE_PART", 3, 2, 2, 1950, {}, ["archive"], ["drawer", "flight"], "至善亭周边水纹被铅笔细细描过。"),
    ("part_fold_tablet", 217, "实验室防摔折叠平板", "TRADE_PART", 3, 2, 2, 1820, {}, ["tech"], ["server", "strongbox"], "工业三防外壳，锁屏是四个人的排班表。"),
    ("part_bridge_truss", 233, "桥梁荷载测试桁架", "TRADE_PART", 3, 3, 2, 1720, {}, ["tech"], ["toolbox", "instrument"], "土木系精密模型件，桁架下悬着配重块。"),
    ("part_full_gpa", 22, "烫金满绩成绩单原件", "TRADE_PART", 3, 1, 2, 1100, {}, ["study"], ["drawer", "strongbox"], "四个学期终于等到这一张，可交委托亦可直接变现。"),
    ("part_unposted_letter", 82, "未寄出的火漆挂号信", "TRADE_PART", 3, 2, 1, 860, {}, ["parcel"], ["express", "drawer"], "抬头写了三次，落款依然空白。"),
    ("part_catia_dongle", 287, "CATIA 工程加密狗", "TRADE_PART", 4, 1, 2, 2650, {}, ["tech"], ["server", "instrument"], "最近打开的装配体叫“校车_能转弯了_终版7”。"),
    ("part_fem_module", 288, "有限元仿真计算模块", "TRADE_PART", 3, 1, 2, 1080, {}, ["tech"], ["server"], "应力云图最红处，是宿舍上铺挂书包的栏杆。"),
    ("part_eda_module", 289, "高速电路仿真密钥", "TRADE_PART", 3, 1, 2, 920, {}, ["tech"], ["server"], "仿真全绿通过，实物还在等东门快递。"),
    ("part_exam_60", 295, "恰好六十分的批注答卷", "TRADE_PART", 4, 1, 2, 4800, {}, ["study"], ["drawer", "strongbox"], "卷尾那一分旁批着“九曲桥画得好”。"),
    ("part_sealed_crate", 317, "封存科研运输箱（3×3）", "TRADE_PART", 3, 3, 3, 0, {"noSafe": True, "sealedBox": True, "raidOnly": True}, [], [], "潜行右键整箱背走，背负时每 15 秒发出轻脉冲，撤离后自动拆封。"),
    ("api_trial", 280, "大模型 API 试用额度卡", "TRADE_PART", 1, 1, 1, 95, {"apiToken": True, "noSafe": True}, ["tech"], ["server"], "1 万至 900 万 Token，局外投入算力工作站。"),
    ("api_standard", 281, "大模型 API 标准额度卡", "TRADE_PART", 2, 1, 1, 260, {"apiToken": True, "noSafe": True}, ["tech"], ["server"], "900 万至 2,000 万 Token，局外投入算力工作站。"),
    ("api_research", 282, "大模型 API 科研额度卡", "TRADE_PART", 3, 1, 1, 680, {"apiToken": True, "noSafe": True}, ["tech"], ["server"], "2,000 万至 4,500 万 Token，局外投入算力工作站。"),
    ("api_cluster", 283, "大模型 API 集群额度卡", "TRADE_PART", 4, 1, 1, 1650, {"apiToken": True, "noSafe": True}, ["tech"], ["server", "strongbox"], "4,500 万至 1 亿 Token，机房风扇全速运转的证明。"),
    ("part_campus_gpu", 290, "校园算力 GPU 加速卡", "TRADE_PART", 4, 2, 2, 3800, {"workstationGpu": True}, ["tech"], ["server", "instrument", "strongbox"], "永久安装至工作站加速解题（最多 3 张），多余可高价变现或赠唐栩。"),
]


def build_catalog(old_prizes: list[dict]) -> dict:
    items = []
    seen_keys = set()
    legacy_mapped: dict[int, dict] = {}

    for row in COLLECTIBLES_RAW:
        key, leg, name, series, set_id, tier, w, h, price, disp, qg, fav, pools, flags, story = row
        assert key not in seen_keys, f"Duplicate key {key}"
        seen_keys.add(key)
        assert 1 <= w <= 3 and 1 <= h <= 3 and w * h <= 6, f"Bad size {key}"
        t_name, t_color = TIERS[tier]
        item = {
            "key": key,
            "legacyId": leg,
            "name": name,
            "domain": "COLLECTIBLE",
            "series": series,
            "setId": set_id,
            "tier": tier,
            "tierName": t_name,
            "color": t_color,
            "size": [w, h],
            "price": price,
            "pricePerCell": round(price / (w * h), 1),
            "displayMode": disp,
            "questGroups": qg,
            "favContacts": fav,
            "pools": pools,
            "flags": flags,
            "story": story,
        }
        items.append(item)
        if leg is not None:
            assert leg not in legacy_mapped, f"Duplicate legacyId {leg}"
            legacy_mapped[leg] = {"action": "KEEP_UPGRADE", "targetKey": key}

    for row in FUNCTIONAL_RAW:
        key, leg, name, domain, tier, w, h, price, extra, qg, pools, story = row
        assert key not in seen_keys, f"Duplicate key {key}"
        seen_keys.add(key)
        assert 1 <= w <= 3 and 1 <= h <= 3 and (w * h <= 6 or key == "part_sealed_crate"), f"Bad size {key}"
        t_name, t_color = TIERS[tier]
        item = {
            "key": key,
            "legacyId": leg,
            "name": name,
            "domain": domain,
            "series": "",
            "setId": "",
            "tier": tier,
            "tierName": t_name,
            "color": t_color,
            "size": [w, h],
            "price": price,
            "pricePerCell": round(price / (w * h), 1),
            "displayMode": "none",
            "questGroups": qg,
            "favContacts": [],
            "pools": pools,
            "flags": [k for k, v in extra.items() if v is True],
            "extra": extra,
            "story": story,
        }
        items.append(item)
        if leg is not None:
            assert leg not in legacy_mapped, f"Duplicate legacyId {leg}"
            act = {
                "CONSUMABLE": "CONVERT_SUPPLY",
                "KEYCARD": "CONVERT_KEYCARD",
                "TRADE_PART": "CONVERT_TRADE",
            }[domain]
            legacy_mapped[leg] = {"action": act, "targetKey": key}

    # Explicit conversion/compensation for every remaining legacy ID in 0..317
    extra_map = {
        3: ("CONVERT_SUPPLY", "food_riceball"),
        79: ("CONVERT_SUPPLY", "food_egg_pancake"),
        156: ("CONVERT_SUPPLY", "food_riceball"),
        157: ("CONVERT_SUPPLY", "food_soymilk"),
        158: ("CONVERT_SUPPLY", "food_soymilk"),
        159: ("CONVERT_SUPPLY", "food_riceball"),
        160: ("CONVERT_SUPPLY", "food_soymilk"),
        161: ("CONVERT_SUPPLY", "food_egg_pancake"),
        162: ("CONVERT_SUPPLY", "food_egg_pancake"),
        163: ("CONVERT_SUPPLY", "food_sport_drink"),
        164: ("CONVERT_SUPPLY", "food_egg_pancake"),
        165: ("CONVERT_SUPPLY", "food_egg_pancake"),
        167: ("CONVERT_SUPPLY", "food_bento_box"),
        168: ("CONVERT_SUPPLY", "food_egg_pancake"),
        169: ("CONVERT_SUPPLY", "food_bento_box"),
        170: ("CONVERT_SUPPLY", "food_bento_box"),
        127: ("CONVERT_SUPPLY", "med_patch"),
        128: ("CONVERT_SUPPLY", "med_bandage"),
        129: ("CONVERT_SUPPLY", "med_bandage"),
        130: ("CONVERT_SUPPLY", "med_bandage"),
        131: ("CONVERT_SUPPLY", "med_ice_pack"),
        132: ("CONVERT_SUPPLY", "med_field_kit"),
        133: ("CONVERT_SUPPLY", "med_field_kit"),
        135: ("CONVERT_SUPPLY", "med_adrenaline"),
        137: ("CONVERT_SUPPLY", "med_field_kit"),
        # Preserve high-sentiment legacy items by mapping into their upgraded counterparts
        46: ("KEEP_UPGRADE", "c094_lwz_diorama"),
        47: ("KEEP_UPGRADE", "c066_carbon_chassis"),
        80: ("KEEP_UPGRADE", "c015_wax_seal_box"),
        83: ("KEEP_UPGRADE", "c075_envelope_1988"),
        88: ("KEEP_UPGRADE", "c080_campus_map_v1"),
        89: ("KEEP_UPGRADE", "c081_bridge_silver"),
        95: ("KEEP_UPGRADE", "c084_rare_book"),
        107: ("KEEP_UPGRADE", "c085_bingwen_medallion"),
        110: ("KEEP_UPGRADE", "c084_rare_book"),
        114: ("KEEP_UPGRADE", "c075_envelope_1988"),
        117: ("KEEP_UPGRADE", "c091_zhishan_seal"),
        118: ("KEEP_UPGRADE", "c108_star_orrery"),
        121: ("KEEP_UPGRADE", "c107_tide_glass"),
        152: ("KEEP_UPGRADE", "c108_star_orrery"),
        187: ("KEEP_UPGRADE", "c022_garden_musicbox"),
        228: ("KEEP_UPGRADE", "c056_steel_caliper"),
        232: ("KEEP_UPGRADE", "c064_oscilloscope"),
        234: ("KEEP_UPGRADE", "c067_chip_sample"),
        264: ("KEEP_UPGRADE", "c078_jtb_stub"),
        265: ("KEEP_UPGRADE", "c091_zhishan_seal"),
        270: ("KEEP_UPGRADE", "c079_pine_amber"),
        274: ("KEEP_UPGRADE", "c079_pine_amber"),
        296: ("KEEP_UPGRADE", "c085_bingwen_medallion"),
        297: ("KEEP_UPGRADE", "c106_floating_key"),
    }
    for leg, (act, target) in extra_map.items():
        assert leg not in legacy_mapped, f"Overlap on legacyId {leg}"
        assert target in seen_keys, f"Unknown target {target}"
        legacy_mapped[leg] = {"action": act, "targetKey": target}

    legacy_table = []
    for old in old_prizes:
        oid = old["id"]
        if oid in legacy_mapped:
            entry = {"legacyId": oid, "legacyName": old["name"], **legacy_mapped[oid]}
        else:
            comp = max(30, round(old["price"] * 1.2))
            entry = {
                "legacyId": oid,
                "legacyName": old["name"],
                "action": "COMPENSATE_CASH",
                "compensateCash": comp,
            }
        legacy_table.append(entry)

    # Sanity checks
    collectibles = [x for x in items if x["domain"] == "COLLECTIBLE"]
    assert len(collectibles) == 126, f"Expected 126 collectibles, got {len(collectibles)}"
    assert len(legacy_table) == len(old_prizes) == 318
    for g in ("food", "study", "dorm", "tech", "club", "sport", "parcel", "archive"):
        eligible = [x for x in items if g in x["questGroups"] and x["size"][0] * x["size"][1] <= 3]
        assert len(eligible) >= 2, f"Quest group {g} lacks small items"

    return {
        "schema": 21,
        "summary": {
            "totalItems": len(items),
            "collectibles": len(collectibles),
            "byDomain": dict(Counter(x["domain"] for x in items)),
            "collectiblesByTier": dict(sorted(Counter(x["tier"] for x in collectibles).items())),
            "collectiblesBySeries": dict(Counter(x["series"] for x in collectibles)),
        },
        "series": SERIES_META,
        "sets": COLLECTION_SETS,
        "items": items,
        "legacyMigration": legacy_table,
    }


def build_containers() -> dict:
    # Tuned for: serious raid (8 T1/T2 + 1~2 server/flight + 1 strongbox/keycard room)
    # => ~5-8 Golds, 1-2 Regular Reds, 5%-8% Prestige Red hit rate per raid!
    return {
        "schema": 21,
        "revealTimingsMs": {
            "0": 200,
            "1": 220,
            "2": 380,
            "3": 550,
            "4": 800,
            "5": 1100,
            "6": 1450,
        },
        "families": [
            {
                "id": "loose_std",
                "name": "桌面常规补给",
                "tierClass": "T0",
                "openMode": "INSTANT",
                "lockTicks": 0,
                "alertTick": -1,
                "alertRadius": 0,
                "allowPack3x3": False,
                "rolls": [1, 1],
                "guaranteedMinTier": 0,
                "tierWeights": {"0": 50, "1": 34, "2": 13, "3": 3, "4": 0, "5": 0, "6": 0},
                "domainWeights": {"CONSUMABLE": 78, "KEYCARD": 8, "TRADE_PART": 14, "COLLECTIBLE": 0},
            },
            {
                "id": "loose_hi",
                "name": "展台明牌高光点",
                "tierClass": "T0",
                "openMode": "INSTANT",
                "lockTicks": 0,
                "alertTick": -1,
                "alertRadius": 0,
                "allowPack3x3": False,
                "rolls": [1, 1],
                "guaranteedMinTier": 2,
                "tierWeights": {"2": 42, "3": 29, "4": 22.3, "5": 6.5, "6": 0.2},
                "domainWeights": {"COLLECTIBLE": 82, "KEYCARD": 8, "TRADE_PART": 10},
            },
            {
                "id": "wardrobe",
                "name": "个人储物格 / 挂衣架",
                "tierClass": "T1",
                "openMode": "STREAM",
                "lockTicks": 30,
                "alertTick": -1,
                "alertRadius": 0,
                "allowPack3x3": False,
                "rolls": [2, 3],
                "guaranteedMinTier": 1,
                "tierWeights": {"1": 48, "2": 32, "3": 13, "4": 6.26, "5": 0.7, "6": 0.04},
                "keycardBonusChance": 0.10,
                "domainWeights": {"COLLECTIBLE": 74, "KEYCARD": 4, "TRADE_PART": 14, "CONSUMABLE": 8},
            },
            {
                "id": "express",
                "name": "东门快递箱 / 周转箱",
                "tierClass": "T1",
                "openMode": "STREAM",
                "lockTicks": 30,
                "alertTick": -1,
                "alertRadius": 0,
                "allowPack3x3": False,
                "rolls": [2, 3],
                "guaranteedMinTier": 1,
                "tierWeights": {"1": 45, "2": 32, "3": 14, "4": 7.85, "5": 1.1, "6": 0.05},
                "keycardBonusChance": 0.05,
                "domainWeights": {"COLLECTIBLE": 68, "TRADE_PART": 24, "KEYCARD": 3, "CONSUMABLE": 5},
            },
            {
                "id": "drawer",
                "name": "办公抽屉 / 档案文件箱",
                "tierClass": "T1",
                "openMode": "STREAM",
                "lockTicks": 44,
                "alertTick": -1,
                "alertRadius": 0,
                "allowPack3x3": False,
                "rolls": [2, 4],
                "guaranteedMinTier": 1,
                "tierWeights": {"1": 40, "2": 33, "3": 17, "4": 9.06, "5": 0.9, "6": 0.04},
                "keycardBonusChance": 0.06,
                "domainWeights": {"COLLECTIBLE": 72, "TRADE_PART": 20, "KEYCARD": 4, "CONSUMABLE": 4},
            },
            {
                "id": "med_case",
                "name": "校医野战急救箱",
                "tierClass": "T2",
                "openMode": "STREAM",
                "lockTicks": 70,
                "alertTick": -1,
                "alertRadius": 10,
                "allowPack3x3": False,
                "rolls": [2, 4],
                "guaranteedMinTier": 1,
                "tierWeights": {"0": 18, "1": 30, "2": 30, "3": 16, "4": 5.15, "5": 0.8, "6": 0.05},
                "domainWeights": {"CONSUMABLE": 78, "COLLECTIBLE": 18, "KEYCARD": 4},
            },
            {
                "id": "toolbox",
                "name": "重型工科工具柜",
                "tierClass": "T2",
                "openMode": "STREAM",
                "lockTicks": 90,
                "alertTick": 35,
                "alertRadius": 14,
                "allowPack3x3": False,
                "rolls": [3, 5],
                "guaranteedMinTier": 2,
                "tierWeights": {"1": 18, "2": 29, "3": 29, "4": 20.9, "5": 3.0, "6": 0.10},
                "domainWeights": {"COLLECTIBLE": 60, "TRADE_PART": 37, "KEYCARD": 3},
            },
            {
                "id": "server",
                "name": "服务器机柜 / 实验室主机",
                "tierClass": "T2",
                "openMode": "STREAM",
                "lockTicks": 110,
                "alertTick": 40,
                "alertRadius": 14,
                "allowPack3x3": False,
                "rolls": [3, 5],
                "guaranteedMinTier": 2,
                "tierWeights": {"1": 13, "2": 25, "3": 29, "4": 26.35, "5": 6.5, "6": 0.15},
                "domainWeights": {"COLLECTIBLE": 56, "TRADE_PART": 41, "KEYCARD": 3},
            },
            {
                "id": "flight",
                "name": "巡演黑曜航空箱",
                "tierClass": "T2",
                "openMode": "STREAM",
                "lockTicks": 110,
                "alertTick": 40,
                "alertRadius": 14,
                "allowPack3x3": False,
                "rolls": [3, 5],
                "guaranteedMinTier": 2,
                "tierWeights": {"1": 14, "2": 25, "3": 30, "4": 25.38, "5": 5.5, "6": 0.12},
                "domainWeights": {"COLLECTIBLE": 84, "TRADE_PART": 12, "KEYCARD": 4},
            },
            {
                "id": "strongbox",
                "name": "双门密码保险柜",
                "tierClass": "T3",
                "openMode": "LOCKED_THEN_REVEAL",
                "lockTicks": 180,
                "alertTick": 60,
                "alertRadius": 28,
                "allowPack3x3": False,
                "rolls": [4, 6],
                "guaranteedMinTier": 4,
                "keycardRoomRedBoost": 1.45,
                "tierWeights": {"2": 14, "3": 29, "4": 45.45, "5": 11.0, "6": 0.55},
                "domainWeights": {"COLLECTIBLE": 88, "TRADE_PART": 9, "KEYCARD": 3},
            },
            {
                "id": "instrument",
                "name": "封存科研运输箱",
                "tierClass": "T3",
                "openMode": "LOCKED_THEN_REVEAL",
                "lockTicks": 240,
                "alertTick": 80,
                "alertRadius": 28,
                "allowPack3x3": True,
                "carryPulseTicks": 300,
                "rolls": [3, 5],
                "guaranteedMinTier": 4,
                "tierWeights": {"2": 12, "3": 27, "4": 46.55, "5": 14.0, "6": 0.45},
                "domainWeights": {"COLLECTIBLE": 76, "TRADE_PART": 24},
            },
            {
                "id": "locker13",
                "name": "第十三号收容柜",
                "tierClass": "T3",
                "openMode": "LOCKED_THEN_REVEAL",
                "lockTicks": 130,
                "alertTick": 25,
                "alertRadius": 24,
                "darknessTicks": 80,
                "allowPack3x3": False,
                "rolls": [2, 2],
                "guaranteedItem": "c113_future_photo",
                "guaranteedMinTier": 5,
                "tierWeights": {"4": 62, "5": 36.2, "6": 1.8},
                "domainWeights": {"COLLECTIBLE": 100},
            },
            {
                "id": "suitcase",
                "name": "毕业生行李箱",
                "tierClass": "SPECIAL",
                "openMode": "STREAM",
                "lockTicks": 80,
                "alertTick": -1,
                "alertRadius": 0,
                "allowPack3x3": False,
                "rolls": [3, 4],
                "guaranteedMinTier": 2,
                "tierWeights": {"2": 36, "3": 39, "4": 20.5, "5": 4.5, "6": 0.0},
                "domainWeights": {"COLLECTIBLE": 90, "TRADE_PART": 10},
            },
        ],
    }


def build_keycard_rooms(jiulong: dict) -> dict:
    rooms = jiulong["rooms"]
    specs = [
        (0, "key_closed_stack_red", "red", 3, "闭架玻璃门直视中心展台", ["strongbox", "flight", "loose_hi", "loose_hi"]),
        (32, "key_supercomp_red", "red", 3, "防辐射玻璃窗望见机柜与桌面", ["server", "server", "instrument", "strongbox"]),
        (17, "key_jtb_vip_red", "red", 3, "舞台侧门玻璃孔直望留声机底座", ["flight", "flight", "strongbox", "loose_hi"]),
        (4, "key_jizhong_red", "red", 3, "磨砂窗剪影可辨保险柜或13号柜", ["strongbox", "drawer", "drawer", "flight"]),
        (31, "key_clinic_gold", "gold", 4, "病房观察窗正对主药柜与急救桌", ["med_case", "med_case", "strongbox", "loose_hi"]),
        (53, "key_cleanroom_gold", "gold", 4, "防静电观察窗直望封存科研箱", ["instrument", "toolbox", "toolbox", "server"]),
        (21, "key_champion_gold", "gold", 4, "展厅玻璃橱窗直接望见奖杯底座", ["strongbox", "flight", "flight", "loose_hi"]),
        (57, "key_zhongshan_gold", "gold", 4, "木格窗缝可瞄见朱砂案几反光", ["strongbox", "drawer", "drawer", "loose_hi"]),
        (13, "key_coldroom_purple", "purple", 2, "不锈钢小方窗直望冷库高光台", ["flight", "loose_hi", "loose_std", "loose_std"]),
        (48, "key_clubvault_purple", "purple", 2, "门廊玻璃直望海报堆后航空箱", ["flight", "flight", "wardrobe", "express"]),
    ]
    out = []
    for idx, card_key, card_tier, max_uses, peek_desc, guarantees in specs:
        r = rooms[idx]
        out.append({
            "roomIndex": idx,
            "roomId": f"r{idx:02d}",
            "roomName": r["name"],
            "center": [r["x"], r["y"], r["z"]],
            "keycardKey": card_key,
            "cardTier": card_tier,
            "maxUses": max_uses,
            "peekWindowHint": peek_desc,
            "guaranteedContainers": guarantees,
            "redBoostMultiplier": 1.55 if card_tier == "red" else 1.35 if card_tier == "gold" else 1.15,
        })
    return {"schema": 21, "rooms": out}


def build_contacts_economy(catalog: dict) -> dict:
    valid_keys = {x["key"] for x in catalog["items"]}
    contacts = [
        {
            "id": 0,
            "faction": "校卫队",
            "resident": "周砚",
            "greeting": "那两张工牌，哪张才是我的？",
            "favSeries": ["club_stage"],
            "favBonusMultiplier": 2.0,
            "generalMultiplier": 1.0,
            "storyUnlock": {"rank": 3, "id": "bond_0_badges", "title": "两张工牌的真相"},
            "exchanges": [
                {"itemKey": "key_champion_gold", "rankReq": 2, "valuePoints": 1800, "cashFallback": 2200},
                {"itemKey": "key_jizhong_red", "rankReq": 3, "valuePoints": 3600, "cashFallback": 4500},
                {"itemKey": "pass_no_run", "rankReq": 1, "valuePoints": 400, "cashFallback": 520},
            ],
        },
        {
            "id": 1,
            "faction": "科研联合组",
            "resident": "唐栩",
            "greeting": "如果仪表指向昨天，先记录，别调零。",
            "favSeries": ["hardcore_eng"],
            "favBonusMultiplier": 2.0,
            "generalMultiplier": 1.0,
            "storyUnlock": {"rank": 3, "id": "bond_1_meter", "title": "停在昨天的仪表"},
            "exchanges": [
                {"itemKey": "key_cleanroom_gold", "rankReq": 2, "valuePoints": 1900, "cashFallback": 2400},
                {"itemKey": "key_supercomp_red", "rankReq": 3, "valuePoints": 3800, "cashFallback": 4800},
                {"itemKey": "part_campus_gpu", "rankReq": 4, "valuePoints": 3200, "cashFallback": 3800},
            ],
        },
        {
            "id": 2,
            "faction": "校医院",
            "resident": "林禾",
            "greeting": "不管谁在外面敲门，先问他冷不冷。",
            "favSeries": ["life_cats"],
            "favBonusMultiplier": 1.8,
            "generalMultiplier": 1.0,
            "storyUnlock": {"rank": 3, "id": "bond_2_cold", "title": "敲门前先问冷不冷"},
            "exchanges": [
                {"itemKey": "med_adrenaline", "rankReq": 1, "valuePoints": 380, "cashFallback": 500},
                {"itemKey": "med_eyedrops", "rankReq": 1, "valuePoints": 160, "cashFallback": 210},
                {"itemKey": "key_clinic_gold", "rankReq": 2, "valuePoints": 1750, "cashFallback": 2200},
            ],
        },
        {
            "id": 3,
            "faction": "后勤保障组",
            "resident": "许师傅",
            "greeting": "先吃口热的，我这儿还留着灯。",
            "favSeries": ["life_cats"],
            "favBonusMultiplier": 2.0,
            "generalMultiplier": 1.0,
            "storyUnlock": {"rank": 3, "id": "bond_3_lamp", "title": "留灯的理由"},
            "exchanges": [
                {"itemKey": "key_coldroom_purple", "rankReq": 1, "valuePoints": 700, "cashFallback": 950},
                {"itemKey": "food_bento_box", "rankReq": 0, "valuePoints": 150, "cashFallback": 200},
                {"itemKey": "med_ice_pack", "rankReq": 1, "valuePoints": 100, "cashFallback": 130},
            ],
        },
        {
            "id": 4,
            "faction": "学生自治会",
            "resident": "小满",
            "greeting": "海报上的空白，能不能留到毕业再填？",
            "favSeries": ["club_stage"],
            "favBonusMultiplier": 2.0,
            "generalMultiplier": 1.0,
            "storyUnlock": {"rank": 3, "id": "bond_4_poster", "title": "海报上的留白"},
            "exchanges": [
                {"itemKey": "key_clubvault_purple", "rankReq": 1, "valuePoints": 720, "cashFallback": 980},
                {"itemKey": "key_jtb_vip_red", "rankReq": 3, "valuePoints": 3500, "cashFallback": 4400},
            ],
        },
        {
            "id": 5,
            "faction": "校史档案组",
            "resident": "沈苇",
            "greeting": "档案袋里夹着两张同名的借书条。",
            "favSeries": ["century_hist"],
            "favBonusMultiplier": 2.0,
            "generalMultiplier": 1.0,
            "storyUnlock": {"rank": 3, "id": "bond_5_slip", "title": "两张同名的借书条"},
            "exchanges": [
                {"itemKey": "key_zhongshan_gold", "rankReq": 2, "valuePoints": 1800, "cashFallback": 2250},
                {"itemKey": "key_closed_stack_red", "rankReq": 3, "valuePoints": 3700, "cashFallback": 4600},
            ],
        },
        {
            "id": 6,
            "faction": "地下交易网络",
            "resident": "阿秤",
            "greeting": "账本上那一毛钱，谁也别替我划掉。",
            "favSeries": ["miniatures"],
            "favBonusMultiplier": 1.5,
            "generalMultiplier": 1.2,
            "storyUnlock": {"rank": 3, "id": "bond_6_ledger", "title": "账本上划不掉的一毛钱"},
            "exchanges": [
                {"itemKey": "pass_no_run", "rankReq": 1, "valuePoints": 420, "cashFallback": 520},
                {"itemKey": "key_coldroom_purple", "rankReq": 1, "valuePoints": 800, "cashFallback": 950},
                {"itemKey": "key_supercomp_red", "rankReq": 4, "valuePoints": 4200, "cashFallback": 4800},
            ],
        },
        {
            "id": 7,
            "faction": "未知组织",
            "resident": "第九席",
            "greeting": "第九个座位上，从来没有人坐过。",
            "favSeries": ["bell_anomaly"],
            "favBonusMultiplier": 2.2,
            "generalMultiplier": 0.9,
            "storyUnlock": {"rank": 3, "id": "bond_7_seat", "title": "第九个空座位"},
            "exchanges": [
                {"itemKey": "pass_locker13_beacon", "rankReq": 2, "valuePoints": 1400, "cashFallback": 1800},
                {"itemKey": "med_eyedrops", "rankReq": 1, "valuePoints": 150, "cashFallback": 210},
            ],
        },
    ]
    for c in contacts:
        for ex in c["exchanges"]:
            assert ex["itemKey"] in valid_keys, f"Invalid exchange itemKey {ex['itemKey']}"
    return {
        "schema": 21,
        "rankThresholds": [0, 8, 20, 40, 68, 100],
        "rankLabels": ["初识", "熟面孔", "可靠", "信赖", "知己", "同行者"],
        "affinityPerPriceDivisor": 340,
        "minAffinityPerGift": 2,
        "maxAffinityPerGift": 9,
        "lockLastMuseumCopyByDefault": True,
        "contacts": contacts,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="Verify generated JSON matches disk without writing")
    args = parser.parse_args()

    old_prizes = json.loads((RES / "prizes.json").read_text(encoding="utf-8"))
    jiulong = json.loads((RES / "jiulong.json").read_text(encoding="utf-8"))

    catalog = build_catalog(old_prizes)
    containers = build_containers()
    keycard_rooms = build_keycard_rooms(jiulong)
    contacts = build_contacts_economy(catalog)

    outputs = {
        RES / "catalog.json": catalog,
        RES / "containers.json": containers,
        RES / "keycard_rooms.json": keycard_rooms,
        RES / "contacts_economy.json": contacts,
    }
    for path, data in outputs.items():
        rendered = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
        if args.check:
            assert path.exists(), f"Missing {path}"
            assert path.read_text(encoding="utf-8") == rendered, f"Out of sync: {path}"
        else:
            path.write_text(rendered, encoding="utf-8")
    print(
        "OK catalog v21:",
        catalog["summary"],
        "| containers:", len(containers["families"]),
        "| keycard_rooms:", len(keycard_rooms["rooms"]),
        "| contacts:", len(contacts["contacts"]),
    )


if __name__ == "__main__":
    main()
