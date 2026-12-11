package com.lucaomemo.claudio

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Pesquisa na Wikipedia em portugues (sem chave). Bloqueante: chamar em thread. */
object Wiki {
    private val gatilho = Regex("^(pesquisa|pesquise|pesquisar|busca|busque|procura|procure)\\s+(sobre\\s+)?(.+)$", RegexOption.IGNORE_CASE)

    /** Devolve o assunto pesquisado, ou null se a mensagem nao pede pesquisa. */
    fun queryFrom(text: String): String? = gatilho.find(text.trim())?.groupValues?.get(3)?.trim()?.takeIf { it.isNotEmpty() }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", "CLAUDIO/0.1 (app pessoal)")
        return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun answer(q: String): String {
        val enc = URLEncoder.encode(q, "UTF-8")
        val open = JSONArray(get("https://pt.wikipedia.org/w/api.php?action=opensearch&limit=1&format=json&search=$enc"))
        val titles = open.optJSONArray(1)
        if (titles == null || titles.length() == 0) return "Não achei nada na Wikipédia sobre \"$q\"."
        val title = titles.getString(0)
        val titlePath = URLEncoder.encode(title, "UTF-8").replace("+", "%20")
        val sum = JSONObject(get("https://pt.wikipedia.org/api/rest_v1/page/summary/$titlePath"))
        val extract = sum.optString("extract", "").trim()
        val link = "https://pt.wikipedia.org/wiki/$titlePath"
        if (extract.isEmpty()) return "Achei \"$title\" na Wikipédia, mas sem resumo.\n$link"
        val curto = if (extract.length > 500) extract.substring(0, 500).substringBeforeLast(" ") + "..." else extract
        return "Pesquisei na Wikipédia, sobre $title:\n$curto\nFonte: $link"
    }
}
