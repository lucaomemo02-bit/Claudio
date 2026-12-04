package com.lucaomemo.claudio

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.security.SecureRandom

class MainActivity : Activity() {

    private lateinit var chatBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var chats: MutableList<ChatStore.Chat>
    private lateinit var current: ChatStore.Chat
    private var modelStatus = "Carregando modelo..."
    @Volatile private var busy = false

    private val prefs by lazy { getSharedPreferences("claudio", Context.MODE_PRIVATE) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun newKey(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return "cld-" + bytes.joinToString("") { "%02x".format(it) }
    }

    private fun apiKey(): String {
        return prefs.getString("api_key", null)
            ?: newKey().also { prefs.edit().putString("api_key", it).apply() }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun copyToClip(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("claudio", text))
        toast("Copiado")
    }

    private fun newChatObj(): ChatStore.Chat {
        val now = System.currentTimeMillis()
        return ChatStore.Chat(now.toString(), "Nova conversa", now)
    }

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

    // ------------------------------------------------------------ interface

    private fun headerButton(label: String, sizeSp: Float, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = label
        b.textSize = sizeSp
        b.setTextColor(Color.WHITE)
        b.setBackgroundColor(Color.TRANSPARENT)
        b.setOnClickListener { onClick() }
        return b
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.BLACK)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(dp(4), dp(10), dp(4), dp(6))

        header.addView(headerButton("☰", 22f) { showChats() }, LinearLayout.LayoutParams(dp(52), dp(48)))

        val logo = ImageView(this)
        logo.setImageResource(R.mipmap.ic_launcher)
        header.addView(logo, LinearLayout.LayoutParams(dp(36), dp(36)))

        val title = TextView(this)
        title.text = "CLAUDIO"
        title.textSize = 20f
        title.setTypeface(Typeface.DEFAULT_BOLD)
        title.setTextColor(Color.WHITE)
        val tlp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        tlp.marginStart = dp(10)
        header.addView(title, tlp)

        header.addView(headerButton("＋", 24f) { startNewChat() }, LinearLayout.LayoutParams(dp(52), dp(48)))
        header.addView(headerButton("⚙", 22f) { showSettings() }, LinearLayout.LayoutParams(dp(52), dp(48)))
        root.addView(header)

        status = TextView(this)
        status.text = modelStatus
        status.textSize = 12f
        status.setTextColor(Color.GRAY)
        status.maxLines = 1
        status.setPadding(dp(16), 0, dp(16), dp(4))
        root.addView(status)

        scroll = ScrollView(this)
        chatBox = LinearLayout(this)
        chatBox.orientation = LinearLayout.VERTICAL
        chatBox.setPadding(dp(12), dp(4), dp(12), dp(12))
        scroll.addView(chatBox, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.HORIZONTAL
        bottom.gravity = Gravity.CENTER_VERTICAL
        bottom.setPadding(dp(10), dp(8), dp(10), dp(10))

        input = EditText(this)
        input.hint = "Mensagem"
        input.setHintTextColor(Color.GRAY)
        input.setTextColor(Color.WHITE)
        input.maxLines = 4
        input.setPadding(dp(16), dp(10), dp(16), dp(10))
        val bg = GradientDrawable()
        bg.cornerRadius = dp(22).toFloat()
        bg.setColor(Color.parseColor("#1C1C1E"))
        input.background = bg
        bottom.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        // O botao nao pode roubar o foco do campo de texto: assim o teclado continua aberto.
        val send = Button(this)
        send.text = "Enviar"
        send.isFocusable = false
        send.isFocusableInTouchMode = false
        send.setOnClickListener { sendMessage() }
        bottom.addView(send, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)))
        root.addView(bottom)

