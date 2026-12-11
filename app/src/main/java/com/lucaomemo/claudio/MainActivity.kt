package com.lucaomemo.claudio

import android.app.Activity
import android.content.ClipData
import android.speech.tts.TextToSpeech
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
import android.content.ContentValues
import android.content.Intent
import android.provider.MediaStore
import android.net.Uri
import java.net.URLEncoder
import java.security.SecureRandom

class MainActivity : Activity() {

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var chatBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var logo: ImageView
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

    private fun showSheet(title: String, body: View, light: Boolean = false, back: (() -> Unit)? = null) {
        sheet.removeAllViews()
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        val left = iconOnly(if (back != null) "back" else "close") {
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
        sheet.background = rounded(if (light) "#FFFFFF" else "#1C1C1E", 24)
        if (light) tintLight(sheet)

        if (!sheetOpen) {
            sheetOpen = true
            overlay.visibility = View.VISIBLE
            dim.alpha = 0f
            dim.animate().alpha(1f).setDuration(200).start()
            sheet.translationY = sheetH()
            sheet.animate().translationY(0f).setDuration(260).start()
        }
    }

    // deixa o painel branco com textos escuros, para ficar facil de ler
    private fun tintLight(v: View) {
        if (v is TextView) {
            val c = v.currentTextColor
            if (c == Color.WHITE || c == Color.LTGRAY) v.setTextColor(Color.parseColor("#111111"))
            else if (c == Color.GRAY) v.setTextColor(Color.parseColor("#555555"))
            if (v.isClickable) v.background = rounded("#E5E5EA", 14)
        }
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) tintLight(v.getChildAt(i))
        }
    }

    private fun closeSheet() {
        if (!sheetOpen) return
        sheetOpen = false
        hideKeyboard()
        if (!drawerOpen) dim.animate().alpha(0f).setDuration(200).start()
        sheet.animate().translationY(sheetH()).setDuration(220).withEndAction {
            if (!sheetOpen && !drawerOpen) overlay.visibility = View.GONE
        }.start()
    }

    private var drawerOpen = false
    private val REQ_IMG = 42
    private val REQ_FILE = 43
    private val REQ_CAM = 44
    private var pendingImage: Uri? = null
    private var cameraUri: Uri? = null
    private lateinit var previewRow: LinearLayout
    private lateinit var modelChipLabel: TextView
    private var tts: TextToSpeech? = null
    private var tx0 = 0f
    private var ty0 = 0f
    private var swiped = false

    // gesto global: esquerda -> direita abre as conversas; direita -> esquerda fecha
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                tx0 = ev.rawX
                ty0 = ev.rawY
                swiped = false
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - tx0
                val dy = ev.rawY - ty0
                if (!swiped && Math.abs(dy) < dp(50)) {
                    if (!drawerOpen && !sheetOpen && dx > dp(70)) {
                        swiped = true
                        openDrawerView()
                        val cancel = android.view.MotionEvent.obtain(ev)
                        cancel.action = android.view.MotionEvent.ACTION_CANCEL
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                        return true
                    }
                    if (drawerOpen && dx < -dp(70)) {
                        swiped = true
                        closeDrawerView()
                        return true
                    }
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
    private lateinit var drawer: LinearLayout

    private fun drawerW(): Int = (resources.displayMetrics.widthPixels * 0.8f).toInt()

    private fun openDrawerView() {
        refreshDrawer()
        drawerOpen = true
        overlay.visibility = View.VISIBLE
        if (!sheetOpen) {
            dim.alpha = 0f
            dim.animate().alpha(1f).setDuration(200).start()
        }
        drawer.translationX = -drawerW().toFloat()
        drawer.animate().translationX(0f).setDuration(260).start()
    }

    private fun closeDrawerView() {
        if (!drawerOpen) return
        drawerOpen = false
        if (!sheetOpen) dim.animate().alpha(0f).setDuration(200).start()
        drawer.animate().translationX(-drawerW().toFloat()).setDuration(220).withEndAction {
            if (!drawerOpen && !sheetOpen) overlay.visibility = View.GONE
        }.start()
    }

    private fun refreshDrawer() {
        drawer.removeAllViews()
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val logo = ImageView(this)
        logo.setImageResource(R.mipmap.ic_launcher)
        head.addView(logo, LinearLayout.LayoutParams(dp(32), dp(32)))
        val t = label("CLAUDIO", 20f, Color.WHITE)
        t.setTypeface(Typeface.DEFAULT_BOLD)
        val tlp = LinearLayout.LayoutParams(WRAP, WRAP)
        tlp.marginStart = dp(10)
        head.addView(t, tlp)
        val hlp = LinearLayout.LayoutParams(MATCH, WRAP)
        hlp.topMargin = dp(40)
        hlp.bottomMargin = dp(16)
        drawer.addView(head, hlp)

        drawer.addView(iconRow("plus", "Nova conversa") { closeDrawerView(); startNewChat() })
        drawer.addView(label("Recentes", 13f, Color.GRAY).also { it.setPadding(dp(4), dp(18), 0, dp(6)) })

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        for (c in chats.sortedByDescending { it.updated }) {
            val row = label(c.title, 16f, Color.WHITE)
            row.maxLines = 1
            row.setPadding(dp(12), dp(12), dp(12), dp(12))
            if (c === current) row.background = rounded("#2C2C2E", 12)
            row.setOnClickListener { closeDrawerView(); switchTo(c) }
            row.setOnLongClickListener { chatOptions(c); true }
            col.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        val list = ScrollView(this)
        list.addView(col)
        drawer.addView(list, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val cfg = LinearLayout(this)
        cfg.orientation = LinearLayout.HORIZONTAL
        cfg.gravity = Gravity.CENTER_VERTICAL
        cfg.setPadding(dp(8), dp(12), dp(8), dp(12))
        cfg.addView(gearView(40))
        cfg.addView(label("Configurações", 16f, Color.WHITE).also { it.setPadding(dp(4), 0, 0, 0) })
        cfg.setOnClickListener { closeDrawerView(); openSettings() }
        drawer.addView(cfg, LinearLayout.LayoutParams(MATCH, WRAP))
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
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) tts?.language = java.util.Locale("pt", "BR")
        }

        chats = ChatStore.load(this)
        chats.removeAll { it.msgs.isEmpty() }
        current = newChatObj()
        chats.add(0, current)
        ChatStore.save(this, chats)
        render()

        Thread {
            ClaudioEngine.load(applicationContext)
            runOnUiThread {
                modelStatus = if (ClaudioEngine.ready) "Modelo carregado" else "Erro ao carregar: ${ClaudioEngine.loadError}"
                updateStatus()
            }
        }.start()

        if (prefs.getBoolean("server_on", false)) startServer(null)
        if (!prefs.getBoolean("boas_vindas", false)) showWelcome()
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
        header.addView(iconOnly("menu") { openChats() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        logo = ImageView(this)
        logo.setImageResource(R.mipmap.ic_launcher)
        header.addView(logo, LinearLayout.LayoutParams(dp(46), dp(46)))
        val title = label("CLAUDIO", 22f, Color.WHITE)
        title.setTypeface(Typeface.DEFAULT_BOLD)
        val tlp = LinearLayout.LayoutParams(0, WRAP, 1f)
        tlp.marginStart = dp(10)
        header.addView(title, tlp)
        header.addView(iconOnly("plus") { startNewChat() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(header)

        status = label(modelStatus, 12f, Color.GRAY)
        status.maxLines = 1
        status.setPadding(dp(16), 0, dp(16), dp(4))
        root.addView(status)

        scroll = ScrollView(this)
        chatBox = LinearLayout(this)
        chatBox.orientation = LinearLayout.VERTICAL
        chatBox.setPadding(dp(12), dp(4), dp(12), dp(56))
        scroll.addView(chatBox, LinearLayout.LayoutParams(MATCH, WRAP))
        val sFrame = FrameLayout(this)
        sFrame.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        // degrade escuro sobre o fim das mensagens: as mensagens somem suavemente antes da barra
        val fade = View(this)
        fade.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#00000000"), Color.parseColor("#F2000000"))
        )
        sFrame.addView(fade, FrameLayout.LayoutParams(MATCH, dp(56), Gravity.BOTTOM))
        root.addView(sFrame, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.HORIZONTAL
        bottom.gravity = Gravity.CENTER_VERTICAL
        bottom.setPadding(dp(10), dp(8), dp(10), dp(10))
        // efeito vidro: fundo escuro translucido com borda de cima arredondada
        val glass = GradientDrawable()
        glass.setColor(Color.parseColor("#D9101012"))
        glass.setStroke(dp(1), Color.parseColor("#3DFFFFFF"))
        glass.cornerRadii = floatArrayOf(dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), 0f, 0f, 0f, 0f)
        bottom.background = glass
        input = EditText(this)
        input.hint = "Mensagem"
        input.setHintTextColor(Color.GRAY)
        input.setTextColor(Color.WHITE)
        input.maxLines = 4
        input.setPadding(dp(16), dp(10), dp(16), dp(10))
        input.background = rounded("#1C1C1E", 22)
        val attach = iconOnly("clip") { showAttachMenu() }
        bottom.addView(attach, LinearLayout.LayoutParams(dp(44), dp(48)))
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
        previewRow = LinearLayout(this)
        previewRow.orientation = LinearLayout.HORIZONTAL
        previewRow.gravity = Gravity.CENTER_VERTICAL
        previewRow.setPadding(dp(14), dp(8), dp(14), 0)
        previewRow.visibility = View.GONE
        val bottomWrap = LinearLayout(this)
        bottomWrap.orientation = LinearLayout.VERTICAL
        bottomWrap.addView(previewRow)
        val disclaimer = label("O CLAUDIO é uma IA e pode cometer erros.", 11f, Color.parseColor("#7A7A80"))
        disclaimer.gravity = Gravity.CENTER
        disclaimer.setPadding(dp(8), dp(2), dp(8), 0)
        bottomWrap.addView(disclaimer)
        bottomWrap.addView(bottom)
        val chip = LinearLayout(this)
        chip.orientation = LinearLayout.HORIZONTAL
        chip.gravity = Gravity.CENTER_VERTICAL
        chip.setPadding(dp(14), 0, dp(14), dp(8))
        modelChipLabel = label(modelName(), 12f, Color.GRAY)
        modelChipLabel.setPadding(0, 0, dp(6), 0)
        chip.addView(modelChipLabel)
        val arrow = Ico(this, "back", Color.GRAY)
        arrow.rotation = -90f
        chip.addView(arrow, LinearLayout.LayoutParams(dp(10), dp(10)))
        chip.setOnClickListener { showModelSheet() }
        val chipLp = LinearLayout.LayoutParams(WRAP, WRAP)
        chipLp.gravity = Gravity.END
        bottomWrap.addView(chip, chipLp)
        root.addView(bottomWrap)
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
        dim.setOnClickListener { if (drawerOpen) closeDrawerView() else closeSheet() }
        overlay.addView(dim, FrameLayout.LayoutParams(MATCH, MATCH))
        sheet = LinearLayout(this)
        sheet.orientation = LinearLayout.VERTICAL
        sheet.background = rounded("#1C1C1E", 24)
        sheet.setPadding(dp(16), dp(10), dp(16), dp(16))
        sheet.isClickable = true
        overlay.addView(sheet, FrameLayout.LayoutParams(MATCH, sheetH().toInt(), Gravity.BOTTOM))
        drawer = LinearLayout(this)
        drawer.orientation = LinearLayout.VERTICAL
        drawer.setBackgroundColor(Color.parseColor("#111113"))
        drawer.setPadding(dp(16), 0, dp(16), dp(16))
        drawer.isClickable = true
        drawer.translationX = -drawerW().toFloat()
        overlay.addView(drawer, FrameLayout.LayoutParams(drawerW(), MATCH, Gravity.START))
        frame.addView(overlay, FrameLayout.LayoutParams(MATCH, MATCH))

        setContentView(frame)
    }

    // a estrela do logo gira enquanto o CLAUDIO responde
    private fun spinStep() {
        if (!busy) {
            logo.animate().rotation(0f).setDuration(200).start()
            return
        }
        logo.animate().rotationBy(360f).setDuration(1200)
            .setInterpolator(android.view.animation.LinearInterpolator())
            .withEndAction { spinStep() }.start()
    }

    // placeholder "..." pulsa enquanto a IA pensa
    private fun pulse(tv: TextView) {
        if (tv.text != "...") return
        tv.animate().alpha(0.25f).setDuration(450).withEndAction {
            tv.animate().alpha(1f).setDuration(450).withEndAction { pulse(tv) }.start()
        }.start()
    }

    // a resposta aparece digitada, letra por letra
    private fun typeOut(tv: TextView, full: String, from: Int = 0) {
        if (from >= full.length) { tv.text = full; return }
        val n = minOf(full.length, from + 2)
        tv.text = full.substring(0, n)
        tv.postDelayed({ typeOut(tv, full, n) }, 16)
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
        copy.text = "Copiar"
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
            acts.tag = "acts"
            acts.addView(smallIcon("speaker") { speak(tv.text.toString()) })
            acts.addView(smallIcon("up") { vote(idx, true, acts) })
            acts.addView(smallIcon("down") { vote(idx, false, acts) })
            acts.addView(smallIcon("reset") { regenerate(idx) })
            acts.addView(smallAction("Resumo") { showSummary(idx) })
            if (msg == "...") acts.visibility = View.GONE
            wrap.addView(acts)
        }

        val lp = LinearLayout.LayoutParams(WRAP, WRAP)
        lp.gravity = if (fromUser) Gravity.END else Gravity.START
        lp.topMargin = dp(8)
        if (fromUser) lp.marginStart = dp(48) else lp.marginEnd = dp(48)
        chatBox.addView(wrap, lp)
        if (fromUser) {
            // a mensagem sobe da barra de escrita e aparece
            wrap.alpha = 0f
            wrap.translationX = dp(30).toFloat()
            wrap.translationY = dp(48).toFloat()
            wrap.animate().alpha(1f).translationX(0f).translationY(0f)
                .setDuration(280).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        } else if (msg == "...") {
            pulse(tv)
        }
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
            tv.alpha = 0f
            tv.translationY = dp(8).toFloat()
            tv.animate().alpha(1f).translationY(0f)
                .setStartDelay(box.childCount * 140L).setDuration(320).start()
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
        if (q.isNotBlank()) {
            box.addView(button("Pesquisar no Google") {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8"))))
                } catch (e: Exception) {
                    flash("Não consegui abrir o navegador")
                }
            })
        }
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
            addBubble(dayGreeting(), false)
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
        if (sheetOpen) closeSheet()
        openDrawerView()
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

    private fun openImagePicker() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.type = "image/*"
        startActivityForResult(intent, REQ_IMG)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQ_IMG, REQ_FILE -> {
                val u = data?.data
                if (u != null) { pendingImage = u; refreshPreview() }
            }
            REQ_CAM -> {
                val u = cameraUri
                if (u != null) { pendingImage = u; refreshPreview() }
            }
        }
    }

    private fun showAttachMenu() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(iconRow("camera", "Câmera") { closeSheet(); openCamera() })
        box.addView(iconRow("image", "Imagem") { closeSheet(); openImagePicker() })
        box.addView(iconRow("file", "Arquivo") { closeSheet(); openFilePicker() })
        showSheet("Anexar", box)
    }

    private fun openCamera() {
        val values = ContentValues()
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "claudio_" + System.currentTimeMillis() + ".jpg")
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        cameraUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        val i = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        i.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri)
        try {
            startActivityForResult(i, REQ_CAM)
        } catch (e: Exception) {
            flash("Nenhum app de câmera disponível")
        }
    }

    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.type = "*/*"
        startActivityForResult(intent, REQ_FILE)
    }

    private fun fileName(u: Uri): String {
        contentResolver.query(u, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
        }
        return u.lastPathSegment ?: "arquivo"
    }

    // previa do anexo acima da caixa de escrita (a barra cresce para caber)
    private fun refreshPreview() {
        previewRow.removeAllViews()
        val u = pendingImage
        if (u == null) {
            previewRow.visibility = View.GONE
            return
        }
        previewRow.visibility = View.VISIBLE
        val mime = contentResolver.getType(u) ?: ""
        if (mime.startsWith("image/")) {
            val iv = ImageView(this)
            iv.setImageURI(u)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            previewRow.addView(iv, LinearLayout.LayoutParams(dp(72), dp(72)))
        } else {
            previewRow.addView(fileChip(fileName(u)), LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        previewRow.addView(iconOnly("close") {
            pendingImage = null
            refreshPreview()
        }, LinearLayout.LayoutParams(dp(40), dp(40)))
    }

    // teste: mostra a imagem no chat; o CLAUDIO ainda nao entende imagens
    private fun sendImageTest(uri: Uri, text: String) {
        val chat = current
        if (chat.msgs.isEmpty()) chatBox.removeAllViews()
        val mime = contentResolver.getType(uri) ?: ""
        val lp = LinearLayout.LayoutParams(WRAP, WRAP)
        lp.gravity = Gravity.END
        lp.topMargin = dp(8)
        if (mime.startsWith("image/")) {
            val thumb = ImageView(this)
            thumb.setImageURI(uri)
            thumb.adjustViewBounds = true
            thumb.maxWidth = dp(200)
            thumb.maxHeight = dp(200)
            chatBox.addView(thumb, lp)
        } else {
            chatBox.addView(fileChip(fileName(uri)).also {
                it.background = rounded("#3A3A3C", 14)
                it.setPadding(dp(14), dp(10), dp(14), dp(10))
            }, lp)
        }
        if (text.isNotEmpty()) addBubble(text, true)
        val userText = (if (text.isEmpty()) "" else text + " ") + "[imagem]"
        chat.msgs.add("user" to userText)
        val reply = "Recebi o anexo. Ainda não consigo ver imagens nem ler arquivos: esta entrada é só um teste."
        val idx = chat.msgs.size
        chat.msgs.add("assistant" to reply)
        chat.updated = System.currentTimeMillis()
        ChatStore.save(this, chats)
        addBubble(reply, false, idx)
        input.setText("")
        scrollDown()
    }

    private fun ico(kind: String, size: Int = 22, color: Int = Color.WHITE): Ico =
        Ico(this, kind, color).also { it.layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)) }

    private fun iconOnly(kind: String, onClick: () -> Unit): View =
        Ico(this, kind).also {
            it.setPadding(dp(10), dp(10), dp(10), dp(10))
            it.setOnClickListener { onClick() }
        }

    private fun smallIcon(kind: String, onClick: () -> Unit): View =
        Ico(this, kind, Color.GRAY).also {
            it.setPadding(dp(4), dp(4), dp(4), dp(4))
            it.layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            it.setOnClickListener { onClick() }
        }

    private fun iconRow(kind: String, text: String, bg: String = "#2C2C2E", color: Int = Color.WHITE, onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = rounded(bg, 14)
        row.setPadding(dp(14), dp(12), dp(14), dp(12))
        row.addView(ico(kind, 20, color))
        val t = label(text, 16f, color)
        t.setPadding(dp(10), 0, 0, 0)
        row.addView(t)
        row.setOnClickListener { onClick() }
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(8)
        row.layoutParams = lp
        return row
    }

    private fun fileChip(name: String): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(ico("file", 18))
        val t = label(name, 14f, Color.WHITE)
        t.setPadding(dp(8), 0, 0, 0)
        row.addView(t)
        return row
    }

    private fun logStep(body: TextView, text: String) {
        body.append("• " + text + "\n")
    }

    private fun generate(chat: ChatStore.Chat) {
        val botIdx = chat.msgs.size
        val bot = addBubble("...", false)
        updateStatus()
        busy = true
        spinStep()
        val snapshot = ArrayList(chat.msgs)

        val stepsBox = LinearLayout(this)
        stepsBox.orientation = LinearLayout.VERTICAL
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.background = rounded("#1C1C1E", 10)
        head.setPadding(dp(10), dp(8), dp(10), dp(8))
        val stepHead = TextView(this)
        stepHead.text = "Pensando..."
        stepHead.textSize = 16f
        stepHead.setTextColor(Color.WHITE)
        head.addView(stepHead, LinearLayout.LayoutParams(0, WRAP, 1f))
        val headIco = Ico(this, "back", Color.GRAY)
        headIco.rotation = 90f
        head.addView(headIco, LinearLayout.LayoutParams(dp(14), dp(14)))
        val stepBody = TextView(this)
        stepBody.textSize = 14f
        stepBody.setTextColor(Color.parseColor("#9A9A9F"))
        stepBody.setPadding(dp(12), dp(6), dp(12), dp(4))
        stepBody.visibility = View.VISIBLE
        head.setOnClickListener {
            val open = stepBody.visibility == View.VISIBLE
            stepBody.visibility = if (open) View.GONE else View.VISIBLE
            headIco.rotation = if (open) -90f else 90f
        }
        stepsBox.addView(head)
        stepsBox.addView(stepBody)
        (bot.parent as? LinearLayout)?.addView(stepsBox, 0)

        val lastUser = snapshot.last().second
        val t0 = System.currentTimeMillis()
        logStep(stepBody, "Li sua pergunta: ${lastUser.length} letras")
        logStep(stepBody, "Histórico: ${snapshot.size - 1} mensagens antes desta")
        logStep(stepBody, if (Calc.tryCalc(lastUser) != null)
            "Conta reconhecida: calculando no app, sem o modelo"
        else
            "Gerando a resposta com o modelo, letra por letra")

        Thread {
            var ok = true
            val reply = try {
                val calcNow = Calc.tryCalc(lastUser)
                val webQ = Wiki.queryFrom(lastUser)
                if (calcNow != null) calcNow
                else if (webQ != null) Wiki.answer(webQ)
                else if (prefs.getBoolean("srv_on", false))
                    Server.chat(prefs.getString("srv_url", "") ?: "", prefs.getString("srv_key", "") ?: "", snapshot)
                else ClaudioEngine.chat(snapshot)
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
                    typeOut(bot, reply)
                    (bot.parent as? LinearLayout)?.findViewWithTag<View>("acts")?.visibility = View.VISIBLE
                }
                logStep(stepBody, "Pronto: ${reply.length} letras em ${System.currentTimeMillis() - t0} ms")
                stepBody.visibility = View.GONE
                headIco.rotation = -90f
                val segs = (System.currentTimeMillis() - t0) / 1000.0
                stepHead.text = "Pensou por " + String.format(java.util.Locale.US, "%.1f", segs) + " s"
                busy = false
                scrollDown()
                keepKeyboard()
            }
        }.start()
        keepKeyboard()
    }

    private fun regenerate(idx: Int) {
        if (busy) { flash("Aguarde a resposta"); return }
        if (idx != current.msgs.size - 1 || current.msgs[idx].first != "assistant" || current.msgs.size < 2) {
            flash("Só dá para reiniciar a última resposta")
            return
        }
        if (!Extras.canSend(this)) { flash("Limite de ${Extras.LIMIT} mensagens por dia. Volta amanhã."); return }
        Extras.countSend(this)
        current.msgs.removeAt(idx)
        current.updated = System.currentTimeMillis()
        ChatStore.save(this, chats)
        render()
        generate(current)
    }

    private fun speak(t: String) {
        if (t == "...") { flash("Aguarde a resposta"); return }
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "claudio")
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty() && pendingImage == null) return
        if (busy) { flash("Aguarde a resposta"); return }
        val img = pendingImage
        if (img != null) {
            pendingImage = null
            refreshPreview()
            sendImageTest(img, text)
            return
        }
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
        val isClarify = Regex("(mais )?como assim|explica|não entendi|nao entendi|o que (isso )?quer dizer|não ficou claro", RegexOption.IGNORE_CASE).containsMatchIn(text)
        val prevA = if (chat.msgs.size >= 2 && chat.msgs[chat.msgs.size - 2].first == "assistant") chat.msgs[chat.msgs.size - 2].second else null
        val mem = if (isClarify && prevA != null) "Vou repetir mais devagar: " + prevA else Extras.memoryReply(this, text)
        if (mem != null) {
            val idx = chat.msgs.size
            chat.msgs.add("assistant" to mem)
            chat.updated = System.currentTimeMillis()
            ChatStore.save(this, chats)
            addBubble(mem, false, idx)
            keepKeyboard()
            return
        }
        generate(chat)
    }

    // ------------------------------------------------------------ configuracoes (dentro do painel de conversas)

    private fun dayGreeting(): String {
        val d = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
        val dia = when (d) {
            2 -> "Boa segunda-feira"
            3 -> "Boa terça-feira"
            4 -> "Boa quarta-feira"
            5 -> "Boa quinta-feira"
            6 -> "Boa sexta-feira"
            7 -> "Feliz sábado"
            else -> "Feliz domingo"
        }
        return "$dia! Sou o CLAUDIO. Como posso ajudar?"
    }

    private fun showWelcome() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(label("Bem-vindo ao CLAUDIO", 20f, Color.WHITE).also { it.setTypeface(Typeface.DEFAULT_BOLD) })
        box.addView(label("Sou uma IA feita do zero. Posso conversar, fazer contas simples e aprender com as suas correções.", 15f, Color.LTGRAY))
        box.addView(label("O CLAUDIO é uma IA e pode cometer erros. Use o 👍 e o 👎 para me ensinar.", 13f, Color.GRAY))
        box.addView(button("Começar") {
            prefs.edit().putBoolean("boas_vindas", true).apply()
            closeSheet()
        })
        showSheet("Boas-vindas", box)
    }

    private fun showServerSheet() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val url = EditText(this)
        url.setText(prefs.getString("srv_url", "http://87.106.100.187:8282/v1/chat"))
        url.setTextColor(Color.WHITE)
        url.setPadding(dp(14), dp(12), dp(14), dp(12))
        url.background = rounded("#2C2C2E", 14)
        val key = EditText(this)
        key.setText(prefs.getString("srv_key", ""))
        key.hint = "chave de API do servidor"
        key.setHintTextColor(Color.GRAY)
        key.setTextColor(Color.WHITE)
        key.setPadding(dp(14), dp(12), dp(14), dp(12))
        key.background = rounded("#2C2C2E", 14)
        box.addView(label("Endereço", 13f, Color.LTGRAY))
        box.addView(url, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(label("Chave", 13f, Color.LTGRAY))
        box.addView(key, LinearLayout.LayoutParams(MATCH, WRAP))
        val on = prefs.getBoolean("srv_on", false)
        box.addView(iconRow("bolt", if (on) "Responder pelo servidor: ligado" else "Responder pelo servidor: desligado") {
            prefs.edit().putBoolean("srv_on", !on).apply()
            openSettings()
        })
        box.addView(button("Salvar") {
            prefs.edit()
                .putString("srv_url", url.text.toString().trim())
                .putString("srv_key", key.text.toString().trim())
                .apply()
            hideKeyboard()
            flash("Salvo.")
            openSettings()
        })
        showSheet("Servidor de respostas", box) { openSettings() }
    }

    private fun modelName(): String =
        if (prefs.getString("modelo", "rapido") == "rapido") "CLAUDIO rápido" else "Especialista"

    private fun showModelSheet() {
        val cur = prefs.getString("modelo", "rapido")
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(iconRow("bolt", if (cur == "rapido") "Rápido (CLAUDIO), em uso" else "Rápido (CLAUDIO)") {
            prefs.edit().putString("modelo", "rapido").apply()
            modelChipLabel.text = modelName()
            closeSheet()
        })
        box.addView(iconRow("brain", "Especialista, em breve", "#2C2C2E", Color.GRAY) {
            flash("Ainda não existe: precisa de outro modelo treinado.")
        })
        showSheet("Modelo", box)
    }

    private fun section(t: String): TextView =
        label(t, 13f, Color.LTGRAY).also { it.setPadding(dp(4), dp(14), 0, dp(4)) }

    private fun openSettings() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL

        box.addView(section("Modelo"))
        box.addView(iconRow("bolt", "Modelo: " + modelName()) { showModelSheet() })
        box.addView(iconRow("bolt", if (prefs.getBoolean("srv_on", false)) "Servidor de respostas: ligado" else "Servidor de respostas: desligado") { showServerSheet() })

        box.addView(section("Treino e memória"))
        val (up, down) = Extras.feedbackCounts(this)
        box.addView(label("Mensagens hoje: ${Extras.usageToday(this)} de ${Extras.LIMIT}", 14f, Color.WHITE))
        box.addView(label("Avaliações: $up curtidas, $down não curtidas", 14f, Color.WHITE))
        box.addView(label("Exemplos que você ensinou: ${Extras.teachCount(this)}", 14f, Color.WHITE))
        box.addView(iconRow("plus", "Ensinar o CLAUDIO") { showTeach() })
        box.addView(iconRow("brain", "Memória (${Extras.memoryList(this).size} coisas guardadas)") { showMemory() })
        box.addView(iconRow("copy", "Copiar dados de treino") {
            val t = Extras.teachText(this)
            if (t.isEmpty()) flash("Ainda não tem nada ensinado") else copyToClip(t)
        })

        box.addView(section("Servidor de API"))
        val keyView = label(apiKey(), 13f, Color.WHITE)
        keyView.typeface = Typeface.MONOSPACE
        keyView.setTextIsSelectable(true)
        box.addView(keyView)
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.addView(button("Copiar chave") { copyToClip(keyView.text.toString()) },
            LinearLayout.LayoutParams(0, WRAP, 1f).also { it.marginEnd = dp(6) })
        row.addView(button("Gerar nova") {
            val k = newKey()
            prefs.edit().putString("api_key", k).apply()
            keyView.text = k
            flash("Chave nova gerada. A antiga deixou de valer.")
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        box.addView(row)

        val urls = label("", 13f, Color.WHITE)
        urls.setTextIsSelectable(true)
        lateinit var toggle: TextView
        fun refresh() {
            toggle.text = if (ApiServer.running) "Ligado - toque para desligar" else "Desligado - toque para ligar"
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

        box.addView(section("Sobre"))
        box.addView(label("Modelo base: Qwen2.5-0.5B-Instruct, © Qwen (Alibaba Cloud). Licença Apache 2.0.", 12f, Color.GRAY))
        box.addView(label("O treino e o app do CLAUDIO são de lucaomemo02-bit.", 12f, Color.GRAY))

        showSheet("Configurações", box, light = true) { openChats() }
    }

    private fun showTeach() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(button("Enviar para o treino") { confirmSendToTrain() })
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
        val pend = Extras.pendingText(this)
        if (pend.isBlank()) { flash("Nada novo para enviar"); return }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(label("Vou abrir o GitHub com os exemplos novos já escritos. Você só toca em Commit changes.", 14f, Color.WHITE))
        box.addView(button("Abrir o GitHub") {
            closeSheet()
            sendToTrain()
        })
        box.addView(button("Cancelar") { showTeach() })
        showSheet("Treinar?", box) { showTeach() }
    }

    private fun sendToTrain() {
        val full = Extras.pendingText(this)
        if (full.isBlank()) { flash("Nada novo para enviar"); return }
        val limit = 3000
        var sent = full
        var rest = ""
        if (full.length > limit) {
            val cut = full.lastIndexOf("\n\n", limit)
            val end = if (cut > 0) cut else limit
            sent = full.substring(0, end)
            rest = full.substring(end)
        }
        val name = "data/app_" + System.currentTimeMillis() + ".txt"
        val url = "https://github.com/lucaomemo02-bit/Claudio/new/main" +
            "?filename=" + URLEncoder.encode(name, "UTF-8") +
            "&value=" + URLEncoder.encode(sent, "UTF-8") +
            "&message=" + URLEncoder.encode("[treinar] exemplos do app", "UTF-8")
        Extras.setPending(this, rest)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            flash(if (rest.isEmpty()) "Abra o GitHub e toque em Commit changes" else "Commit desta parte; depois envie o resto")
        } catch (e: Exception) {
            flash("Não consegui abrir o navegador")
        }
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
