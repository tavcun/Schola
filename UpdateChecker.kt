package com.schola.update

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Schola 更新检查：读 GitHub 仓库根目录的 version.json。
 *
 * 发新版流程：
 * 1. 把 APK 提交到仓库 apk/ 目录（如 apk/Schola-1.3.0.apk），打 tag v1.3.0；
 *    jsDelivr 只加速仓库文件、不加速 Release 附件，所以 APK 必须在仓库里有一份；
 * 2. GitHub 建 Release（tag 同上）写更新说明，附件可传可不传；
 * 3. 改仓库 version.json 的 versionCode / versionName / apkUrl / notes，
 *    apkUrl 写 https://cdn.jsdelivr.net/gh/tavcun/Schola@v1.3.0/apk/Schola-1.3.0.apk；
 * 4. App 下次检查即可发现更新。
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
