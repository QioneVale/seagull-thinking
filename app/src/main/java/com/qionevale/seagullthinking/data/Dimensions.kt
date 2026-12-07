package com.qionevale.seagullthinking.data

import java.util.UUID

/**
 * 广告分析的一个字段（小维度）。
 *
 * id 是稳定标识：草稿和记录都按 id 存，所以用户重命名、调顺序、
 * 甚至删掉别的维度，已有内容都不会错位。
 */
data class DimField(
    val id: String,
    /** 字段名，如「投放主体」 */
    val name: String,
    /** 输入框里的浅色占位词，提示该怎么填 */
    val placeholder: String = ""
)

/**
 * 一个分析维度（大维度），对应分析页的一页。
 */
data class Dimension(
    val id: String,
    /** 从 1 开始，只用于显示序号 */
    val number: Int,
    /** 页面名称，如「投放主体/推广标的」 */
    val title: String,
    /** 页名下面那句说明 */
    val subtitle: String = "",
    val fields: List<DimField> = emptyList()
) {
    /** 页面顶部的大标题，如「1. 投放主体/推广标的」 */
    val heading: String get() = "$number. $title"
    /** 页面顶部的说明，如「（谁在投广告，卖的到底是什么）」 */
    val caption: String get() = subtitle.takeIf { it.isNotBlank() }?.let { "（$it）" }.orEmpty()
}

/**
 * 一套完整的分析维度。
 *
 * 默认就是原来那十二个维度；用户可以在「设置 → 分析维度」里
 * 增删维度、改名字、改提示词，存进 DataStore。
 */
data class AnalysisSchema(
    val dimensions: List<Dimension> = emptyList()
) {

    val count: Int get() = dimensions.size

    val fieldCount: Int get() = dimensions.sumOf { it.fields.size }

    fun dimension(index: Int): Dimension = dimensions[index]

    /** 删除 / 排序之后重新编号，保证序号永远是 1..n */
    fun renumbered(): AnalysisSchema =
        copy(dimensions = dimensions.mapIndexed { i, d -> d.copy(number = i + 1) })

    /** 编辑页用：深拷贝一份，改坏了可以直接丢掉 */
    fun deepCopy(): AnalysisSchema = copy(
        dimensions = dimensions.map { d -> d.copy(fields = d.fields.map { it.copy() }) }
    )

    companion object {

        /** 原来那套十二维度，新装用户看到的就是它 */
        val DEFAULT: AnalysisSchema by lazy { AnalysisSchema(defaultDimensions()) }

        fun newDimId(): String = "d" + UUID.randomUUID().toString().take(8)

        fun newFieldId(): String = "f" + UUID.randomUUID().toString().take(8)

        /**
         * 把外部读进来的配置洗一遍：去掉没名字的字段、空维度，
         * 重新编号；洗完一个维度都不剩就退回默认，避免分析页空白。
         */
        fun normalize(schema: AnalysisSchema?): AnalysisSchema {
            val dims = schema?.dimensions.orEmpty().mapNotNull { d ->
                val fields = d.fields
                    .filter { it.name.isNotBlank() }
                    .map { f ->
                        f.copy(
                            id = f.id.ifBlank { newFieldId() },
                            name = f.name.trim(),
                            placeholder = f.placeholder.trim()
                        )
                    }
                if (fields.isEmpty()) return@mapNotNull null
                d.copy(
                    id = d.id.ifBlank { newDimId() },
                    title = d.title.trim().ifBlank { "未命名维度" },
                    subtitle = d.subtitle.trim(),
                    fields = fields
                )
            }
            if (dims.isEmpty()) return DEFAULT
            return AnalysisSchema(dims).renumbered()
        }
    }
}