        setContentView(root)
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
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun addBubble(msg: String, fromUser: Boolean): TextView {
        val tv = TextView(this)
        tv.text = msg
        tv.textSize = 16f
        tv.setTextColor(Color.WHITE)
        tv.setTextIsSelectable(true)
        tv.setPadding(dp(14), dp(10), dp(14), dp(10))
        val bg = GradientDrawable()
        bg.cornerRadius = dp(18).toFloat()
        bg.setColor(Color.parseColor(if (fromUser) "#3A3A3C" else "#1C1C1E"))
        tv.background = bg
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.addView(tv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val copy = TextView(this)
        copy.text = "⧉ Copiar"
        copy.textSize = 12f
        copy.setTextColor(Color.GRAY)
        copy.setPadding(dp(8), dp(4), dp(8), dp(2))
        copy.setOnClickListener {
            val t = tv.text.toString()
            if (t == "...") toast("Aguarde a resposta") else copyToClip(t)
        }
        val clp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        clp.gravity = if (fromUser) Gravity.END else Gravity.START
        wrap.addView(copy, clp)

        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.gravity = if (fromUser) Gravity.END else Gravity.START
        lp.topMargin = dp(8)
        if (fromUser) lp.marginStart = dp(48) else lp.marginEnd = dp(48)
        chatBox.addView(wrap, lp)
        scrollDown()
        return tv
    }

    private fun render() {
        chatBox.removeAllViews()
        if (current.msgs.isEmpty()) {
            addBubble("Oi! Eu sou o CLAUDIO. Escreva uma mensagem.", false)
        } else {
            for ((role, text) in current.msgs) addBubble(text, role == "user")
        }
        updateStatus()
    }

    // ------------------------------------------------------------ conversas

    private fun shortTitle(text: String): String {
        val t = text.replace("\n", " ").trim()
        return if (t.length > 28) t.substring(0, 28) + "…" else t
    }

    private fun startNewChat() {
        if (busy) { toast("Aguarde a resposta"); return }
        if (current.msgs.isEmpty()) { toast("Esta já é uma conversa nova"); return }
        val c = newChatObj()
        chats.add(0, c)
        current = c
        ChatStore.save(this, chats)
        render()
    }

    private fun switchTo(c: ChatStore.Chat) {
        if (busy) { toast("Aguarde a resposta"); return }
        current = c
        render()
    }

    private fun renameChat(c: ChatStore.Chat) {
        val ed = EditText(this)
        ed.setText(c.title)
        ed.setTextColor(Color.WHITE)
        AlertDialog.Builder(this)
            .setTitle("Renomear")
            .setView(ed)
            .setPositiveButton("Salvar") { _, _ ->
                val t = ed.text.toString().trim()
                if (t.isNotEmpty()) c.title = t
                ChatStore.save(this, chats)
                updateStatus()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun deleteChat(c: ChatStore.Chat) {
        if (busy) { toast("Aguarde a resposta"); return }
        AlertDialog.Builder(this)
            .setTitle("Apagar conversa?")
            .setMessage(c.title)
            .setPositiveButton("Apagar") { _, _ ->
                chats.remove(c)
                if (chats.isEmpty()) chats.add(newChatObj())
                if (c === current) current = chats.maxByOrNull { it.updated } ?: chats[0]
                ChatStore.save(this, chats)
                render()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showChatOptions(c: ChatStore.Chat) {
        AlertDialog.Builder(this)
            .setTitle(c.title)
            .setItems(arrayOf("Renomear", "Apagar")) { _, which ->
                if (which == 0) renameChat(c) else deleteChat(c)
            }
            .show()
    }

    private fun showChats() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(16), dp(8), dp(16), dp(8))

        lateinit var dlg: AlertDialog

        val newBtn = Button(this)
        newBtn.text = "＋ Nova conversa"
        newBtn.setOnClickListener {
            dlg.dismiss()
            startNewChat()
        }
        box.addView(newBtn)

        for (c in chats.sortedByDescending { it.updated }) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(dp(8), dp(12), dp(8), dp(12))

            val t = TextView(this)
            t.text = (if (c === current) "● " else "") + c.title
            t.textSize = 16f
            t.setTextColor(Color.WHITE)
            t.maxLines = 1
            row.addView(t)

            val sub = TextView(this)
            sub.text = "${c.msgs.size} mensagens"
            sub.textSize = 12f
            sub.setTextColor(Color.GRAY)
            row.addView(sub)

            row.setOnClickListener {
                dlg.dismiss()
                switchTo(c)
            }
            row.setOnLongClickListener {
                dlg.dismiss()
                showChatOptions(c)
                true
            }
            box.addView(row)
        }

        val hint = TextView(this)
        hint.text = "Segure uma conversa para renomear ou apagar."
        hint.textSize = 12f
        hint.setTextColor(Color.GRAY)
        hint.setPadding(0, dp(12), 0, 0)
        box.addView(hint)

        val sv = ScrollView(this)
        sv.addView(box)
        dlg = AlertDialog.Builder(this)
            .setTitle("Conversas")
            .setView(sv)
            .setNegativeButton("Fechar", null)
            .create()
        dlg.show()
    }

    // ------------------------------------------------------------ enviar

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        if (busy) { toast("Aguarde a resposta"); return }
        if (!ClaudioEngine.ready) { toast("O modelo ainda está carregando"); return }

        val chat = current
        val firstTurn = chat.msgs.isEmpty()
        if (firstTurn) {
            chat.title = shortTitle(text)
            chatBox.removeAllViews()
        }
        chat.msgs.add("user" to text)
        chat.updated = System.currentTimeMillis()
        ChatStore.save(this, chats)

        input.setText("")
        addBubble(text, true)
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
                if (chat === current) bot.text = reply
                busy = false
                scrollDown()
                keepKeyboard()
            }
        }.start()
        keepKeyboard()
    }

    // ------------------------------------------------------------ servidor / chave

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

    private fun label(t: String, sp: Float, color: Int): TextView {
        val tv = TextView(this)
        tv.text = t
        tv.textSize = sp
        tv.setTextColor(color)
        tv.setPadding(0, dp(6), 0, dp(2))
        return tv
    }

    private fun showSettings() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(12), dp(20), dp(4))

        box.addView(label("Chave de API", 14f, Color.LTGRAY))
        val keyView = label(apiKey(), 13f, Color.WHITE)
        keyView.typeface = Typeface.MONOSPACE
        keyView.setTextIsSelectable(true)
        box.addView(keyView)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val copy = Button(this)
        copy.text = "Copiar"
        copy.setOnClickListener { copyToClip(keyView.text.toString()) }
        val renew = Button(this)
        renew.text = "Gerar nova"
        renew.setOnClickListener {
            val k = newKey()
            prefs.edit().putString("api_key", k).apply()
            keyView.text = k
        }
        row.addView(copy)
        row.addView(renew)
        box.addView(row)

        val urls = label("", 13f, Color.WHITE)
        urls.setTextIsSelectable(true)
        fun refreshUrls() {
            urls.text = if (ApiServer.running) {
                "Servidor ligado. Endereços (mesma rede Wi-Fi):\n" +
                    ApiServer.localIps().joinToString("\n") { "http://$it:${ApiServer.PORT}/v1/chat" }
            } else {
                "Servidor desligado"
            }
        }

        val sw = Switch(this)
        sw.text = "Servidor de API (porta ${ApiServer.PORT})"
        sw.setTextColor(Color.WHITE)
        sw.isChecked = ApiServer.running
        sw.setOnCheckedChangeListener { btn, on ->
            if (on) {
                startServer { ok, msg ->
                    if (!ok) {
                        btn.isChecked = false
                        toast("Não consegui ligar: $msg")
                    }
                    refreshUrls()
                }
            } else {
                stopServer()
                refreshUrls()
            }
        }
        box.addView(sw)
        refreshUrls()
        box.addView(urls)

        box.addView(label("Exemplo:", 12f, Color.LTGRAY))
        val example = label(
            """curl -X POST http://IP:8080/v1/chat \
 -H "Authorization: Bearer SUA_CHAVE" \
 -H "Content-Type: application/json" \
 -d '{"message":"Oi!"}'""",
            11f, Color.GRAY
        )
        example.typeface = Typeface.MONOSPACE
        example.setTextIsSelectable(true)
        box.addView(example)

        val sv = ScrollView(this)
        sv.addView(box)
        AlertDialog.Builder(this)
            .setTitle("Configurações")
            .setView(sv)
            .setPositiveButton("Fechar", null)
            .show()
    }
}
