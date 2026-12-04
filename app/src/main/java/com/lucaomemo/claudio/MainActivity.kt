package com.lucaomemo.claudio

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.security.SecureRandom

class MainActivity : Activity() {

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var chatBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var flashView: TextView
    private lateinit var overlay: FrameLayout
    private lateinit var dim: View
    private lateinit var sheet: LinearLayout
    private lateinit var chats: MutableList<ChatStore.Chat>
    private lateinit var current: ChatStore.Chat
    private var modelStatus = "Carregando modelo..."
    @Volatile private var busy = false
    private var sheetOpen = false

    private val prefs by lazy { getSharedPreferences("claudio", Context.MODE_PRIVATE) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun sheetH(): Float = resources.displayMetrics.heightPixels * 0.75f

    private fun newKey(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return "cld-" + bytes.joinToString("") { "%02x".format(it) }
    }

    private fun apiKey(): String {
        return prefs.getString("api_key", null)
            ?: newKey().also { prefs.edit().putString("api_key", it).apply() }
    }

    // ------------------------------------------------------------ pecas visuais proprias do app

    private fun rounded(color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.cornerRadius = dp(r).toFloat()
        g.setColor(Color.parseColor(color))
        return g
    }

    private fun label(t: String, sp: Float, color: Int): TextView {
        val tv = TextView(this)
        tv.text = t
        tv.textSize = sp
        tv.setTextColor(color)
        tv.setPadding(0, dp(6), 0, dp(2))
        return tv
    }

    private fun button(t: String, bg: String = "#2C2C2E", color: Int = Color.WHITE, onClick: () -> Unit): TextView {
        val b = TextView(this)
        b.text = t
        b.textSize = 16f
        b.setTextColor(color)
        b.gravity = Gravity.CENTER
        b.background = rounded(bg, 14)
        b.setPadding(dp(14), dp(12), dp(14), dp(12))
        b.setOnClickListener { onClick() }
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(8)
        b.layoutParams = lp
        return b
    }

    private fun iconButton(t: String, sp: Float, onClick: () -> Unit): TextView {
        val b = TextView(this)
        b.text = t
        b.textSize = sp
        b.setTextColor(Color.WHITE)
        b.gravity = Gravity.CENTER
        b.setOnClickListener { onClick() }
        return b
    }

    private fun gearView(sizeDp: Int): ImageView {
        val iv = ImageView(this)
        iv.setImageResource(R.drawable.ic_gear)
        iv.setPadding(dp(6), dp(6), dp(6), dp(6))
        iv.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        return iv
    }

    private fun divider(): View {
        val v = View(this)
        v.setBackgroundColor(Color.parseColor("#2C2C2E"))
        val lp = LinearLayout.LayoutParams(MATCH, dp(1))
        lp.topMargin = dp(12)
        lp.bottomMargin = dp(8)
        v.layoutParams = lp
        return v
    }

    // flash: aviso que aparece e some sozinho, no proprio app (sem Toast do Android)
    private fun flash(msg: String) {
        flashView.text = msg
        flashView.animate().cancel()
        flashView.animate().alpha(1f).setDuration(150).withEndAction {
            flashView.animate().alpha(0f).setStartDelay(1400).setDuration(300).start()
        }.start()
    }

    // ------------------------------------------------------------ painel deslizante (conversas, chave, etc.)

    private fun showSheet(title: String, body: View, back: (() -> Unit)? = null) {
        sheet.removeAllViews()
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        val left = iconButton(if (back != null) "←" else "✕", 20f) {
            if (back != null) back() else closeSheet()
        }
        top.addView(left, LinearLayout.LayoutParams(dp(44), dp(44)))
        val t = label(title, 18f, Color.WHITE)
        t.setTypeface(Typeface.DEFAULT_BOLD)
        t.gravity = Gravity.CENTER
        top.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(View(this), LinearLayout.LayoutParams(dp(44), dp(44)))
        sheet.addView(top)

        val sv = ScrollView(this)
        sv.addView(body)
        sheet.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f))