/** 默认的十二个维度，字段顺序和提示都沿用用户给的分析框架 */
private fun defaultDimensions(): List<Dimension> = listOf(
        Dimension(
            id = "d0",
            number = 1,
            title = "投放主体/推广标的",
            subtitle = "谁在投广告，卖的到底是什么",
            fields = listOf(
                DimField("d0f0", "投放主体", "投广告的公司、品牌、机构或个人开发者"),
                DimField("d0f1", "推广标的", "具体卖的商品、服务、App、课程、保险等"),
                DimField("d0f2", "标的类型", "实物商品/虚拟服务/软件订阅/金融产品/本地服务"),
                DimField("d0f3", "主体角色", "品牌方/代理商/平台商家/个人开发者")
            )
        ),
        Dimension(
            id = "d1",
            number = 2,
            title = "媒体渠道/创意形式/投放市场",
            subtitle = "在哪看到的、长什么样、投给哪个市场",
            fields = listOf(
                DimField("d1f0", "媒体渠道", "TikTok、抖音、Meta、Google/YouTube、小红书等"),
                DimField("d1f1", "创意形式", "短视频、图文、轮播、口播、开箱、测评、动画"),
                DimField("d1f2", "投放市场", "国家/地区"),
                DimField("d1f3", "语言版本", "英语/中文/西语等"),
                DimField("d1f4", "广告版位", "信息流/搜索/开屏/激励视频")
            )
        ),
        Dimension(
            id = "d2",
            number = 3,
            title = "首次观测日/末次观测日/连续在投天数",
            subtitle = "第一次和最后一次看到是哪天，这条广告活了多久",
            fields = listOf(
                DimField("d2f0", "首次观测日", "你第一次看到或抓到这条广告的日期"),
                DimField("d2f1", "末次观测日", "你最后一次看到或抓到它的日期"),
                DimField("d2f2", "连续在投天数", "从首次到末次推算的存活天数"),
                DimField("d2f3", "在投状态", "活跃/疑似停投/无法判断")
            )
        ),
        Dimension(
            id = "d3",
            number = 4,
            title = "目标受众画像",
            subtitle = "这条广告想打动的是哪群人",
            fields = listOf(
                DimField("d3f0", "社会身份/职业角色", "宝妈、学生、程序员、老板、健身小白"),
                DimField("d3f1", "生命阶段/需求状态", "产后、备孕、失眠、脱发、熬夜、焦虑"),
                DimField("d3f2", "需求强度/意向层级", "泛兴趣/有痛点/强刚需/紧急"),
                DimField("d3f3", "消费能力/价格敏感度", "价格敏感/愿为效率付费/高客单接受"),
                DimField("d3f4", "决策角色", "自用/给家人买/公司采购/帮朋友选"),
                DimField("d3f5", "画像证据", "广告台词、画面、场景、标签里能证明打这群人的线索")
            )
        ),
        Dimension(
            id = "d4",
            number = 5,
            title = "使用情境/触发情境",
            subtitle = "用户什么时候、在哪、什么心情下会需要它",
            fields = listOf(
                DimField("d4f0", "时间情境", "睡前、通勤、午休、周末、发工资后"),
                DimField("d4f1", "空间情境", "家里、办公室、健身房、地铁、厨房"),
                DimField("d4f2", "任务情境", "减脂、学英语、哄娃、找副业、装修"),
                DimField("d4f3", "情绪状态", "焦虑、无聊、怕错过、想变美、想省钱"),
                DimField("d4f4", "触发事件", "被老板骂、体检异常、分手、看到同事变美"),
                DimField("d4f5", "使用频率", "一次性/每天/每周/季节性")
            )
        ),
        Dimension(
            id = "d5",
            number = 6,
            title = "待办任务/约束条件",
            subtitle = "用户到底想完成什么事，有什么限制和顾虑",
            fields = listOf(
                DimField("d5f0", "功能需求", "更快、更便宜、更简单、更安全、更好看"),
                DimField("d5f1", "期望成果", "7天瘦5斤、30天学会口语、当天出合同"),
                DimField("d5f2", "约束条件", "没时间、没预算、没基础、怕麻烦、怕被骗"),
                DimField("d5f3", "替代方案缺口", "健身房太远、课程太贵、自己弄太慢、旧产品难用"),
                DimField("d5f4", "决策障碍", "怕没效果、怕绑卡、怕退款难、怕学不会"),
                DimField("d5f5", "需求紧迫度", "痒点/痛点/刚需/紧急")
            )
        ),
        Dimension(
            id = "d6",
            number = 7,
            title = "价值主张/可信度证据",
            subtitle = "广告说能给什么好处，凭什么让人信",
            fields = listOf(
                DimField("d6f0", "功能属性", "有什么功能、成分、服务"),
                DimField("d6f1", "利益结果", "用了之后得到什么可感知结果"),
                DimField("d6f2", "差异化优势", "比别人快/便宜/简单/专业/好看"),
                DimField("d6f3", "可信度证据", "数据、证书、专家、用户证言、对比实验、退款承诺"),
                DimField("d6f4", "开场钩子原话", "前3秒原话，比如“别再饿肚子了”"),
                DimField("d6f5", "卖点可信度", "你信几分，证据够不够"),
                DimField("d6f6", "人群匹配度", "这个卖点是不是目标人群真正在意的")
            )
        ),
        Dimension(
            id = "d7",
            number = 8,
            title = "用户既有痛点/现状忍耐成本",
            subtitle = "用户原来有多难受，之前怎么忍的",
            fields = listOf(
                DimField("d7f0", "现状忍耐成本", "一直胖、一直失眠、一直没钱、一直焦虑"),
                DimField("d7f1", "已尝试替代方案", "买过课、办过健身卡、用过别的App"),
                DimField("d7f2", "替代方案不满点", "太贵、太远、太难坚持、没效果"),
                DimField("d7f3", "不解决后果", "越来越胖、焦虑加重、错过机会、影响关系"),
                DimField("d7f4", "痛点紧急度", "痒点/痛点/刚需/紧急")
            )
        ),
        Dimension(
            id = "d8",
            number = 9,
            title = "产品短板/体验摩擦",
            subtitle = "这个产品自己有什么让人不爽、不买、差评的地方",
            fields = listOf(
                DimField("d8f0", "价格与付费门槛", "太贵、要绑卡、年付压力大"),
                DimField("d8f1", "使用门槛/操作摩擦", "要学、要填很多、要等很久"),
                DimField("d8f2", "信任风险", "怕没效果、怕跑路、怕隐私泄露"),
                DimField("d8f3", "履约与售后风险", "实物质量、退款难、客服差"),
                DimField("d8f4", "合规与宣传风险", "夸大功效、隐私问题、金融牌照"),
                DimField("d8f5", "负面反馈主题", "差评里在骂什么")
            )
        ),
        Dimension(
            id = "d9",
            number = 10,
            title = "盈利机制/增长机制",
            subtitle = "广告主靠什么赚钱，怎么拉人、转化、留住人",
            fields = listOf(
                DimField("d9f0", "收入来源/变现方式", "订阅、内购、买断、卖货、卖线索、佣金、广告"),
                DimField("d9f1", "付费方", "C端用户/B端商家/广告主/平台"),
                DimField("d9f2", "定价与套餐结构", "价格锚点、月付/年付、免费版限制、首月低价、退款政策"),
                DimField("d9f3", "获客渠道", "短视频、搜索、KOL、联盟、私域、地推"),
                DimField("d9f4", "转化漏斗/路径", "广告→应用商店/落地页→注册→试用→付费，几步、卡在哪"),
                DimField("d9f5", "留存与复购机制", "习惯、内容更新、社群、会员权益、消耗品复购"),
                DimField("d9f6", "成本结构", "获客成本、履约成本、内容/服务器/人工"),
                DimField("d9f7", "竞争壁垒与经营风险", "品牌、数据、供应链、牌照、平台封禁、退款率")
            )
        ),
        Dimension(
            id = "d10",
            number = 11,
            title = "投放生命周期信号",
            subtitle = "这条广告是刚测试，还是已经跑出效果",
            fields = listOf(
                DimField("d10f0", "连续在投时长", "已跑天数"),
                DimField("d10f1", "素材变体数量", "同一广告主有多少条不同素材"),
                DimField("d10f2", "跨平台投放广度", "是不是TikTok、Facebook、Google都在投"),
                DimField("d10f3", "投放节奏", "持续/间断/季节性"),
                DimField("d10f4", "停投/重启迹象", "是否消失又出现")
            )
        ),
        Dimension(
            id = "d11",
            number = 12,
            title = "分析结论/验证计划",
            subtitle = "你从这条广告学到什么，下一步怎么验证",
            fields = listOf(
                DimField("d11f0", "可复用现象", "你看到什么重复现象"),
                DimField("d11f1", "因果假设", "你猜它为什么有效/无效"),
                DimField("d11f2", "支撑证据", "哪些广告、落地页、评论支持这个假设"),
                DimField("d11f3", "验证动作", "下一步查什么、对比谁、跟踪几天"),
                DimField("d11f4", "可迁移要素", "人群、钩子、Offer、路径、变现哪一环能学"),
                DimField("d11f5", "风险与疑点", "夸大、不可持续、样本太少"),
                DimField("d11f6", "结论置信度", "低/中/高，以及为什么")
            )
        )
    )
