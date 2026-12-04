package com.lucaomemo.claudio

import android.content.Context

/** Guarda o modelo carregado e monta o prompt no formato do treino. */
object ClaudioEngine {
    @Volatile private var model: ClaudioModel? = null
    @Volatile var loadError: String? = null
        private set

    val ready: Boolean get() = model != null

    fun load(ctx: Context) {
        if (model != null) return
        synchronized(this) {
            if (model != null) return
            try {
                val bytes = ctx.assets.open("claudio.bin").use { it.readBytes() }
                model = ClaudioModel(bytes)
            } catch (e: Throwable) {
                loadError = e.message ?: e.toString()
            }
        }
    }

    private fun buildPrompt(msgs: List<Pair<String, String>>): String {
        val sb = StringBuilder()
        for ((role, content) in msgs) {
            if (role == "user") {
                sb.append("Usuário: ").append(content.trim()).append("\n")
            } else {
                sb.append("CLAUDIO: ").append(content.trim()).append("\n\n")
            }
        }
        sb.append("CLAUDIO:")
        return sb.toString()
    }

    /** msgs: lista de (role, texto) com role "user" ou "assistant"; a ultima precisa ser "user". */
    fun chat(msgs: List<Pair<String, String>>, maxNew: Int = 140): String {
        if (msgs.isNotEmpty() && msgs.last().first == "user") {
            val c = Calc.tryCalc(msgs.last().second)
            if (c != null) return c
        }
        val m = model ?: throw IllegalStateException(loadError ?: "Modelo ainda carregando")
        require(msgs.isNotEmpty() && msgs.last().first == "user") { "a ultima mensagem precisa ser do usuario" }
        val prompt = buildPrompt(msgs).toByteArray(Charsets.UTF_8)
        val out = synchronized(m) {
            m.generate(prompt, maxNew, 0.4f, 20, "\n\n".toByteArray(Charsets.UTF_8))
        }
        val text = String(out, Charsets.UTF_8).substringBefore("Usuário:").split("\n\n")[0].trim()
        return if (text.isEmpty()) "..." else text
    }
}
