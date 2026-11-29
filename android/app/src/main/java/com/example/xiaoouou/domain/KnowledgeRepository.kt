// 科普级知识，不能替代专业医疗评估。出现指征请及时就医。
package com.example.xiaoouou.domain

data class KnowledgeItem(
    val title: String,
    val content: String,
    val keywords: List<String>,
    val isEmergency: Boolean,
    /**
     * 内容出处。用于让用户判断可信度，也便于后续校对。
     * 空字符串表示尚未标注，UI 会提示「未标注来源」。
     */
    val source: String = ""
)

class KnowledgeRepository {

    private val staticList = mutableListOf<KnowledgeItem>()

    init {
        init()
    }

    fun init() {
        staticList.clear()
        staticList.addAll(
            listOf(
                KnowledgeItem(
                    title = "新生儿黄疸",
                    content = "多数出生后2-3天出现，7-10天消退。多吃多排有助消退。出现早、进展快、拒奶嗜睡或白陶土便，建议就医。",
                    keywords = listOf("黄疸", "皮肤黄", "巩膜黄", "黄"),
                    isEmergency = false,
                    source = "中华医学会儿科学分会《新生儿高胆红素血症诊断和治疗专家共识》(2014)"
                ),
                KnowledgeItem(
                    title = "婴儿发热",
                    content = "腋温≥37.3℃为发热。3个月以下发热立即就医，勿自行用药；大婴儿遵医嘱退热。高热惊厥或精神差需急诊。",
                    keywords = listOf("发热", "发烧", "体温", "高烧"),
                    isEmergency = true,
                    source = "《中国儿童发热诊断处理指南》/ WHO《儿童发热管理指南》"
                ),
                KnowledgeItem(
                    title = "物理降温",
                    content = "发热时减少衣物、多喝水，温水擦拭颈部腋下。禁止酒精擦浴和冰敷。持续高热建议就医。",
                    keywords = listOf("物理降温", "降温", "温水擦", "退热"),
                    isEmergency = false,
                    source = "《中国儿童发热诊断处理指南》/ WHO《儿童发热管理指南》"
                ),
                KnowledgeItem(
                    title = "脱水识别",
                    content = "眼窝凹陷、哭无泪、唇干、6小时无尿提示脱水。轻中度首选口服补液盐。血便或呕吐不能进食，立即就医。",
                    keywords = listOf("脱水", "腹泻", "拉肚子", "补液盐"),
                    isEmergency = true,
                    source = "WHO《腹泻治疗指南》/ 中国《儿童腹泻病诊断治疗原则》"
                ),
                KnowledgeItem(
                    title = "母乳喂养",
                    content = "纯母乳至6个月，按需喂养。母亲均衡饮食，乳汁不足时咨询医生，不自行添加配方。乳房红肿发热建议就医。",
                    keywords = listOf("母乳", "喂奶", "母乳喂养", "奶水"),
                    isEmergency = false,
                    source = "WHO《婴幼儿喂养全球战略》/ 中国营养学会《哺乳期妇女膳食指南》"
                ),
                KnowledgeItem(
                    title = "辅食添加",
                    content = "满6个月起添加强化铁辅食，由少到多、一种一种试。1岁前不加盐糖蜂蜜。出现皮疹或呕吐暂停并建议就医。",
                    keywords = listOf("辅食", "添加辅食", "泥", "1岁"),
                    isEmergency = false,
                    source = "WHO《婴幼儿辅食添加指南》/ 中国营养学会《7-24月龄婴幼儿喂养指南》"
                ),
                KnowledgeItem(
                    title = "睡眠安全",
                    content = "仰卧睡、床面硬且无枕头玩具，不与大人同床。睡眠中呼吸暂停、憋气或面色发紫，立即就医。",
                    keywords = listOf("睡眠", "睡觉", "仰卧", "婴儿床"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《婴儿睡眠安全建议》"
                ),
                KnowledgeItem(
                    title = "窒息预防",
                    content = "小物件、塑料袋、绳索远离婴儿；不盖厚被。一旦呛咳不能呼吸、面色发紫，立即呼救并急救。",
                    keywords = listOf("窒息", "异物", "小物件", "危险"),
                    isEmergency = true,
                    source = "美国儿科学会(AAP)《儿童伤害预防指南》"
                ),
                KnowledgeItem(
                    title = "海姆立克急救",
                    content = "异物卡喉无法说话呼吸时：1岁以下拍背加压，1岁以上腹部冲击。急救后仍须就医评估。",
                    keywords = listOf("海姆立克", "卡喉", "呛", "急救"),
                    isEmergency = true,
                    source = "美国心脏协会(AHA)《心肺复苏与心血管急救指南》/ 中国红十字会急救培训指南"
                ),
                KnowledgeItem(
                    title = "烧烫伤处理",
                    content = "立即流动冷水冲10-20分钟，不涂牙膏酱油，不破水泡。面积大、面部或会阴烫伤，立即就医。",
                    keywords = listOf("烫伤", "烧伤", "烫伤处理", "水泡"),
                    isEmergency = true,
                    source = "美国儿科学会(AAP)《儿童伤害预防指南》"
                ),
                KnowledgeItem(
                    title = "跌落防护",
                    content = "床栏、楼梯门、地面防滑。跌落后呕吐、嗜睡、抽搐、意识不清，立即就医拍片。",
                    keywords = listOf("跌落", "摔", "坠", "摔伤"),
                    isEmergency = true,
                    source = "美国儿科学会(AAP)《儿童伤害预防指南》"
                ),
                KnowledgeItem(
                    title = "湿疹护理",
                    content = "保湿是关键，每日多次润肤，避免过热和刺激。渗液、脓疱或扩散加重，建议就医。",
                    keywords = listOf("湿疹", "皮炎", "皮肤干", "痒"),
                    isEmergency = false,
                    source = "《中国特应性皮炎诊疗指南》/ AAP《婴幼儿食物过敏指南》"
                ),
                KnowledgeItem(
                    title = "红屁股",
                    content = "勤换纸尿裤，温水清洗后拍干，涂氧化锌护臀膏。破皮渗液或皮疹扩散，建议就医。",
                    keywords = listOf("红屁股", "红臀", "尿布疹"),
                    isEmergency = false,
                    source = "中华医学会皮肤性病学分会《尿布皮炎诊疗共识》/ AAP 尿布疹护理建议"
                ),
                KnowledgeItem(
                    title = "肠绞痛",
                    content = "多见于3个月内，夜间定时哭闹、双腿蜷缩。飞机抱、按摩、白噪音可缓解。伴发热呕吐血便需就医。",
                    keywords = listOf("肠绞痛", "哭闹", "二月闹", "腹胀"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《婴儿肠绞痛与安抚建议》"
                ),
                KnowledgeItem(
                    title = "普通感冒",
                    content = "多为病毒性，约7-10天自愈。保证休息与液体摄入，不滥用抗生素。呼吸急促、高热不退建议就医。",
                    keywords = listOf("感冒", "流涕", "咳嗽", "打喷嚏"),
                    isEmergency = false,
                    source = "《中国儿童普通感冒规范诊治专家共识》(2013)"
                ),
                KnowledgeItem(
                    title = "鼻塞缓解",
                    content = "生理盐水滴鼻、抬高头部、增加湿度。婴儿呼吸费力、吃奶困难或发热，建议就医。",
                    keywords = listOf("鼻塞", "鼻子堵", "呼吸不畅"),
                    isEmergency = false,
                    source = "《中国儿童普通感冒规范诊治专家共识》(2013)"
                ),
                KnowledgeItem(
                    title = "疫苗接种",
                    content = "按免疫规划按时接种，接种后留观30分钟。发热局部红肿常见；出现高热、抽搐、严重过敏立即就医。",
                    keywords = listOf("疫苗", "接种", "打针", "免疫"),
                    isEmergency = false,
                    source = "《国家免疫规划儿童免疫程序及说明(2021年版)》"
                ),
                KnowledgeItem(
                    title = "脐带护理",
                    content = "保持干燥清洁，尿布不覆盖脐部。脐周红肿、渗液、异味或出血，建议就医。",
                    keywords = listOf("脐带", "肚脐", "脐炎"),
                    isEmergency = false,
                    source = "WHO《新生儿护理建议》/ 《新生儿脐部护理临床实践指南》"
                ),
                KnowledgeItem(
                    title = "便秘判断",
                    content = "便干硬、排便疼痛才算便秘。增加水分、纤维和运动。便中带血、腹胀呕吐或持续无排便，建议就医。",
                    keywords = listOf("便秘", "大便干", "排便困难"),
                    isEmergency = false,
                    source = "《中国儿童功能性便秘诊治指南》/ 罗马IV标准"
                ),
                KnowledgeItem(
                    title = "夜醒安抚",
                    content = "固定睡前程序、白天充足活动、避免过饱过饿。夜醒伴发热、剧烈哭闹或生长落后，建议就医。",
                    keywords = listOf("夜醒", "夜哭", "睡眠倒退", "哄睡"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《婴儿睡眠安全建议》"
                )
            )
        )
        staticList.addAll(
            listOf(
                KnowledgeItem(
                    title = "手足口病",
                    content = "手、足、口腔出现疱疹，伴发热。隔离、清淡饮食、补水。出现高热不退、呕吐、嗜睡、肢体抖动，立即就医。",
                    keywords = listOf("手足口", "疱疹", "口腔疱疹"),
                    isEmergency = false,
                    source = "国家卫健委《手足口病诊疗指南(2018年版)》"
                ),
                KnowledgeItem(
                    title = "幼儿急疹",
                    content = "高热3-5天后热退疹出，多为自限。退热后皮疹通常不痒。持续高热或精神差，建议就医。",
                    keywords = listOf("急疹", "热退疹出", "玫瑰疹"),
                    isEmergency = false,
                    source = "《中华儿科杂志》幼儿急疹诊疗综述 / WHO 儿童发热管理指南"
                ),
                KnowledgeItem(
                    title = "中耳炎信号",
                    content = "抓耳、耳痛、发热、听力下降、耳流脓需就诊。不自行滴耳药。耳后红肿或高热建议就医。",
                    keywords = listOf("中耳炎", "耳朵痛", "听力", "耳流脓"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《儿童急性中耳炎诊疗指南(2013)》"
                ),
                KnowledgeItem(
                    title = "肺炎警示",
                    content = "咳嗽伴呼吸急促、鼻翼扇动、胸凹陷、口唇发紫是危险信号，立即就医，不自行用药。",
                    keywords = listOf("肺炎", "呼吸急促", "喘", "咳嗽"),
                    isEmergency = true,
                    source = "WHO《儿童肺炎管理指南》"
                ),
                KnowledgeItem(
                    title = "水痘护理",
                    content = "隔离至全部结痂，剪短指甲避免抓破，温水沐浴。出现高热、皮疹感染或呼吸困难，建议就医。",
                    keywords = listOf("水痘", "隔离", "结痂"),
                    isEmergency = false,
                    source = "国家卫健委《水痘诊疗方案(2023年版)》"
                ),
                KnowledgeItem(
                    title = "鹅口疮",
                    content = "口腔内白色斑块不易擦去，需医生评估用药。注意奶具消毒。拒食、发热建议就医。",
                    keywords = listOf("鹅口疮", "口腔白斑", "真菌"),
                    isEmergency = false,
                    source = "中华口腔医学会《婴幼儿口腔保健指南》"
                ),
                KnowledgeItem(
                    title = "眼屎增多",
                    content = "少量眼屎正常。大量黄绿色分泌物、眼红、流泪或视力异常，建议就医，不自行滴药。",
                    keywords = listOf("眼屎", "分泌物", "眼红"),
                    isEmergency = false,
                    source = "《中国儿童眼保健指南》/ AAP 婴幼儿眼部护理建议"
                ),
                KnowledgeItem(
                    title = "牙齿护理",
                    content = "第一颗牙萌出后开始清洁，控制含糖食物。牙有白斑、肿胀或疼痛，建议看儿童牙科。",
                    keywords = listOf("牙齿", "龋齿", "牙"),
                    isEmergency = false,
                    source = "中华口腔医学会《婴幼儿口腔保健指南》"
                ),
                KnowledgeItem(
                    title = "刷牙方法",
                    content = "长出乳牙后用含氟牙膏，米粒到豌豆大小，家长协助刷至7岁。吞咽牙膏或牙出血建议咨询医生。",
                    keywords = listOf("刷牙", "牙膏", "含氟"),
                    isEmergency = false,
                    source = "中华口腔医学会《婴幼儿口腔保健指南》"
                ),
                KnowledgeItem(
                    title = "剪指甲",
                    content = "用婴儿指甲刀，平剪不剪边角，避免嵌甲。指甲周围红肿渗液，建议就医。",
                    keywords = listOf("指甲", "剪指甲", "嵌甲"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《婴幼儿日常护理指南》"
                ),
                KnowledgeItem(
                    title = "洗澡要点",
                    content = "水温37-40℃，5-10分钟，每周2-3次即可，洗后保湿。皮肤破损、发热或刚接种疫苗后暂缓。",
                    keywords = listOf("洗澡", "沐浴", "水温"),
                    isEmergency = false,
                    source = "中国妇幼保健协会《婴幼儿洗浴与皮肤护理指南》"
                ),
                KnowledgeItem(
                    title = "穿衣原则",
                    content = "比成人多一层即可，摸后颈判断冷热，避免过厚导致捂热。出现发热伴皮疹建议就医。",
                    keywords = listOf("穿衣", "穿多少", "捂热"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《婴幼儿日常护理指南》"
                ),
                KnowledgeItem(
                    title = "空调使用",
                    content = "26℃左右，避免直吹，定期清洗滤网，注意补水。婴儿烦躁、脱水或发热，建议就医。",
                    keywords = listOf("空调", "温度", "直吹"),
                    isEmergency = false,
                    source = "中国疾病预防控制中心(CDC)《婴幼儿环境与温度管理建议》"
                ),
                KnowledgeItem(
                    title = "蚊虫叮咬",
                    content = "冷敷止痒，避免抓破，使用蚊帐和纱窗。出现大面积肿胀、呼吸困难或过敏样反应，立即就医。",
                    keywords = listOf("蚊虫", "叮咬", "蚊子", "痒"),
                    isEmergency = false,
                    source = "AAP《儿童虫咬与皮肤反应处理建议》"
                ),
                KnowledgeItem(
                    title = "防晒保护",
                    content = "6个月以下避免直射阳光，靠遮阳帽和伞；较大儿童用儿童防晒霜。晒伤起泡建议就医。",
                    keywords = listOf("防晒", "晒伤", "太阳"),
                    isEmergency = false,
                    source = "AAP《儿童防晒与紫外线防护建议》"
                ),
                KnowledgeItem(
                    title = "防溺水",
                    content = "浴缸、水桶、池塘旁须全程看护，1岁以下尤其危险。一旦溺水，立即呼救并就医，即使看似无碍。",
                    keywords = listOf("溺水", "水", "看护", "浴缸"),
                    isEmergency = true,
                    source = "WHO《溺水预防全球报告》/ AAP 儿童水上安全建议"
                ),
                KnowledgeItem(
                    title = "误服药物",
                    content = "药物放在高处锁柜，不称药为糖果。误服立即携带包装就医，不要自行催吐。",
                    keywords = listOf("误服", "吃药", "药物", "中毒"),
                    isEmergency = true,
                    source = "中国疾控中心《儿童中毒预防指南》/ AAP 中毒急救建议"
                ),
                KnowledgeItem(
                    title = "触电预防",
                    content = "插座加保护盖，电线收纳，湿手不碰电器。触电后意识不清或皮肤烧伤，立即就医。",
                    keywords = listOf("触电", "插座", "电线", "电器"),
                    isEmergency = true,
                    source = "AAP《儿童伤害预防指南》"
                ),
                KnowledgeItem(
                    title = "家具防撞",
                    content = "桌角加护角，柜门锁扣，家具固定防倾倒。头部撞击后呕吐、嗜睡，立即就医。",
                    keywords = listOf("防撞", "桌角", "护角", "倾倒"),
                    isEmergency = false,
                    source = "AAP《儿童家庭安全防护指南》"
                ),
                KnowledgeItem(
                    title = "婴儿车安全",
                    content = "系安全带、不悬挂重物、刹车锁紧，上下坡侧向停。碰撞或坠落受伤建议就医评估。",
                    keywords = listOf("婴儿车", "推车", "安全带"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《儿童伤害预防指南》"
                ),
                KnowledgeItem(
                    title = "抬头发育",
                    content = "1-2个月俯卧时短暂抬头，3个月更稳。3个月后仍完全不抬头或明显不对称，建议就医评估。",
                    keywords = listOf("抬头", "俯卧", "趴"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "翻身发育",
                    content = "约4-6个月能翻身，先侧翻再双向。6个月后仍无翻身迹象，建议儿科或康复评估。",
                    keywords = listOf("翻身", "翻", "运动发育"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "独坐发育",
                    content = "6个月左右可无支撑坐稳。7-8个月仍无法坐或坐时明显歪斜，建议就医排查。",
                    keywords = listOf("坐", "独坐", "坐稳"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "爬行发育",
                    content = "7-10个月开始爬行，顺序因人而异。完全不爬且下肢无力，建议康复评估。",
                    keywords = listOf("爬", "爬行", "爬爬"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "站立发育",
                    content = "9-12个月扶站、独站。12个月后仍不能站立或站立姿势异常，建议就医。",
                    keywords = listOf("站", "站立", "扶站"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "行走发育",
                    content = "12-15个月独立行走，初期不稳正常。18个月后仍不走或明显跛行，建议就医。",
                    keywords = listOf("走", "走路", "步态"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "跑跳发育",
                    content = "2岁左右能跑、2-3岁单脚跳。跑时频繁摔倒伴肌张力异常，建议评估。",
                    keywords = listOf("跑", "跳", "平衡"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "抓握能力",
                    content = "3个月抓玩具，6个月换手。手指持续握拳不张开或抓握缺失，建议就医。",
                    keywords = listOf("抓握", "抓", "手"),
                    isEmergency = false,
                    source = "WHO《0-5岁儿童生长发育里程碑》"
                ),
                KnowledgeItem(
                    title = "捏取精细动作",
                    content = "9-12个月出现拇指食指对捏。1岁后仍无法捏取小物，建议康复评估。",
                    keywords = listOf("捏取", "对捏", "精细动作"),
                    isEmergency = false,
                    source = "WHO《0-5岁儿童生长发育里程碑》"
                ),
                KnowledgeItem(
                    title = "涂鸦与绘画",
                    content = "1岁起乱画，3岁画简单线条。提供安全蜡笔，不强迫。手部明显无力或拒绝使用，建议评估。",
                    keywords = listOf("涂鸦", "画画", "蜡笔"),
                    isEmergency = false,
                    source = "WHO《0-5岁儿童生长发育里程碑》"
                ),
                KnowledgeItem(
                    title = "咿呀学语",
                    content = "4-8个月发出咿呀声并回应名字。不发声、不回应声音或听力可疑，尽快就医。",
                    keywords = listOf("咿呀", "发声", "学语", "听力"),
                    isEmergency = false,
                    source = "WHO《0-5岁儿童生长发育里程碑》"
                ),
                KnowledgeItem(
                    title = "单词期",
                    content = "12-18个月说出有意义的单词。18个月后几乎无单词或理解明显落后，建议语言评估。",
                    keywords = listOf("说话", "单词", "语言"),
                    isEmergency = false,
                    source = "WHO《0-5岁儿童生长发育里程碑》"
                ),
                KnowledgeItem(
                    title = "句子期",
                    content = "2-3岁用两到三词短句，词汇快速增加。3岁后仍无短句或表达不清，建议语言评估。",
                    keywords = listOf("句子", "表达", "词汇"),
                    isEmergency = false,
                    source = "WHO《0-5岁儿童生长发育里程碑》"
                ),
                KnowledgeItem(
                    title = "社交发育",
                    content = "6个月认熟人、微笑回应；1岁后模仿与轮流游戏。回避眼神、无互动，建议评估。",
                    keywords = listOf("社交", "互动", "模仿", "眼神"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国《7岁以下儿童生长标准》WS/T 423-2022"
                ),
                KnowledgeItem(
                    title = "分离焦虑",
                    content = "8-18个月常见，短暂哭闹可安抚。持续剧烈恐慌影响进食睡眠，建议咨询儿科或心理。",
                    keywords = listOf("分离焦虑", "哭闹", "黏人"),
                    isEmergency = false,
                    source = "AAP《婴幼儿情绪与依恋发展建议》"
                ),
                KnowledgeItem(
                    title = "认生阶段",
                    content = "认生是正常认知发展，循序渐进接触新面孔。伴明显恐惧、退行行为，建议咨询专业人员。",
                    keywords = listOf("认生", "怕生", "陌生人"),
                    isEmergency = false,
                    source = "AAP《婴幼儿情绪与依恋发展建议》"
                ),
                KnowledgeItem(
                    title = "安抚奶嘴",
                    content = "可短期安抚，1岁后逐步戒除，避免长期依赖影响牙齿。奶嘴清洁消毒，破损即更换。",
                    keywords = listOf("奶嘴", "安抚奶嘴", "戒奶嘴"),
                    isEmergency = false,
                    source = "AAP《安抚奶嘴使用建议》/ 美国儿童牙科学会(AAPD)口腔发育建议"
                ),
                KnowledgeItem(
                    title = "出牙期护理",
                    content = "出牙期流涎、烦躁，给冷咬咬胶缓解，牙龈红肿可冷敷。牙龈化脓或高热建议就医。",
                    keywords = listOf("出牙", "长牙", "牙龈"),
                    isEmergency = false,
                    source = "中华口腔医学会《婴幼儿口腔保健指南》"
                ),
                KnowledgeItem(
                    title = "囟门闭合",
                    content = "前囟多在12-18个月闭合。囟门明显膨隆、凹陷或过早闭合，建议就医评估。",
                    keywords = listOf("囟门", "囟", "闭合"),
                    isEmergency = false,
                    source = "《中国7岁以下儿童生长发育参照标准》/ 中华医学会儿科学分会儿童保健学组共识"
                ),
                KnowledgeItem(
                    title = "头型偏斜",
                    content = "交替睡方向、清醒时俯卧练习，避免长期同一姿势。头型明显不对称或伴发育问题，建议就医。",
                    keywords = listOf("头型", "偏头", "睡头型", "扁头"),
                    isEmergency = false,
                    source = "AAP《婴儿睡姿与头颅塑形建议》"
                ),
                KnowledgeItem(
                    title = "奶瓶清洗消毒",
                    content = "每次使用后拆洗，热水冲洗并定期蒸汽或煮沸消毒，晾干存放。奶嘴老化开裂立即更换。",
                    keywords = listOf("奶瓶", "消毒", "清洗", "奶嘴"),
                    isEmergency = false,
                    source = "WHO《婴儿配方奶粉安全制备与保存指南》"
                ),
                KnowledgeItem(
                    title = "冲奶粉水温",
                    content = "按说明书用40-50℃温水，先水后粉，摇匀试温滴于手腕。水温过高破坏营养并烫伤。",
                    keywords = listOf("冲奶粉", "水温", "配方奶", "调奶"),
                    isEmergency = false,
                    source = "WHO《婴幼儿喂养全球战略》/ 中国营养学会《婴幼儿喂养指南》"
                ),
                KnowledgeItem(
                    title = "换奶粉",
                    content = "换品牌或段数需逐步过渡，新旧混合递增，观察大便与皮疹。出现腹泻或过敏样反应建议就医。",
                    keywords = listOf("换奶粉", "转奶", "段数"),
                    isEmergency = false,
                    source = "WHO《婴幼儿喂养全球战略》/ 中国营养学会《婴幼儿喂养指南》"
                ),
                KnowledgeItem(
                    title = "转奶方法",
                    content = "3-7天渐进替换，每次只改一种变量。转奶期呕吐、腹泻、明显哭闹，暂停并咨询医生。",
                    keywords = listOf("转奶", "过渡", "替换"),
                    isEmergency = false,
                    source = "中国营养学会《婴幼儿喂养指南》"
                ),
                KnowledgeItem(
                    title = "厌奶期",
                    content = "4-6个月常见，食欲暂时下降。不强迫喂食，增加活动。伴发热、体重下降或精神差，建议就医。",
                    keywords = listOf("厌奶", "不爱吃", "食欲"),
                    isEmergency = false,
                    source = "中国营养学会《婴幼儿喂养指南》"
                ),
                KnowledgeItem(
                    title = "猛长期",
                    content = "短期食量激增、睡眠变化，通常几天恢复。持续体重不增或生长曲线下降，建议评估。",
                    keywords = listOf("猛长期", "生长", "体重"),
                    isEmergency = false,
                    source = "WHO《儿童生长标准》/ 中国营养学会婴幼儿喂养指南"
                ),
                KnowledgeItem(
                    title = "积食表现",
                    content = "食欲差、口气重、腹胀、睡眠不安。减少零食、增加活动。伴发热、呕吐或腹痛，建议就医。",
                    keywords = listOf("积食", "消化", "腹胀"),
                    isEmergency = false,
                    source = "《中国儿童功能性胃肠病诊治共识》"
                ),
                KnowledgeItem(
                    title = "补钙",
                    content = "奶量充足通常无需额外补钙。补充需遵医嘱。出现骨骼异常或生长落后，建议就医。",
                    keywords = listOf("补钙", "钙", "骨骼"),
                    isEmergency = false,
                    source = "中国营养学会《中国居民膳食营养素参考摄入量》(2023)"
                ),
                KnowledgeItem(
                    title = "补铁",
                    content = "6个月后添强化铁辅食。面色苍白、易疲劳、异食癖提示缺铁，需检查后遵医嘱补充。",
                    keywords = listOf("补铁", "铁", "贫血", "苍白"),
                    isEmergency = false,
                    source = "中国营养学会《中国居民膳食营养素参考摄入量》(2023)"
                ),
                KnowledgeItem(
                    title = "补锌",
                    content = "均衡饮食优先，锌缺乏需检测确认。长期食欲差、生长慢、反复感染，建议就医评估。",
                    keywords = listOf("补锌", "锌", "食欲差"),
                    isEmergency = false,
                    source = "中国营养学会《中国居民膳食营养素参考摄入量》(2023)"
                ),
                KnowledgeItem(
                    title = "维生素D",
                    content = "足月儿出生后不久起每日400IU，早产儿遵医嘱。过量补充有害，剂量请遵医嘱。",
                    keywords = listOf("维生素D", "VD", "鱼肝油"),
                    isEmergency = false,
                    source = "中国营养学会《中国居民膳食营养素参考摄入量》(2023)"
                ),
                KnowledgeItem(
                    title = "DHA补充",
                    content = "通过深海鱼、藻类获取，每周适量。不盲目高剂量补充，特殊情况咨询医生。",
                    keywords = listOf("DHA", "鱼油", "脑发育"),
                    isEmergency = false,
                    source = "中国营养学会《中国居民膳食营养素参考摄入量》(2023)"
                ),
                KnowledgeItem(
                    title = "益生菌",
                    content = "并非日常必需，特定腹泻情况需医生选择菌株与疗程。出现血便或脱水，立即就医。",
                    keywords = listOf("益生菌", "菌群", "腹泻"),
                    isEmergency = false,
                    source = "中华医学会儿科学分会《益生菌儿科临床应用循证指南》"
                ),
                KnowledgeItem(
                    title = "乳糖不耐受",
                    content = "腹泻、腹胀、水样便可能相关，需医生评估后调整饮食。脱水明显时建议就医。",
                    keywords = listOf("乳糖", "不耐受", "腹胀"),
                    isEmergency = false,
                    source = "《中国儿童乳糖不耐受诊治专家共识》"
                ),
                KnowledgeItem(
                    title = "牛奶蛋白过敏",
                    content = "皮疹、湿疹反复、便中带血、呕吐需医生确诊。不自行断奶或换奶，出现呼吸困难立即急诊。",
                    keywords = listOf("牛奶过敏", "蛋白过敏", "湿疹反复"),
                    isEmergency = true,
                    source = "《中国特应性皮炎诊疗指南》/ AAP《婴幼儿食物过敏指南》"
                ),
                KnowledgeItem(
                    title = "喝水问题",
                    content = "6个月内一般不需额外喝水，之后适量白开水，避免含糖饮料。尿量明显减少建议就医。",
                    keywords = listOf("喝水", "饮水", "液体"),
                    isEmergency = false,
                    source = "中国营养学会《中国居民膳食指南(2022)》婴幼儿部分"
                ),
                KnowledgeItem(
                    title = "果汁限制",
                    content = "1岁前不建议果汁，之后限量并稀释，优先吃完整水果。腹泻或体重异常建议咨询医生。",
                    keywords = listOf("果汁", "饮料", "糖"),
                    isEmergency = false,
                    source = "AAP《儿童果汁摄入建议(2017)》"
                ),
                KnowledgeItem(
                    title = "零食控制",
                    content = "定时少量，避免高糖高盐与坚果整粒呛噎风险。呛噎或误食异物，立即呼救就医。",
                    keywords = listOf("零食", "糖果", "呛噎"),
                    isEmergency = false,
                    source = "中国营养学会《中国学龄前儿童膳食指南》"
                ),
                KnowledgeItem(
                    title = "挑食偏食",
                    content = "反复提供、家长示范、不强迫进食。体重下降或生长曲线偏离，建议营养评估。",
                    keywords = listOf("挑食", "偏食", "不吃蔬菜"),
                    isEmergency = false,
                    source = "中国营养学会《中国学龄前儿童膳食指南》"
                ),
                KnowledgeItem(
                    title = "断奶时机",
                    content = "建议母乳至1岁以上，逐步替代而非突然停止。断奶后体重下降或情绪剧烈，建议咨询医生。",
                    keywords = listOf("断奶", "戒奶", "母乳"),
                    isEmergency = false,
                    source = "WHO《婴幼儿喂养全球战略》/ 中国营养学会喂养指南"
                ),
                KnowledgeItem(
                    title = "早产儿护理",
                    content = "注意保暖、喂养量与随访，按矫正月龄评估发育。呼吸暂停、喂养困难、黄疸加重需就医。",
                    keywords = listOf("早产", "早产儿", "矫正月龄"),
                    isEmergency = false,
                    source = "WHO《早产儿护理指南》/ 《中国早产儿保健工作规范》"
                ),
                KnowledgeItem(
                    title = "双胞胎护理",
                    content = "分别记录喂养与体重，关注各自生长曲线。任一宝宝发热、拒奶或脱水，建议就医。",
                    keywords = listOf("双胞胎", "两个宝宝", "生长曲线"),
                    isEmergency = false,
                    source = "WHO《新生儿护理建议》"
                ),
                KnowledgeItem(
                    title = "吸吮小水泡",
                    content = "新生儿唇部因吸吮出现小水泡，通常自行消退，不挑破。伴渗液、疼痛或发热，建议就医。",
                    keywords = listOf("水泡", "吸吮", "嘴唇"),
                    isEmergency = false,
                    source = "AAP《新生儿常见皮肤表现》"
                ),
                KnowledgeItem(
                    title = "假月经",
                    content = "女婴出生后少量阴道出血受母体激素影响，通常几天内消失。出血量多或持续，建议就医。",
                    keywords = listOf("假月经", "阴道出血", "女婴"),
                    isEmergency = false,
                    source = "AAP《新生儿常见生理现象》/ 《实用新生儿学》"
                ),
                KnowledgeItem(
                    title = "马牙",
                    content = "牙龈白色小颗粒是正常生理现象，不需处理，不可挑或擦。伴红肿、发热或影响吃奶，建议就医。",
                    keywords = listOf("马牙", "牙龈白点"),
                    isEmergency = false,
                    source = "中华口腔医学会《婴幼儿口腔保健指南》"
                ),
                KnowledgeItem(
                    title = "螳螂嘴",
                    content = "颊部脂肪垫属正常，有助于吸吮，不应割或挑。出现肿胀、感染或拒奶，建议就医。",
                    keywords = listOf("螳螂嘴", "脸颊", "脂肪垫"),
                    isEmergency = false,
                    source = "《实用新生儿学》新生儿口腔生理表现"
                ),
                KnowledgeItem(
                    title = "打嗝",
                    content = "婴儿打嗝常见，多自行缓解，可少量温水或轻拍背部。持续影响吃奶或伴呼吸异常，建议就医。",
                    keywords = listOf("打嗝", "嗝"),
                    isEmergency = false,
                    source = "AAP《婴幼儿喂养与消化常见问题》"
                ),
                KnowledgeItem(
                    title = "溢奶处理",
                    content = "喂后竖抱拍嗝，避免过量喂养。喷射性呕吐、含血或胆汁、体重不增，立即就医。",
                    keywords = listOf("溢奶", "吐奶", "漾奶"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《婴儿胃食管反流临床报告》"
                ),
                KnowledgeItem(
                    title = "绿色大便",
                    content = "多为饮食或胆汁所致，通常无碍。伴发热、血便、腹泻或明显精神差，建议就医。",
                    keywords = listOf("绿便", "绿色大便"),
                    isEmergency = false,
                    source = "《中国儿童功能性便秘诊治指南》/ 罗马IV标准"
                ),
                KnowledgeItem(
                    title = "奶瓣便",
                    content = "未消化奶瓣常见，调整喂养量与节奏即可。伴水样便、体重不增或脱水，建议就医。",
                    keywords = listOf("奶瓣", "便中有颗粒"),
                    isEmergency = false,
                    source = "《中国儿童功能性胃肠病诊治共识》/ 中华儿科杂志喂养相关大便解读"
                ),
                KnowledgeItem(
                    title = "泡沫便",
                    content = "可能与碳水或发酵有关，观察频次。持续水样、带血或伴发热，建议就诊化验。",
                    keywords = listOf("泡沫便", "泡沫"),
                    isEmergency = false,
                    source = "《中国儿童功能性胃肠病诊治共识》"
                ),
                KnowledgeItem(
                    title = "攒肚",
                    content = "母乳儿数天不排便但便软、无痛苦，属正常。若腹胀、哭闹、便干带血，建议就医。",
                    keywords = listOf("攒肚", "几天不排便"),
                    isEmergency = false,
                    source = "《中国儿童功能性便秘诊治指南》/ 罗马IV标准"
                ),
                KnowledgeItem(
                    title = "肠胀气",
                    content = "喂奶后拍嗝、避免过度喂养、适度活动可缓解。伴剧烈哭闹、呕吐或腹胀明显，建议就医。",
                    keywords = listOf("胀气", "腹胀", "排气"),
                    isEmergency = false,
                    source = "美国儿科学会(AAP)《婴儿肠绞痛与安抚建议》"
                ),
                KnowledgeItem(
                    title = "排气操",
                    content = "清醒时轻柔蹬腿、顺时针按摩腹部，饭后半小时进行。宝宝抗拒或腹痛加剧应停止并就医。",
                    keywords = listOf("排气操", "按摩", "蹬腿"),
                    isEmergency = false,
                    source = "AAP《婴儿肠绞痛与安抚建议》"
                ),
                KnowledgeItem(
                    title = "捏脊",
                    content = "轻柔沿脊柱向上捏，作为抚触辅助，力度要轻。皮肤破损、发热或疾病期不宜进行。",
                    keywords = listOf("捏脊", "抚触", "脊柱"),
                    isEmergency = false,
                    source = "《中医儿科常见病诊疗指南》小儿推拿部分（辅助手段）"
                ),
                KnowledgeItem(
                    title = "婴儿游泳",
                    content = "全程一对一看护，水温适宜，时间短。颈部不适、耳感染或皮肤病时暂缓，呛水立即就医。",
                    keywords = listOf("游泳", "泳池", "呛水"),
                    isEmergency = false,
                    source = "AAP《婴幼儿水上活动安全建议》"
                ),
                KnowledgeItem(
                    title = "抚触按摩",
                    content = "每日短时抚触有助安抚与互动，避开饭后。皮肤红肿、发热或宝宝抗拒时暂停。",
                    keywords = listOf("抚触", "按摩", "亲子"),
                    isEmergency = false,
                    source = "WHO《新生儿护理建议》/ 国际婴儿按摩协会(IAIM)指导"
                ),
                KnowledgeItem(
                    title = "抽血检查",
                    content = "按医嘱空腹或定时，按压穿刺点，观察出血与感染。持续出血、苍白或发热，建议就医。",
                    keywords = listOf("抽血", "化验", "血常规"),
                    isEmergency = false,
                    source = "《中国儿童保健检查项目专家共识》"
                ),
                KnowledgeItem(
                    title = "体检项目",
                    content = "定期测身高体重头围、视力听力与发育评估。异常结果需随访，不自行判断。",
                    keywords = listOf("体检", "筛查", "发育评估"),
                    isEmergency = false,
                    source = "国家卫健委《国家基本公共卫生服务规范——0-6岁儿童健康管理》"
                ),
                KnowledgeItem(
                    title = "接种后红肿",
                    content = "局部红肿硬结常见，冷敷观察1-2天。高热不退、大面积肿胀或呼吸困难，立即就医。",
                    keywords = listOf("接种后", "红肿", "副作用", "硬结"),
                    isEmergency = false,
                    source = "《国家免疫规划儿童免疫程序及说明(2021年版)》"
                )
            )
        )
        // 分批扩充的知识条目（每批一个文件，便于维护与校对）
        staticList.addAll(knowledgeBatchA())
        staticList.addAll(knowledgeBatchB())
        staticList.addAll(knowledgeBatchC())
        staticList.addAll(knowledgeBatchD())
        staticList.addAll(knowledgeBatchE())

        // 不同批次之间可能出现同名条目，按标题去重，避免搜索结果里出现重复卡片
        val unique = staticList.distinctBy { it.title }
        if (unique.size != staticList.size) {
            staticList.clear()
            staticList.addAll(unique)
        }
    }

    fun getAll(): List<KnowledgeItem> = staticList

    fun search(query: String): List<KnowledgeItem> {
        val q = query.trim()
        if (q.isEmpty()) return staticList
        return staticList.filter { item ->
            item.title.contains(q, ignoreCase = true) ||
                item.content.contains(q, ignoreCase = true) ||
                item.keywords.any { it.contains(q, ignoreCase = true) }
        }
    }

    fun matchesEmergencyKeywords(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return false
        return staticList.any { item ->
            item.isEmergency && (
                item.title.contains(q, ignoreCase = true) ||
                    item.keywords.any { it.contains(q, ignoreCase = true) }
            )
        }
    }
}
