package com.example.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface AppUpdateCheckState {
  data object Idle : AppUpdateCheckState
  data object Checking : AppUpdateCheckState
  data class UpdateAvailable(
    val remoteVersionName: String,
    val remoteVersionCode: Int,
    val downloadUrl: String,
    val releaseNotes: String,
  ) : AppUpdateCheckState
  data class UpToDate(
    val currentVersionName: String,
    val currentVersionCode: Int,
  ) : AppUpdateCheckState
  data class Error(val message: String) : AppUpdateCheckState
}

private sealed interface JsonVal {
  data class Obj(val entries: Map<String, JsonVal>) : JsonVal
  data class Arr(val items: List<JsonVal>) : JsonVal
  data class Str(val value: String) : JsonVal
  data class Num(val raw: String) : JsonVal {
    fun toIntOrNull(): Int? = raw.toDoubleOrNull()?.toInt()
  }
  data class Bool(val value: Boolean) : JsonVal
  data object Null : JsonVal
}

private class MiniJsonParser(private val src: String) {
  private var pos = 0

  fun parseRoot(): JsonVal {
    skipWs()
    val v = parseValue()
    skipWs()
    return v
  }

  private fun skipWs() {
    while (pos < src.length && src[pos].isWhitespace()) pos++
  }

  private fun parseValue(): JsonVal {
    skipWs()
    if (pos >= src.length) error("Unexpected end of JSON")
    return when (val ch = src[pos]) {
      '{' -> parseObject()
      '[' -> parseArray()
      '"' -> JsonVal.Str(parseString())
      't' -> {
        expectWord("true")
        JsonVal.Bool(true)
      }
      'f' -> {
        expectWord("false")
        JsonVal.Bool(false)
      }
      'n' -> {
        expectWord("null")
        JsonVal.Null
      }
      '-', in '0'..'9' -> parseNumber()
      else -> error("Unexpected char '$ch' at $pos")
    }
  }

  private fun parseObject(): JsonVal.Obj {
    pos++ // '{'
    val map = LinkedHashMap<String, JsonVal>()
    skipWs()
    if (pos < src.length && src[pos] == '}') {
      pos++
      return JsonVal.Obj(map)
    }
    while (pos < src.length) {
      skipWs()
      if (src[pos] != '"') error("Expected string key at $pos")
      val key = parseString()
      skipWs()
      if (pos >= src.length || src[pos] != ':') error("Expected ':' at $pos")
      pos++
      map[key] = parseValue()
      skipWs()
      if (pos < src.length && src[pos] == ',') {
        pos++
      } else if (pos < src.length && src[pos] == '}') {
        pos++
        return JsonVal.Obj(map)
      } else {
        error("Expected ',' or '}' at $pos")
      }
    }
    error("Unterminated object")
  }

  private fun parseArray(): JsonVal.Arr {
    pos++ // '['
    val list = ArrayList<JsonVal>()
    skipWs()
    if (pos < src.length && src[pos] == ']') {
      pos++
      return JsonVal.Arr(list)
    }
    while (pos < src.length) {
      list.add(parseValue())
      skipWs()
      if (pos < src.length && src[pos] == ',') {
        pos++
      } else if (pos < src.length && src[pos] == ']') {
        pos++
        return JsonVal.Arr(list)
      } else {
        error("Expected ',' or ']' at $pos")
      }
    }
    error("Unterminated array")
  }

  private fun parseString(): String {
    pos++ // '"'
    val sb = StringBuilder()
    while (pos < src.length) {
      val c = src[pos++]
      when (c) {
        '"' -> return sb.toString()
        '\\' -> {
          if (pos >= src.length) error("Unterminated escape")
          when (val esc = src[pos++]) {
            '"' -> sb.append('"')
            '\\' -> sb.append('\\')
            '/' -> sb.append('/')
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              if (pos + 4 > src.length) error("Invalid unicode escape")
              val hex = src.substring(pos, pos + 4)
              sb.append(hex.toInt(16).toChar())
              pos += 4
            }
            else -> sb.append(esc)
          }
        }
        else -> sb.append(c)
      }
    }
    error("Unterminated string")
  }

  private fun parseNumber(): JsonVal.Num {
    val start = pos
    if (src[pos] == '-') pos++
    while (pos < src.length && (src[pos] in '0'..'9' || src[pos] == '.' || src[pos] == 'e' || src[pos] == 'E' || src[pos] == '+' || src[pos] == '-')) {
      pos++
    }
    val raw = src.substring(start, pos)
    if (raw.isEmpty() || raw == "-") error("Invalid number")
    return JsonVal.Num(raw)
  }

  private fun expectWord(word: String) {
    if (!src.startsWith(word, pos)) error("Expected '$word' at $pos")
    pos += word.length
  }
}

private fun JsonVal.Obj.optStr(key: String): String =
  (entries[key] as? JsonVal.Str)?.value ?: ""

private fun JsonVal.Obj.optInt(key: String, default: Int): Int =
  (entries[key] as? JsonVal.Num)?.toIntOrNull()
    ?: (entries[key] as? JsonVal.Str)?.value?.toIntOrNull()
    ?: default

object AppUpdateHelper {

  fun normalizeUrl(raw: String): String = raw.trim()

  fun isValidHttpsUrl(raw: String): Boolean {
    val trimmed = normalizeUrl(raw)
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
    return try {
      val uri = URI(trimmed)
      uri.scheme?.equals("https", ignoreCase = true) == true &&
        !uri.host.isNullOrBlank()
    } catch (_: Exception) {
      false
    }
  }

