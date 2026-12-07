package com.qionevale.seagullthinking.data

import android.content.Context
import android.net.Uri
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class Exporter(private val context: Context, private val db: AppDatabase) {

    /** 导出单条分析成 Markdown，结构就是十二个维度 */
    suspend fun exportRecordMarkdown(recordId: Long, uri: Uri): Int = withContext(Dispatchers.IO) {
        val record = db.adRecordDao().byId(recordId)
            ?: throw IllegalStateException("这条记录已经不在了")
        val answers = db.analysisAnswerDao().forRecord(recordId)
        val dims = answers.toDimSnapshots()
        val legacy = db.analysisItemDao().forRecord(recordId)

        val sb = StringBuilder()
        sb.append("# 广告分析：").append(record.title).append("\n\n")
        sb.append("- 看到广告：").append(Fmt.full(record.watchedAt)).append('\n')
        sb.append("- 写完分析：").append(Fmt.full(record.analysisDoneAt)).append('\n')
        sb.append("- 已填字段：").append(answers.size).append(" 项\n")
        sb.append("- 导出时间：").append(Fmt.full(System.currentTimeMillis())).append("\n\n")

        dims.forEach { snap ->
            sb.append("## ").append(snap.heading).append('\n')
            if (snap.caption.isNotBlank()) sb.append(snap.caption).append("\n\n")
            else sb.append('\n')
            snap.items.forEach { a ->
                sb.append("**").append(a.displayFieldName()).append("**\n\n")
                sb.append(a.content.trim()).append("\n\n")
            }
        }

        if (legacy.isNotEmpty()) {
            sb.append("## 旧版分析点\n\n")
            legacy.forEach { a ->
                sb.append("**").append(a.label).append("**\n\n")
                sb.append(a.content).append("\n\n")
            }
        }

        if (record.note.isNotBlank()) {
            sb.append("## 随笔\n\n").append(record.note).append("\n\n")
            sb.append("_写于 ").append(Fmt.full(record.noteAt)).append("_\n")
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("无法写入文件")
        answers.size
    }

    suspend fun exportJson(uri: Uri): Int = withContext(Dispatchers.IO) {
        val records = db.adRecordDao().allOnce()
        val answers = db.analysisAnswerDao().allOnce().groupBy { it.recordId }
        val items = db.analysisItemDao().allOnce().groupBy { it.recordId }
        val tracks = db.trackDao().allOnce()
        val modes = db.musicModeDao().observeAll().first()
        val quotes = db.quoteDao().observeAll().first()

        val root = JsonObject()
        root.addProperty("app", "海鸥思维")
        root.addProperty("version", 2)
        root.addProperty("exportedAt", Fmt.full(System.currentTimeMillis()))

        val ads = JsonArray()
        records.forEach { r ->
            val o = JsonObject()
            o.addProperty("title", r.title)
            o.addProperty("source", sourceLabel(r.source))
            o.addProperty("watchedAt", Fmt.full(r.watchedAt))
            o.addProperty("analysisDoneAt", Fmt.full(r.analysisDoneAt))
            o.addProperty("note", r.note)
            o.addProperty("noteAt", Fmt.full(r.noteAt))

            val dimsJson = JsonArray()
            answers[r.id].orEmpty().toDimSnapshots().forEach { snap ->
                dimsJson.add(JsonObject().apply {
                    addProperty("dimension", snap.heading)
                    addProperty("caption", snap.caption)
                    add("fields", JsonArray().apply {
                        snap.items.forEach { a ->
                            add(JsonObject().apply {
                                addProperty("name", a.displayFieldName())
                                addProperty("content", a.content)
                                addProperty("updatedAt", Fmt.full(a.updatedAt))
                            })
                        }
                    })
                })
            }
            o.add("dimensions", dimsJson)

            val legacy = JsonArray()
            items[r.id].orEmpty().forEach { a ->
                legacy.add(JsonObject().apply {
                    addProperty("label", a.label)
                    addProperty("content", a.content)
                    addProperty("updatedAt", Fmt.full(a.updatedAt))
                })
            }
            o.add("legacyAnalysis", legacy)
            ads.add(o)
        }
        root.add("ads", ads)

        root.add("quotes", JsonArray().apply {
            quotes.forEach { q ->
                add(JsonObject().apply {
                    addProperty("text", q.text)
                    addProperty("x", q.xRatio)
                    addProperty("y", q.yRatio)
                    addProperty("createdAt", Fmt.full(q.createdAt))
                })
            }
        })

        root.add("musicModes", JsonArray().apply {
            modes.forEach { m ->
                add(JsonObject().apply {
                    addProperty("name", m.name)
                    add("tracks", JsonArray().apply {
                        tracks.filter { it.modeId == m.id }.forEach { t ->
                            add(JsonObject().apply {
                                addProperty("title", t.title)
                                addProperty("playCount", t.playCount)
                                addProperty("listenedMs", t.listenedMs)
                                addProperty("listened", Fmt.duration(t.listenedMs))
                            })
                        }
                    })
                })
            }
        })

        root.add("stats", JsonObject().apply {
            addProperty("adRecords", records.size)
            addProperty("analysisFields", answers.values.sumOf { it.size })
            addProperty("notes", records.count { it.note.isNotBlank() })
            addProperty("quotes", quotes.size)
            addProperty("listenMs", tracks.sumOf { it.listenedMs })
            addProperty("listenReadable", Fmt.duration(tracks.sumOf { it.listenedMs }))
        })

        val gson = GsonBuilder().setPrettyPrinting().create()
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(gson.toJson(root).toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("无法写入文件")
        records.size
    }

    suspend fun exportCsv(uri: Uri): Int = withContext(Dispatchers.IO) {
        val records = db.adRecordDao().allOnce()
        val answers = db.analysisAnswerDao().allOnce().groupBy { it.recordId }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("日期,广告标题,看到时间,写完时间,维度,字段,内容,随笔,随笔时间\n")
        var rows = 0
        records.forEach { r ->
            val list = answers[r.id].orEmpty()
            if (list.isEmpty()) {
                sb.append(csv(Fmt.dayKey(r.watchedAt))).append(',')
                    .append(csv(r.title)).append(',')
                    .append(csv(Fmt.full(r.watchedAt))).append(',')
                    .append(csv(Fmt.full(r.analysisDoneAt))).append(',')
                    .append(',').append(',').append(',')
                    .append(csv(r.note)).append(',')
                    .append(csv(Fmt.full(r.noteAt))).append('\n')
                rows++
            } else {
                list.forEach { a ->
                    sb.append(csv(Fmt.dayKey(r.watchedAt))).append(',')
                        .append(csv(r.title)).append(',')
                        .append(csv(Fmt.full(r.watchedAt))).append(',')
                        .append(csv(Fmt.full(r.analysisDoneAt))).append(',')
                        .append(csv("${a.dimIndex + 1}. ${a.displayDimTitle()}")).append(',')
                        .append(csv(a.displayFieldName())).append(',')
                        .append(csv(a.content)).append(',')
                        .append(csv(r.note)).append(',')
                        .append(csv(Fmt.full(r.noteAt))).append('\n')
                    rows++
                }
            }
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("无法写入文件")
        rows
    }

    fun sourceLabel(source: String): String = when (source) {
        "MANUAL" -> "自己找到的广告"
        "VIDEO", "LOCAL" -> "视频素材"
        "WEB" -> "网页链接"
        else -> source
    }

    private fun csv(s: String?): String {
        val v = s.orEmpty()
        return if (v.contains(',') || v.contains('"') || v.contains('\n')) {
            "\"" + v.replace("\"", "\"\"") + "\""
        } else v
    }
}
