package com.qionevale.seagullthinking.data

/**
 * 广告分析的十二个维度。
 *
 * 每个维度独占一页：页名（title）用大一号黑体放在页面顶部，
 * 说明（subtitle）用正常字体跟在页名下面；每个字段名用正常黑色字体，
 * 填写提示（placeholder）用浅色字放在输入框里当占位词。
 *
 * 字段顺序、名称、提示都直接取自用户给的分析框架，不要随意改动。
 */
data class DimField(
    /** 维度名称，如「投放主体」 */
    val name: String,
    /** 输入框里的浅色占位词，提示该怎么填 */
    val placeholder: String
)

data class Dimension(
    /** 从 1 开始 */
    val number: Int,
    /** 页面名称，不含序号 */
    val title: String,
    /** 页名下面那句说明，不含括号 */
    val subtitle: String,
    val fields: List<DimField>
) {
    /** 页面顶部的大标题，如「1. 投放主体/推广标的」 */
    val heading: String get() = "$number. $title"
    /** 页面顶部的说明，如「（谁在投广告，卖的到底是什么）」 */
    val caption: String get() = "（$subtitle）"
}

object Dimensions {

    val list: List<Dimension> = listOf(
        Dimension(
            number = 1,
            title = "投放主体/推广标的",
            subtitle = "谁在投广告，卖的到底是什么",
            fields = listOf(
                DimField("投放主体", "投广告的公司、品牌、机构或个人开发者"),
                DimField("推广标的", "具体卖的商品、服务、App、课程、保险等"),
                DimField("标的类型", "实物商品/虚拟服务/软件订阅/金融产品/本地服务"),
                DimField("主体角色", "品牌方/代理商/平台商家/个人开发者")
            )
        ),
        Dimension(
            number = 2,
            title = "媒体渠道/创意形式/投放市场",
            subtitle = "在哪看到的、长什么样、投给哪个市场",
            fields = listOf(
                DimField("媒体渠道", "TikTok、抖音、Meta、Google/YouTube、小红书等"),
                DimField("创意形式", "短视频、图文、轮播、口播、开箱、测评、动画"),
                DimField("投放市场", "国家/地区"),
                DimField("语言版本", "英语/中文/西语等"),
                DimField("广告版位", "信息流/搜索/开屏/激励视频")
            )
        ),
        Dimension(
            number = 3,
            title = "首次观测日/末次观测日/连续在投天数",
            subtitle = "第一次和最后一次看到是哪天，这条广告活了多久",
            fields = listOf(
                DimField("首次观测日", "你第一次看到或抓到这条广告的日期"),
                DimField("末次观测日", "你最后一次看到或抓到它的日期"),
                DimField("连续在投天数", "从首次到末次推算的存活天数"),
                DimField("在投状态", "活跃/疑似停投/无法判断")
            )
        ),
        Dimension(
            number = 4,
            title = "目标受众画像",
            subtitle = "这条广告想打动的是哪群人",
            fields = listOf(
                DimField("社会身份/职业角色", "宝妈、学生、程序员、老板、健身小白"),
                DimField("生命阶段/需求状态", "产后、备孕、失眠、脱发、熬夜、焦虑"),
                DimField("需求强度/意向层级", "泛兴趣/有痛点/强刚需/紧急"),
                DimField("消费能力/价格敏感度", "价格敏感/愿为效率付费/高客单接受"),
                DimField("决策角色", "自用/给家人买/公司采购/帮朋友选"),
                DimField("画像证据", "广告台词、画面、场景、标签里能证明打这群人的线索")
            )
        ),
        Dimension(
            number = 5,
            title = "使用情境/触发情境",
            subtitle = "用户什么时候、在哪、什么心情下会需要它",
            fields = listOf(
                DimField("时间情境", "睡前、通勤、午休、周末、发工资后"),
                DimField("空间情境", "家里、办公室、健身房、地铁、厨房"),
                DimField("任务情境", "减脂、学英语、哄娃、找副业、装修"),
                DimField("情绪状态", "焦虑、无聊、怕错过、想变美、想省钱"),
                DimField("触发事件", "被老板骂、体检异常、分手、看到同事变美"),
                DimField("使用频率", "一次性/每天/每周/季节性")
            )
        ),
        Dimension(
            number = 6,
            title = "待办任务/约束条件",
            subtitle = "用户到底想完成什么事，有什么限制和顾虑",
            fields = listOf(
                DimField("功能需求", "更快、更便宜、更简单、更安全、更好看"),
                DimField("期望成果", "7天瘦5斤、30天学会口语、当天出合同"),
                DimField("约束条件", "没时间、没预算、没基础、怕麻烦、怕被骗"),
                DimField("替代方案缺口", "健身房太远、课程太贵、自己弄太慢、旧产品难用"),
                DimField("决策障碍", "怕没效果、怕绑卡、怕退款难、怕学不会"),
                DimField("需求紧迫度", "痒点/痛点/刚需/紧急")
            )
        ),
        Dimension(
            number = 7,
            title = "价值主张/可信度证据",
            subtitle = "广告说能给什么好处，凭什么让人信",
            fields = listOf(
                DimField("功能属性", "有什么功能、成分、服务"),
                DimField("利益结果", "用了之后得到什么可感知结果"),
                DimField("差异化优势", "比别人快/便宜/简单/专业/好看"),
                DimField("可信度证据", "数据、证书、专家、用户证言、对比实验、退款承诺"),
                DimField("开场钩子原话", "前3秒原话，比如“别再饿肚子了”"),
                DimField("卖点可信度", "你信几分，证据够不够"),
                DimField("人群匹配度", "这个卖点是不是目标人群真正在意的")
            )
        ),
        Dimension(
            number = 8,
            title = "用户既有痛点/现状忍耐成本",
            subtitle = "用户原来有多难受，之前怎么忍的",
            fields = listOf(
                DimField("现状忍耐成本", "一直胖、一直失眠、一直没钱、一直焦虑"),
                DimField("已尝试替代方案", "买过课、办过健身卡、用过别的App"),
                DimField("替代方案不满点", "太贵、太远、太难坚持、没效果"),
                DimField("不解决后果", "越来越胖、焦虑加重、错过机会、影响关系"),
                DimField("痛点紧急度", "痒点/痛点/刚需/紧急")
            )
        ),
        Dimension(
            number = 9,
            title = "产品短板/体验摩擦",
            subtitle = "这个产品自己有什么让人不爽、不买、差评的地方",
            fields = listOf(
                DimField("价格与付费门槛", "太贵、要绑卡、年付压力大"),
                DimField("使用门槛/操作摩擦", "要学、要填很多、要等很久"),
                DimField("信任风险", "怕没效果、怕跑路、怕隐私泄露"),
                DimField("履约与售后风险", "实物质量、退款难、客服差"),
                DimField("合规与宣传风险", "夸大功效、隐私问题、金融牌照"),
                DimField("负面反馈主题", "差评里在骂什么")
            )
        ),
        Dimension(
            number = 10,
            title = "盈利机制/增长机制",
            subtitle = "广告主靠什么赚钱，怎么拉人、转化、留住人",
            fields = listOf(
                DimField("收入来源/变现方式", "订阅、内购、买断、卖货、卖线索、佣金、广告"),
                DimField("付费方", "C端用户/B端商家/广告主/平台"),
                DimField("定价与套餐结构", "价格锚点、月付/年付、免费版限制、首月低价、退款政策"),
                DimField("获客渠道", "短视频、搜索、KOL、联盟、私域、地推"),
                DimField("转化漏斗/路径", "广告→应用商店/落地页→注册→试用→付费，几步、卡在哪"),
                DimField("留存与复购机制", "习惯、内容更新、社群、会员权益、消耗品复购"),
                DimField("成本结构", "获客成本、履约成本、内容/服务器/人工"),
                DimField("竞争壁垒与经营风险", "品牌、数据、供应链、牌照、平台封禁、退款率")
            )
        ),
        Dimension(
            number = 11,
            title = "投放生命周期信号",
            subtitle = "这条广告是刚测试，还是已经跑出效果",
            fields = listOf(
                DimField("连续在投时长", "已跑天数"),
                DimField("素材变体数量", "同一广告主有多少条不同素材"),
                DimField("跨平台投放广度", "是不是TikTok、Facebook、Google都在投"),
                DimField("投放节奏", "持续/间断/季节性"),
                DimField("停投/重启迹象", "是否消失又出现")
            )
        ),
        Dimension(
            number = 12,
            title = "分析结论/验证计划",
            subtitle = "你从这条广告学到什么，下一步怎么验证",
            fields = listOf(
                DimField("可复用现象", "你看到什么重复现象"),
                DimField("因果假设", "你猜它为什么有效/无效"),
                DimField("支撑证据", "哪些广告、落地页、评论支持这个假设"),
                DimField("验证动作", "下一步查什么、对比谁、跟踪几天"),
                DimField("可迁移要素", "人群、钩子、Offer、路径、变现哪一环能学"),
                DimField("风险与疑点", "夸大、不可持续、样本太少"),
                DimField("结论置信度", "低/中/高，以及为什么")
            )
        )
    )

    val count: Int get() = list.size

    /** 一共多少个字段，69 */
    val fieldCount: Int get() = list.sumOf { it.fields.size }

    fun dimension(index: Int): Dimension = list[index]

    /** 草稿里存的 key：第 dimIndex 维第 fieldIndex 个字段 */
    fun key(dimIndex: Int, fieldIndex: Int): String = "d$dimIndex.f$fieldIndex"
}