        if (!sheetOpen) {
            sheetOpen = true
            overlay.visibility = View.VISIBLE
            dim.alpha = 0f
            dim.animate().alpha(1f).setDuration(200).start()
            sheet.translationY = sheetH()
            sheet.animate().translationY(0f).setDuration(260).start()
        }
    }

    private fun closeSheet() {
        if (!sheetOpen) return
        sheetOpen = false
        hideKeyboard()
        dim.animate().alpha(0f).setDuration(200).start()
        sheet.animate().translationY(sheetH()).setDuration(220).withEndAction {
            if (!sheetOpen) overlay.visibility = View.GONE
        }.start()
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun showKeyboard(v: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
    }

    // ------------------------------------------------------------ ciclo de vida

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        buildUi()
        apiKey()

        chats = ChatStore.load(this)
        if (chats.isEmpty()) chats.add(newChatObj())
        current = chats.maxByOrNull { it.updated } ?: chats[0]
        render()

        Thread {
            ClaudioEngine.load(applicationContext)
            runOnUiThread {
                modelStatus = if (ClaudioEngine.ready) "Modelo carregado" else "Erro ao carregar: ${ClaudioEngine.loadError}"
                updateStatus()
            }
        }.start()

        if (prefs.getBoolean("server_on", false)) startServer(null)
    }

    private fun buildUi() {
        val frame = FrameLayout(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.BLACK)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(dp(4), dp(10), dp(4), dp(6))
        header.addView(iconButton("☰", 22f) { openChats() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        val logo = ImageView(this)
        logo.setImageResource(R.mipmap.ic_launcher)
        header.addView(logo, LinearLayout.LayoutParams(dp(36), dp(36)))
        val title = label("CLAUDIO", 20f, Color.WHITE)
        title.setTypeface(Typeface.DEFAULT_BOLD)
        val tlp = LinearLayout.LayoutParams(0, WRAP, 1f)
        tlp.marginStart = dp(10)
        header.addView(title, tlp)
        header.addView(iconButton("＋", 24f) { startNewChat() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(header)

        status = label(modelStatus, 12f, Color.GRAY)
        status.maxLines = 1
        status.setPadding(dp(16), 0, dp(16), dp(4))
        root.addView(status)

        scroll = ScrollView(this)
        chatBox = LinearLayout(this)
        chatBox.orientation = LinearLayout.VERTICAL
        chatBox.setPadding(dp(12), dp(4), dp(12), dp(12))
        scroll.addView(chatBox, LinearLayout.LayoutParams(MATCH, WRAP))
        root.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.HORIZONTAL
        bottom.gravity = Gravity.CENTER_VERTICAL
        bottom.setPadding(dp(10), dp(8), dp(10), dp(10))
        // efeito vidro: fundo escuro translucido com borda de cima arredondada
        val glass = GradientDrawable()
        glass.setColor(Color.parseColor("#D9101012"))
        glass.cornerRadii = floatArrayOf(dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), 0f, 0f, 0f, 0f)
        bottom.background = glass
        input = EditText(this)
        input.hint = "Mensagem"
        input.setHintTextColor(Color.GRAY)
        input.setTextColor(Color.WHITE)
        input.maxLines = 4
        input.setPadding(dp(16), dp(10), dp(16), dp(10))
        input.background = rounded("#1C1C1E", 22)
        bottom.addView(input, LinearLayout.LayoutParams(0, WRAP, 1f))
        val send = TextView(this)
        send.text = "Enviar"
        send.setTextColor(Color.WHITE)
        send.textSize = 15f
        send.gravity = Gravity.CENTER
        send.background = rounded("#3A3A3C", 22)
        send.setPadding(dp(16), 0, dp(16), 0)
        // o botao nao pode roubar o foco do campo de texto: assim o teclado continua aberto
        send.isFocusable = false
        send.isFocusableInTouchMode = false
        send.setOnClickListener { sendMessage() }
        val slp = LinearLayout.LayoutParams(WRAP, dp(48))
        slp.marginStart = dp(8)
        bottom.addView(send, slp)
        root.addView(bottom)
        frame.addView(root, FrameLayout.LayoutParams(MATCH, MATCH))

        flashView = label("", 14f, Color.WHITE)
        flashView.background = rounded("#3A3A3C", 16)
        flashView.setPadding(dp(16), dp(10), dp(16), dp(10))
        flashView.gravity = Gravity.CENTER
        flashView.alpha = 0f
        val flp = FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        flp.bottomMargin = dp(96)
        frame.addView(flashView, flp)

        // faixa fina na borda esquerda: arrastar para a direita abre as conversas
        val edge = View(this)
        var downX = 0f
        edge.setOnTouchListener { _, ev ->
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> downX = ev.rawX
                android.view.MotionEvent.ACTION_UP -> {
                    if (ev.rawX - downX > dp(60)) openChats()
                }
            }
            true
        }
        frame.addView(edge, FrameLayout.LayoutParams(dp(16), MATCH))

        overlay = FrameLayout(this)
        overlay.visibility = View.GONE
        dim = View(this)
        dim.setBackgroundColor(Color.parseColor("#B3000000"))
        dim.setOnClickListener { closeSheet() }
        overlay.addView(dim, FrameLayout.LayoutParams(MATCH, MATCH))
        sheet = LinearLayout(this)
        sheet.orientation = LinearLayout.VERTICAL
        sheet.background = rounded("#1C1C1E", 24)
        sheet.setPadding(dp(16), dp(10), dp(16), dp(16))
        sheet.isClickable = true
        overlay.addView(sheet, FrameLayout.LayoutParams(MATCH, sheetH().toInt(), Gravity.BOTTOM))
        frame.addView(overlay, FrameLayout.LayoutParams(MATCH, MATCH))

        setContentView(frame)
    }

    private fun updateStatus() {
        status.text = modelStatus + "  ·  " + current.title
    }

    // fullScroll() joga o foco para uma bolha de texto e fecha o teclado; scrollTo() nao mexe no foco.
    private fun scrollDown() {
        scroll.post { scroll.scrollTo(0, chatBox.height) }
        scroll.postDelayed({ scroll.scrollTo(0, chatBox.height) }, 120)
    }

    private fun keepKeyboard() {
        input.requestFocus()
        showKeyboard(input)
    }

    private fun addBubble(msg: String, fromUser: Boolean, idx: Int = -1): TextView {
        val tv = TextView(this)
        tv.text = msg
        tv.textSize = 16f
        tv.setTextColor(Color.WHITE)
        tv.setTextIsSelectable(true)
        tv.setPadding(dp(14), dp(10), dp(14), dp(10))
        tv.background = rounded(if (fromUser) "#3A3A3C" else "#1C1C1E", 18)

        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.addView(tv, LinearLayout.LayoutParams(WRAP, WRAP))

        val copy = TextView(this)
        copy.text = "⧉ Copiar"
        copy.textSize = 12f
        copy.setTextColor(Color.GRAY)
        copy.setPadding(dp(8), dp(4), dp(8), dp(2))
        copy.setOnClickListener {
            val t = tv.text.toString()
            if (t == "...") flash("Aguarde a resposta") else copyToClip(t)
        }
        val clp = LinearLayout.LayoutParams(WRAP, WRAP)
        clp.gravity = if (fromUser) Gravity.END else Gravity.START
        wrap.addView(copy, clp)

        if (!fromUser && idx >= 0) {
            val acts = LinearLayout(this)
            acts.orientation = LinearLayout.HORIZONTAL
            acts.addView(smallAction("Resumo") { showSummary(idx) })
            val up = smallAction("👍") { vote(idx, true, acts) }
            val down = smallAction("👎") { vote(idx, false, acts) }
            acts.addView(up)
            acts.addView(down)
            wrap.addView(acts)
        }

        val lp = LinearLayout.LayoutParams(WRAP, WRAP)
        lp.gravity = if (fromUser) Gravity.END else Gravity.START
        lp.topMargin = dp(8)
        if (fromUser) lp.marginStart = dp(48) else lp.marginEnd = dp(48)
        chatBox.addView(wrap, lp)
        scrollDown()
        return tv
    }

    private fun smallAction(t: String, onClick: () -> Unit): TextView {
        val b = TextView(this)
        b.text = t
        b.textSize = 12f
        b.setTextColor(Color.GRAY)
        b.setPadding(dp(8), dp(4), dp(8), dp(2))
        b.setOnClickListener { onClick() }
        return b
    }

    private fun questionOf(idx: Int): String =
        if (idx >= 1 && idx - 1 < current.msgs.size) current.msgs[idx - 1].second else ""

    private fun vote(idx: Int, good: Boolean, acts: LinearLayout) {
        val q = questionOf(idx)
        val a = current.msgs.getOrNull(idx)?.second ?: ""
        if (good) {
            Extras.addFeedback(this, q, a, true, null)
            markVoted(acts, good)
            flash("Obrigado! Avaliação salva.")
        } else {
            showCorrection(q, a, acts)
        }
    }

    private fun markVoted(acts: LinearLayout, good: Boolean) {
        for (i in 0 until acts.childCount) {
            val v = acts.getChildAt(i)
            v.isEnabled = false
            v.alpha = 0.35f
        }
        acts.alpha = 1f
    }

    private fun showCorrection(q: String, a: String, acts: LinearLayout) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(label("Qual seria a resposta certa?", 14f, Color.LTGRAY))
        val ed = EditText(this)
        ed.setTextColor(Color.WHITE)
        ed.setPadding(dp(14), dp(12), dp(14), dp(12))
        ed.background = rounded("#2C2C2E", 14)
        box.addView(ed, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(button("Salvar correção") {
            Extras.addFeedback(this, q, a, false, ed.text.toString().trim())
            hideKeyboard()
            markVoted(acts, false)
            closeSheet()
            flash("Correção salva para o próximo treino.")
        })
        showSheet("Errei", box)
        ed.requestFocus()
        ed.postDelayed({ showKeyboard(ed) }, 300)
    }

    private fun showSummary(idx: Int) {
        val q = questionOf(idx)
        val reply = current.msgs.getOrNull(idx)?.second ?: ""
        val isCalc = Calc.tryCalc(q) != null
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        fun line(t: String) {
            val tv = label(t, 15f, Color.WHITE)
            tv.setPadding(0, dp(10), 0, dp(4))
            box.addView(tv)
        }
        line("1. Pergunta lida: ${q.length} letras.")
        line("2. Histórico: ${maxOf(0, idx - 1)} mensagens antes desta. O modelo enxerga só as últimas ~300 letras.")
        if (isCalc) {
            line("3. Resposta: conta calculada pelo app, sem passar pelo modelo.")
        } else {
            line("3. Resposta: gerada pelo modelo, letra por letra, até 140 letras. Saiu com ${reply.length} letras.")
        }
        line("4. Mensagens de hoje: ${Extras.usageToday(this)} de ${Extras.LIMIT}.")
        showSheet("Resumo", box)
    }

    private fun copyToClip(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("claudio", text))
        flash("Copiado")
    }

    private fun render() {
        chatBox.removeAllViews()
        if (current.msgs.isEmpty()) {
            addBubble("Oi! Eu sou o CLAUDIO. Escreva uma mensagem.", false)
        } else {
            for ((i, m) in current.msgs.withIndex()) addBubble(m.second, m.first == "user", i)
        }
        updateStatus()
    }

    // ------------------------------------------------------------ conversas

    private fun newChatObj(): ChatStore.Chat {
        val now = System.currentTimeMillis()
        return ChatStore.Chat(now.toString(), "Nova conversa", now)
    }

    private fun shortTitle(text: String): String {
        val t = text.replace("\n", " ").trim()
        return if (t.length > 28) t.substring(0, 28) + "…" else t
    }

    private fun startNewChat() {
        if (busy) { flash("Aguarde a resposta"); return }
        if (current.msgs.isEmpty()) { flash("Esta já é uma conversa nova"); return }
        val c = newChatObj()
        chats.add(0, c)
        current = c
        ChatStore.save(this, chats)
        render()
    }

    private fun switchTo(c: ChatStore.Chat) {
        if (busy) { flash("Aguarde a resposta"); return }
        current = c
        render()
    }

    private fun openChats() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(button("＋  Nova conversa") { closeSheet(); startNewChat() })

        for (c in chats.sortedByDescending { it.updated }) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.background = rounded(if (c === current) "#2C2C2E" else "#242426", 14)
            row.setPadding(dp(14), dp(12), dp(14), dp(12))
            val t = label((if (c === current) "● " else "") + c.title, 16f, Color.WHITE)
            t.maxLines = 1
            t.setPadding(0, 0, 0, 0)
            row.addView(t)
            val sub = label("${c.msgs.size} mensagens", 12f, Color.GRAY)
            sub.setPadding(0, 0, 0, 0)
            row.addView(sub)
            row.setOnClickListener { closeSheet(); switchTo(c) }
            row.setOnLongClickListener { chatOptions(c); true }
            val lp = LinearLayout.LayoutParams(MATCH, WRAP)
            lp.topMargin = dp(8)
            box.addView(row, lp)
        }

        val hint = label("Segure uma conversa para renomear ou apagar.", 12f, Color.GRAY)
        hint.gravity = Gravity.CENTER
        box.addView(hint)

        box.addView(divider())
        val cfg = LinearLayout(this)
        cfg.orientation = LinearLayout.HORIZONTAL
        cfg.gravity = Gravity.CENTER_VERTICAL
        cfg.background = rounded("#2C2C2E", 14)
        cfg.setPadding(dp(10), dp(4), dp(14), dp(4))
        cfg.addView(gearView(40))
        val cfgLabel = label("Configurações", 16f, Color.WHITE)
        cfgLabel.setPadding(dp(4), 0, 0, 0)
        cfg.addView(cfgLabel)
        cfg.setOnClickListener { openSettings() }
        box.addView(cfg, LinearLayout.LayoutParams(MATCH, WRAP))

        showSheet("Conversas", box)
    }

    private fun chatOptions(c: ChatStore.Chat) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(label(c.title, 14f, Color.LTGRAY))
        box.addView(button("Renomear") { renameChat(c) })
        box.addView(button("Apagar conversa", "#3A1F1F", Color.parseColor("#FF6B6B")) { confirmDelete(c) })
        showSheet("Conversa", box) { openChats() }
    }

    private fun renameChat(c: ChatStore.Chat) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val ed = EditText(this)
        ed.setText(c.title)
        ed.setTextColor(Color.WHITE)
        ed.setPadding(dp(14), dp(12), dp(14), dp(12))
        ed.background = rounded("#2C2C2E", 14)
        box.addView(ed, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(button("Salvar") {
            val t = ed.text.toString().trim()
            if (t.isNotEmpty()) c.title = t
            ChatStore.save(this, chats)
            hideKeyboard()
            updateStatus()
            openChats()
        })
        showSheet("Renomear", box) { chatOptions(c) }
        ed.requestFocus()
        ed.postDelayed({ showKeyboard(ed) }, 300)
    }

    private fun confirmDelete(c: ChatStore.Chat) {
        if (busy) { flash("Aguarde a resposta"); return }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(label("Essa conversa some do celular. Não dá pra desfazer.", 14f, Color.LTGRAY))
        box.addView(button("Apagar de vez", "#8B1E1E", Color.WHITE) {
            chats.remove(c)
            if (chats.isEmpty()) chats.add(newChatObj())
            if (c === current) current = chats.maxByOrNull { it.updated } ?: chats[0]
            ChatStore.save(this, chats)
            closeSheet()
            render()
        })
        box.addView(button("Cancelar") { openChats() })
        showSheet("Apagar?", box) { chatOptions(c) }
    }

    // ------------------------------------------------------------ enviar

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        if (busy) { flash("Aguarde a resposta"); return }
        if (!ClaudioEngine.ready) { flash("O modelo ainda está carregando"); return }
        if (!Extras.canSend(this)) { flash("Limite de ${Extras.LIMIT} mensagens por dia. Volta amanhã."); return }
        Extras.countSend(this)

        val chat = current
        if (chat.msgs.isEmpty()) {
            chat.title = shortTitle(text)
            chatBox.removeAllViews()
        }
        chat.msgs.add("user" to text)
        chat.updated = System.currentTimeMillis()
        ChatStore.save(this, chats)

        input.setText("")
        addBubble(text, true)
        val mem = Extras.memoryReply(this, text)
        if (mem != null) {
            val idx = chat.msgs.size
            chat.msgs.add("assistant" to mem)
            chat.updated = System.currentTimeMillis()
            ChatStore.save(this, chats)
            addBubble(mem, false, idx)
            keepKeyboard()
            return
        }
        val botIdx = chat.msgs.size
        val bot = addBubble("...", false)
        updateStatus()
        busy = true
        val snapshot = ArrayList(chat.msgs)

        Thread {
            var ok = true
            val reply = try {
                ClaudioEngine.chat(snapshot)
            } catch (e: Throwable) {
                ok = false
                "Erro: ${e.message}"
            }
            runOnUiThread {
                if (ok) {
                    chat.msgs.add("assistant" to reply)
                    chat.updated = System.currentTimeMillis()
                    ChatStore.save(this, chats)
                }
                if (chat === current) {
                    bot.text = reply
                    // botoes de resumo/avaliacao aparecem so depois da resposta
                    val wrapView = bot.parent as? LinearLayout
                    if (wrapView != null && wrapView.childCount == 1) {
                        val acts = LinearLayout(this)
                        acts.orientation = LinearLayout.HORIZONTAL
                        acts.addView(smallAction("Resumo") { showSummary(botIdx) })
                        acts.addView(smallAction("👍") { vote(botIdx, true, acts) })
                        acts.addView(smallAction("👎") { vote(botIdx, false, acts) })
                        wrapView.addView(acts)
                    }
                }
                busy = false
                scrollDown()
                keepKeyboard()
            }
        }.start()
        keepKeyboard()
    }

    // ------------------------------------------------------------ configuracoes (dentro do painel de conversas)

    private fun openSettings() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL

        val (up, down) = Extras.feedbackCounts(this)
        box.addView(label("Uso e treino", 14f, Color.LTGRAY))
        box.addView(label("Mensagens hoje: ${Extras.usageToday(this)} de ${Extras.LIMIT}", 14f, Color.WHITE))
        box.addView(label("Avaliações: 👍 $up   👎 $down", 14f, Color.WHITE))
        box.addView(label("Exemplos que você ensinou: ${Extras.teachCount(this)}", 14f, Color.WHITE))
        box.addView(button("Ensinar o CLAUDIO") { showTeach() })
        box.addView(button("Memória (${Extras.memoryList(this).size} coisas guardadas)") { showMemory() })
        box.addView(button("Copiar dados de treino") {
            val t = Extras.teachText(this)
            if (t.isEmpty()) flash("Ainda não tem nada ensinado") else copyToClip(t)
        })

        box.addView(label("Chave de API", 14f, Color.LTGRAY))
        val keyView = label(apiKey(), 13f, Color.WHITE)
        keyView.typeface = Typeface.MONOSPACE
        keyView.setTextIsSelectable(true)
        box.addView(keyView)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val copyBtn = button("Copiar") { copyToClip(keyView.text.toString()) }
        val cp = LinearLayout.LayoutParams(0, WRAP, 1f)
        cp.marginEnd = dp(6)
        row.addView(copyBtn, cp)
        val newBtn = button("Gerar nova") {
            val k = newKey()
            prefs.edit().putString("api_key", k).apply()
            keyView.text = k
            flash("Chave nova gerada. A antiga deixou de valer.")
        }
        row.addView(newBtn, LinearLayout.LayoutParams(0, WRAP, 1f))
        box.addView(row)

        box.addView(label("Servidor de API (porta ${ApiServer.PORT})", 14f, Color.LTGRAY))
        val urls = label("", 13f, Color.WHITE)
        urls.setTextIsSelectable(true)
        lateinit var toggle: TextView

        fun refresh() {
            toggle.text = if (ApiServer.running) "Ligado  ·  toque para desligar" else "Desligado  ·  toque para ligar"
            urls.text = if (ApiServer.running) {
                "Endereços (mesma rede Wi-Fi):\n" +
                    ApiServer.localIps().joinToString("\n") { "http://$it:${ApiServer.PORT}/v1/chat" }
            } else {
                "Servidor desligado"
            }
        }

        toggle = button("") {
            if (ApiServer.running) {
                stopServer()
                refresh()
            } else {
                startServer { ok, msg ->
                    if (!ok) flash("Não consegui ligar: $msg")
                    refresh()
                }
            }
        }
        box.addView(toggle)
        refresh()
        box.addView(urls)

        box.addView(label("Exemplo de uso", 12f, Color.LTGRAY))
        val ex = label(
            """curl -X POST http://IP:8080/v1/chat \
 -H "Authorization: Bearer SUA_CHAVE" \
 -H "Content-Type: application/json" \
 -d '{"message":"Oi!"}'""",
            11f, Color.GRAY
        )
        ex.typeface = Typeface.MONOSPACE
        ex.setTextIsSelectable(true)
        box.addView(ex)

        showSheet("Configurações", box) { openChats() }
    }

    private fun showTeach() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(label("Enviar direto para o treino (GitHub)", 14f, Color.LTGRAY))
        val tok = EditText(this)
        tok.setTextColor(Color.WHITE)
        tok.hint = if (Extras.getToken(this).isEmpty()) "Cole seu token do GitHub" else "Token salvo (cole outro para trocar)"
        tok.setHintTextColor(Color.GRAY)
        tok.setPadding(dp(14), dp(12), dp(14), dp(12))
        tok.background = rounded("#2C2C2E", 14)
        box.addView(tok, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(button("Salvar token") {
            val t = tok.text.toString().trim()
            if (t.isNotEmpty()) { Extras.setToken(this, t); hideKeyboard(); flash("Token salvo.") }
        })
        box.addView(button("Enviar exemplos para treinar") { confirmSendToTrain() })
        box.addView(label("Pergunta", 14f, Color.LTGRAY))
        val q = EditText(this)
        q.setTextColor(Color.WHITE)
        q.setPadding(dp(14), dp(12), dp(14), dp(12))
        q.background = rounded("#2C2C2E", 14)
        box.addView(q, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(label("Resposta certa", 14f, Color.LTGRAY))
        val a = EditText(this)
        a.setTextColor(Color.WHITE)
        a.setPadding(dp(14), dp(12), dp(14), dp(12))
        a.background = rounded("#2C2C2E", 14)
        box.addView(a, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(button("Salvar exemplo") {
            Extras.addTeach(this, q.text.toString(), a.text.toString())
            hideKeyboard()
            flash("Ensinado! Vale no próximo treino.")
            openSettings()
        })
        box.addView(label("Ou cole várias conversas (formato Usuário: / CLAUDIO:, linha em branco entre elas)", 13f, Color.LTGRAY))
        val bulk = EditText(this)
        bulk.setTextColor(Color.WHITE)
        bulk.minLines = 6
        bulk.gravity = Gravity.TOP
        bulk.setPadding(dp(14), dp(12), dp(14), dp(12))
        bulk.background = rounded("#2C2C2E", 14)
        box.addView(bulk, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(button("Salvar conversas") {
            if (Extras.addRaw(this, bulk.text.toString())) {
                hideKeyboard()
                flash("Conversas salvas. Vale no próximo treino.")
                openSettings()
            } else {
                flash("Formato inválido: use 'Usuário:' e 'CLAUDIO:'")
            }
        })
        box.addView(button("Copiar prompt para outra IA gerar exemplos") { copyToClip(TEACH_PROMPT) })
        showSheet("Ensinar", box) { openSettings() }
    }

    private fun showMemory() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val l = Extras.memoryList(this)
        box.addView(label(
            if (l.isEmpty()) "Nada guardado ainda. Diga no chat: 'lembra que meu nome é ...'"
            else l.joinToString("\n") { "• " + it.first + ": " + it.second },
            15f, Color.WHITE))
        box.addView(label("Adicionar ou trocar (formato chave: valor)", 13f, Color.LTGRAY))
        val ed = EditText(this)
        ed.setTextColor(Color.WHITE)
        ed.hint = "ex: cidade: Salvador"
        ed.setHintTextColor(Color.GRAY)
        ed.setPadding(dp(14), dp(12), dp(14), dp(12))
        ed.background = rounded("#2C2C2E", 14)
        box.addView(ed, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(button("Salvar na memória") {
            val t = ed.text.toString()
            val i = t.indexOf(':')
            if (i > 0) {
                Extras.addMemory(this, t.substring(0, i), t.substring(i + 1))
                hideKeyboard()
                flash("Guardado.")
                showMemory()
            } else {
                flash("Use o formato chave: valor")
            }
        })
        box.addView(button("Esquecer tudo", "#3A1F1F", Color.parseColor("#FF6B6B")) {
            Extras.clearMemory(this)
            flash("Memória apagada.")
            showMemory()
        })
        showSheet("Memória", box) { openSettings() }
    }

    private fun confirmSendToTrain() {
        if (Extras.getToken(this).isEmpty()) { flash("Salve o token do GitHub primeiro"); return }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(label("Isso manda ${Extras.teachCount(this)} exemplos para o repo e começa um treino de cerca de 1h30. Quer enviar?", 14f, Color.WHITE))
        box.addView(button("Sim, enviar e treinar") {
            closeSheet()
            sendToTrain()
        })
        box.addView(button("Cancelar") { showTeach() })
        showSheet("Treinar?", box) { showTeach() }
    }

    private fun sendToTrain() {
        val token = Extras.getToken(this)
        val text = Extras.teachText(this)
        if (text.isEmpty()) { flash("Nada ensinado ainda"); return }
        flash("Enviando para o GitHub...")
        Thread {
            val msg = try {
                Extras.pushTraining(token, "lucaomemo02-bit/Claudio", text)
            } catch (e: Exception) {
                "Sem conexão: ${e.message}"
            }
            runOnUiThread { flash(msg) }
        }.start()
    }

    private val TEACH_PROMPT = """Gere 50 conversas curtas em português do Brasil, exatamente neste formato, sem nada além disso:
cada troca tem uma linha "Usuário: ..." e uma linha "CLAUDIO: ...", e há uma linha em branco entre as conversas.
As respostas do CLAUDIO têm no máximo 2 frases, são simples, corretas e educadas, sem listas nem markdown.
Assunto: [coloque o assunto aqui].
Exemplo:

Usuário: qual é a capital da Bahia?
CLAUDIO: A capital da Bahia é Salvador.

Usuário: obrigado
CLAUDIO: De nada! Se precisar de mais alguma coisa, é só chamar."""

    private fun startServer(done: ((Boolean, String) -> Unit)?) {
        Thread {
            try {
                ApiServer.start { apiKey() }
                prefs.edit().putBoolean("server_on", true).apply()
                runOnUiThread { done?.invoke(true, "") }
            } catch (e: Exception) {
                runOnUiThread { done?.invoke(false, e.message ?: "erro") }
            }
        }.start()
    }

    private fun stopServer() {
        ApiServer.stop()
        prefs.edit().putBoolean("server_on", false).apply()
    }
}
