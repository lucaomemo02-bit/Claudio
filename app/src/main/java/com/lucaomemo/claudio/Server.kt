package com.lucaomemo.claudio

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Manda a conversa para o servidor (Silly Dev) e recebe a resposta. Bloqueante: chamar em thread. */
object Server {
    fun chat(url: String, key: String, msgs: List<Pair<String, String>>): String {
        if (url.isBlank()) throw IllegalStateException("endereço do servidor vazio")
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15000
        conn.readTimeout = 90000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        conn.setRequestProperty("Authorization", "Bearer $key")
        val arr = JSONArray()
        for ((role, content) in msgs) arr.put(JSONObject().put("role", role).put("content", content))
        val body = JSONObject().put("messages", arr).toString().toByteArray(Charsets.UTF_8)
        conn.outputStream.use { it.write(body) }
        val code = conn.responseCode
        if (code !in 200..299) throw IllegalStateException("servidor respondeu $code")
        val txt = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return JSONObject(txt).optString("reply", "...")
    }
}
