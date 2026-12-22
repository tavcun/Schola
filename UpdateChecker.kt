package com.schola.update

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Schola 更新检查：读 GitHub 仓库根目录的 version.json。
 *
 * 发新版流程：
 * 1. GitHub 建 Release，tag 写 v版本号（如 v1.3.0），上传 APK；
 * 2. 改仓库 version.json 的 versionCode / versionName / apkUrl / notes；
 * 3. App 下次检查即可发现更新。
 *
 * versionCode 规则：大版本*100 + 小版本*10 + 补丁，如 1.2.1 -> 121。
 * 必须和 APK 的 versionCode 保持一致、只增不减。
 */
object UpdateChecker {

    // 先 jsDelivr 加速（国内快），失败再 GitHub 直连
    private val VERSION_URLS = listOf(
        "https://cdn.jsdelivr.net/gh/tavcun/Schola@main/version.json",
        "https://raw.githubusercontent.com/tavcun/Schola/main/version.json",
    )

    data class UpdateInfo(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val notes: String,
        val forceUpdate: Boolean,
    )

    /** 在后台线程调用。无更新或失败返回 null，不打扰用户。 */
    fun check(currentVersionCode: Int): UpdateInfo? {
        for (url in VERSION_URLS) {
            fetch(url, currentVersionCode)?.let { return it }
        }
        return null
    }

    private fun fetch(url: String, currentVersionCode: Int): UpdateInfo? = try {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/json")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val info = UpdateInfo(
            versionCode = json.getInt("versionCode"),
            versionName = json.getString("versionName"),
            apkUrl = json.getString("apkUrl"),
            notes = json.optString("notes"),
            forceUpdate = json.optBoolean("forceUpdate", false),
        )
        if (info.versionCode > currentVersionCode) info else null
    } catch (e: Exception) {
        null
    }
}