  fun resolveEffectiveDownloadUrl(savedUrl: String, buildConfigUrl: String): String {
    val saved = normalizeUrl(savedUrl)
    if (isValidHttpsUrl(saved)) return saved
    val built = normalizeUrl(buildConfigUrl)
    if (isValidHttpsUrl(built)) return built
    return ""
  }

  fun parseManifestJson(
    jsonText: String,
    currentVersionCode: Int,
    currentVersionName: String,
    fallbackDownloadUrl: String = "",
  ): AppUpdateCheckState {
    return try {
      val obj = MiniJsonParser(jsonText).parseRoot() as? JsonVal.Obj
        ?: return AppUpdateCheckState.Error("Invalid update manifest response.")
      // Supports either simple custom JSON ({versionCode, versionName, downloadUrl, notes})
      // OR GitHub Releases API JSON ({tag_name, name, body, html_url, assets: [{browser_download_url}]})
      val tagName = obj.optStr("tag_name").trim()
      val remoteName =
        obj.optStr("versionName").ifBlank {
          tagName.removePrefix("v").removePrefix("V")
        }.ifBlank { "New Release" }

      val explicitCode = obj.optInt("versionCode", -1)
      val remoteCode =
        if (explicitCode > 0) explicitCode
        else parseVersionCodeFromTag(remoteName) ?: (currentVersionCode + 1)

      val apkAssetUrl = findApkAssetUrl(obj)
      val candidateDownload =
        listOf(
          obj.optStr("downloadUrl"),
          obj.optStr("apkUrl"),
          apkAssetUrl,
          obj.optStr("html_url"),
          fallbackDownloadUrl,
        ).firstOrNull { isValidHttpsUrl(it) } ?: ""

      val notes =
        obj.optStr("notes").ifBlank {
          obj.optStr("body")
        }.trim()

      val isNewer =
        if (explicitCode > 0) remoteCode > currentVersionCode
        else remoteName.isNotBlank() && !remoteName.equals(currentVersionName.trim(), ignoreCase = true)

      if (isNewer && candidateDownload.isNotEmpty()) {
        AppUpdateCheckState.UpdateAvailable(
          remoteVersionName = remoteName,
          remoteVersionCode = remoteCode,
          downloadUrl = candidateDownload,
          releaseNotes = notes,
        )
      } else if (!isNewer) {
        AppUpdateCheckState.UpToDate(
          currentVersionName = currentVersionName,
          currentVersionCode = currentVersionCode,
        )
      } else {
        AppUpdateCheckState.Error("Update manifest is missing a valid HTTPS download link.")
      }
    } catch (_: Exception) {
      AppUpdateCheckState.Error("Invalid update manifest response.")
    }
  }

  private fun findApkAssetUrl(obj: JsonVal.Obj): String {
    val assets = (obj.entries["assets"] as? JsonVal.Arr)?.items ?: return ""
    var firstValid = ""
    for (element in assets) {
      val item = element as? JsonVal.Obj ?: continue
      val url = item.optStr("browser_download_url")
      if (isValidHttpsUrl(url)) {
        if (url.endsWith(".apk", ignoreCase = true)) return url
        if (firstValid.isEmpty()) firstValid = url
      }
    }
    return firstValid
  }

  private fun parseVersionCodeFromTag(tag: String): Int? {
    val parts = tag.split(".").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
    if (parts.isEmpty()) return null
    var code = 0
    for (p in parts.take(3)) {
      code = code * 100 + p.coerceIn(0, 99)
    }
    return code.takeIf { it > 0 }
  }

  suspend fun fetchUpdateStatus(
    manifestUrl: String,
    currentVersionCode: Int,
    currentVersionName: String,
    fallbackDownloadUrl: String,
  ): AppUpdateCheckState =
    withContext(Dispatchers.IO) {
      val cleanUrl = normalizeUrl(manifestUrl)
      if (!isValidHttpsUrl(cleanUrl)) {
        return@withContext AppUpdateCheckState.Error("Enter a valid HTTPS release or manifest URL.")
      }
      var conn: HttpURLConnection? = null
      try {
        conn =
          (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("Accept", "application/json")
            instanceFollowRedirects = true
          }
        val code = conn.responseCode
        if (code !in 200..299) {
          return@withContext AppUpdateCheckState.Error("Server returned HTTP $code.")
        }
        val body =
          BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
            reader.readText()
          }
        parseManifestJson(
          jsonText = body,
          currentVersionCode = currentVersionCode,
          currentVersionName = currentVersionName,
          fallbackDownloadUrl = fallbackDownloadUrl,
        )
      } catch (_: Exception) {
        AppUpdateCheckState.Error("Could not reach update server. Check your internet connection.")
      } finally {
        conn?.disconnect()
      }
    }

  fun openExternalDownloadUrl(context: Context, rawUrl: String): Boolean {
    val clean = normalizeUrl(rawUrl)
    if (!isValidHttpsUrl(clean)) return false
    return try {
      val intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    } catch (_: Exception) {
      false
    }
  }

  fun openPlayStoreListing(context: Context): Boolean {
    val pkg = context.packageName
    return try {
      val marketIntent =
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(marketIntent)
      true
    } catch (_: ActivityNotFoundException) {
      openExternalDownloadUrl(context, "https://play.google.com/store/apps/details?id=$pkg")
    } catch (_: Exception) {
      openExternalDownloadUrl(context, "https://play.google.com/store/apps/details?id=$pkg")
    }
  }
}
