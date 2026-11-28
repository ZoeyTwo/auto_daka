package com.hepburn.autodaka.log

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.provider.MediaStore
import android.content.ContentUris
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LogEntry(
  val id: Long,
  val time: Long,
  val source: String,
  val stage: String,
  val result: String,
  val detail: String,
)

class TriggerLogStore(context: Context) :
  SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

  private val appContext = context.applicationContext

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
      CREATE TABLE logs(
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        time INTEGER NOT NULL,
        source TEXT NOT NULL,
        stage TEXT NOT NULL,
        result TEXT NOT NULL,
        detail TEXT NOT NULL DEFAULT ''
      )
      """.trimIndent()
    )
    db.execSQL("CREATE INDEX idx_time ON logs(time)")
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

  fun add(source: String, stage: String, result: String, detail: String = "") {
    try {
      writableDatabase.insert("logs", null, ContentValues().apply {
        put("time", System.currentTimeMillis())
        put("source", source)
        put("stage", stage)
        put("result", result)
        put("detail", detail)
      })
      trim()
    } catch (_: Exception) {
    }
  }

  fun recent(limit: Int = 1000): List<LogEntry> {
    val out = mutableListOf<LogEntry>()
    try {
      readableDatabase.query(
        "logs", null, null, null, null, null, "time DESC", limit.toString()
      ).use { c ->
        while (c.moveToNext()) {
          out.add(
            LogEntry(
              id = c.getLong(0),
              time = c.getLong(1),
              source = c.getString(2),
              stage = c.getString(3),
              result = c.getString(4),
              detail = c.getString(5),
            )
          )
        }
      }
    } catch (_: Exception) {
    }
    return out
  }

  /** 最近一次打卡成功的时间（毫秒）；没有则返回 null。用于固定时间去重。 */
  fun lastDakaSuccessAt(): Long? {
    return try {
      readableDatabase.rawQuery(
        "SELECT time FROM logs WHERE stage='打卡' AND result='成功' ORDER BY time DESC LIMIT 1",
        null,
      ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
    } catch (_: Exception) {
      null
    }
  }

  fun clear() {
    try {
      writableDatabase.delete("logs", null, null)
    } catch (_: Exception) {
    }
  }

  private fun trim() {
    try {
      writableDatabase.execSQL(
        "DELETE FROM logs WHERE id NOT IN (SELECT id FROM logs ORDER BY time DESC LIMIT $MAX_ROWS)"
      )
    } catch (_: Exception) {
    }
  }

  fun exportJson(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.CHINA)
    val array = org.json.JSONArray()
    recent(MAX_ROWS).forEach { e ->
      array.put(
        org.json.JSONObject().apply {
          put("time", fmt.format(Date(e.time)))
          put("source", e.source)
          put("stage", e.stage)
          put("result", e.result)
          put("detail", e.detail)
        }
      )
    }
    return array.toString(2)
  }

  fun exportCsv(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
    val sb = StringBuilder("time,source,stage,result,detail\n")
    recent(MAX_ROWS).forEach { e ->
      fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
      sb.append(fmt.format(Date(e.time))).append(',')
        .append(q(e.source)).append(',')
        .append(q(e.stage)).append(',')
        .append(q(e.result)).append(',')
        .append(q(e.detail)).append('\n')
    }
    return sb.toString()
  }

  /** 保存到系统下载目录，返回可读提示。API 29+ 不需要存储权限。 */
  fun saveToDownloads(fileName: String, mime: String, content: String): String {
    return try {
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, mime)
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
      val resolver = appContext.contentResolver
      val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: return "保存失败：无法创建文件"
      resolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      "已保存到下载目录：$fileName"
    } catch (e: Exception) {
      "保存失败：${e.message}"
    }
  }

  companion object {
    private const val DB_NAME = "trigger_log.db"
    private const val DB_VERSION = 1
    private const val MAX_ROWS = 1000
  }
}