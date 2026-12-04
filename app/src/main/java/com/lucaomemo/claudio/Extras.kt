package com.lucaomemo.claudio

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Limite diario, ensinos, memoria de fatos e avaliacoes (👍/👎), tudo guardado no celular. */
object Extras {
    const val LIMIT = 200

    private fun prefs(c: Context) = c.getSharedPreferences("claudio", Context.MODE_PRIVATE)
    private fun day(): Long = System.currentTimeMillis() / 86400000L
    private fun teachFile(c: Context) = File(c.filesDir, "ensinado.txt")
    private fun fbFile(c: Context) = File(c.filesDir, "avaliacoes.jsonl")
    private fun memFile(c: Context) = File(c.filesDir, "memoria.txt")

    fun usageToday(c: Context): Int {
        val p = prefs(c)
        return if (p.getLong("usage_day", -1L) == day()) p.getInt("usage_count", 0) else 0
    }

    fun canSend(c: Context): Boolean = usageToday(c) < LIMIT

    fun countSend(c: Context) {
        val n = usageToday(c) + 1
        prefs(c).edit().putLong("usage_day", day()).putInt("usage_count", n).apply()
    }

    fun addTeach(c: Context, q: String, a: String) {
        val q2 = q.replace("\n", " ").trim()
        val a2 = a.replace("\n", " ").trim()
        if (q2.isEmpty() || a2.isEmpty()) return
        teachFile(c).appendText("Usuário: $q2\nCLAUDIO: $a2\n\n")
    }

    /** Cola varias conversas de uma vez (formato Usuário: / CLAUDIO:). */
    fun addRaw(c: Context, text: String): Boolean {
        val t = text.trim()
        if (!t.contains("Usuário:") || !t.contains("CLAUDIO:")) return false
        teachFile(c).appendText(t + "\n\n")
        return true
    }

    fun teachText(c: Context): String = if (teachFile(c).exists()) teachFile(c).readText() else ""

    fun teachCount(c: Context): Int = teachText(c).split("Usuário:").size - 1

    fun addFeedback(c: Context, q: String, a: String, good: Boolean, correction: String?) {
        val o = JSONObject().put("q", q).put("a", a).put("good", good)
            .put("correction", correction ?: JSONObject.NULL)
        fbFile(c).appendText(o.toString() + "\n")
        if (!good && !correction.isNullOrBlank()) addTeach(c, q, correction)
    }

    fun feedbackCounts(c: Context): Pair<Int, Int> {
        if (!fbFile(c).exists()) return Pair(0, 0)
        var up = 0
        var down = 0
        for (line in fbFile(c).readLines()) {
            if (line.isBlank()) continue
            if (JSONObject(line).getBoolean("good")) up++ else down++
        }
        return Pair(up, down)
    }

    // ------------------------------------------------------------ memoria de fatos

    fun memoryList(c: Context): List<Pair<String, String>> {
        if (!memFile(c).exists()) return emptyList()
        return memFile(c).readLines().filter { it.contains(":") }.map {
            val i = it.indexOf(':')
            Pair(it.substring(0, i).trim(), it.substring(i + 1).trim())
        }
    }

    fun addMemory(c: Context, k: String, v: String) {
        val kk = k.trim().lowercase()
        val vv = v.trim()
        if (kk.isEmpty() || vv.isEmpty()) return
        val rest = memoryList(c).filter { it.first != kk }
        val all = rest + Pair(kk, vv)
        memFile(c).writeText(all.joinToString("\n") { it.first + ": " + it.second } + "\n")
    }

    fun clearMemory(c: Context) {
        memFile(c).delete()
    }

    /** Responde direto da memoria quando a mensagem pede isso. Devolve null se nao for sobre memoria. */
    fun memoryReply(c: Context, text: String): String? {
        val t = text.trim()
        val low = t.lowercase()
        val m = Regex("lembra(?:-te)?\\s+que\\s+(?:meu|minha)\\s+(.+?)\\s+(?:é|e|são)\\s+(.+)", RegexOption.IGNORE_CASE).find(t)
        if (m != null) {
            addMemory(c, m.groupValues[1], m.groupValues[2])
            return "Anotado! Vou lembrar que seu ${m.groupValues[1].lowercase()} é ${m.groupValues[2]}."
        }
        if (Regex("qual (é |e )?(o )?meu nome|como (eu )?me chamo|sabe (o )?meu nome").containsMatchIn(low)) {
            val n = memoryList(c).firstOrNull { it.first == "nome" }?.second
            return if (n != null) "Seu nome é $n." else "Ainda não sei seu nome. Me fala: 'lembra que meu nome é ...'."
        }
        if (Regex("o que (você )?(lembra|sabe) (de )?mim").containsMatchIn(low)) {
            val l = memoryList(c)
            return if (l.isEmpty()) "Ainda não guardei nada sobre você."
            else "Eu lembro: " + l.joinToString("; ") { it.first + " é " + it.second } + "."
        }
        if (Regex("esquece (tudo|de mim)").containsMatchIn(low)) {
            clearMemory(c)
            return "Pronto, esqueci tudo que eu sabia sobre você."
        }
        return null
    }

    // ------------------------------------------------------------ envio direto para o treino (GitHub)

    fun getToken(c: Context): String = prefs(c).getString("gh_token", "") ?: ""

    fun setToken(c: Context, t: String) {
        prefs(c).edit().putString("gh_token", t.trim()).apply()
    }

    /** Grava data/ensinado_app.txt no repo. Commit com [treinar] = o GitHub treina sozinho. Bloqueante: chamar em thread. */
    fun pushTraining(token: String, repo: String, content: String): String {
        val url = "https://api.github.com/repos/$repo/contents/data/ensinado_app.txt"
        fun req(method: String, body: String?): Pair<Int, String> {
            val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            conn.requestMethod = method
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val txt = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return Pair(code, txt)
        }
        val (gc, gb) = req("GET", null)
        var sha: String? = null
        if (gc == 200) sha = JSONObject(gb).getString("sha")
        else if (gc != 404) return "O GitHub recusou ($gc). Confira o token."
        val b64 = android.util.Base64.encodeToString(content.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
        val body = JSONObject().put("message", "[treinar] exemplos ensinados no app").put("content", b64).put("branch", "main")
        if (sha != null) body.put("sha", sha)
        val (pc, _) = req("PUT", body.toString())
        return if (pc in 200..299) "Enviado! O treino começou no GitHub."
        else "Falhou ($pc). O token precisa de permissão Contents: leitura e escrita."
    }
}
