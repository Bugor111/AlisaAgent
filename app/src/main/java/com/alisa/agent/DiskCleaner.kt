package com.alisa.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

/** Модуль Яндекс Диска: посмотреть Корзину и удалить её безвозвратно. */
class DiskCleaner(private val token: String) {
    private val client = OkHttpClient()

    /** Список путей в Корзине. */
    suspend fun listTrash(): List<String> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://cloud-api.yandex.net/v1/disk/trash/resources?limit=50")
            .addHeader("Authorization", "OAuth $token")
            .build()
        client.newCall(req).execute().use { resp ->
            val json = JSONObject(resp.body!!.string())
            val arr = json.getJSONObject("_embedded").getJSONArray("items")
            (0 until arr.length()).map { arr.getJSONObject(it).getString("path") }
        }
    }

    /** Удалить один путь из Корзины навсегда. */
    suspend fun deleteForever(path: String) = withContext(Dispatchers.IO) {
        val url = "https://cloud-api.yandex.net/v1/disk/trash/resources?path=" +
            URLEncoder.encode(path, "UTF-8") + "&permanently=true"
        val req = Request.Builder().url(url)
            .addHeader("Authorization", "OAuth $token").delete().build()
        client.newCall(req).execute().close()
    }

    /** Очистить всю Корзину. Возвращает количество удалённых объектов. */
    suspend fun emptyTrash(): Int {
        val items = listTrash()
        items.forEach { deleteForever(it) }
        return items.size
    }
}
