package com.mano.camerapro

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.PointF
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.Executors

class EnhanceActivity : AppCompatActivity() {
    private class Snap(val base: Bitmap, val preview: Bitmap, val alpha: Boolean)

    private val bg = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var base: Bitmap
    private lateinit var preview: Bitmap
    private lateinit var orig: Bitmap
    private var hasAlpha = false
    private val undo = ArrayList<Snap>()
    private var pending: ((Bitmap) -> Bitmap?)? = null
    private var gen = 0
    private var tapMode: ((PointF) -> Unit)? = null
    private lateinit var img: ImageView
    private lateinit var busy: ProgressBar
    private lateinit var panel: FrameLayout
    private lateinit var applyRow: LinearLayout
    private val tabViews = ArrayList<LinearLayout>()
    private var currentTab = 0
    private val tabs = listOf("✨" to "جاهز", "🎨" to "فلتر", "🪄" to "تحسين", "🎚" to "ضبط", "🌫" to "طمس", "🔤" to "نص", "🖼" to "إطار", "✂" to "قص", "🧩" to "خلفية")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        val loaded = uri?.let { Media.loadPixels(this, it, Media.editPixelBudget()) }
        if (loaded == null) { Toast.makeText(this, "⚠", Toast.LENGTH_LONG).show(); finish(); return }
        base = loaded; preview = Ops.scaleDown(base, 1080); orig = preview

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(C.BG); setPadding(0, dp(30), 0, 0)
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(6), dp(10), dp(6)) }
        top.addView(iconChip("←") { finish() })
        top.addView(View(this), lp(0, 1, 1f))
        val eye = iconChip("👁") {}
        eye.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> img.setImageBitmap(orig)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> refresh()
            }
            true
        }
        top.addView(eye)
        top.addView(View(this), lp(dp(8), 1))
        top.addView(iconChip("↩") { doUndo() })
        top.addView(View(this), lp(dp(8), 1))
        top.addView(gradButton("💾") { save() }.apply { textSize = 18f })
        root.addView(top)

        val frame = FrameLayout(this)
        img = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageBitmap(preview); setBackgroundColor(Color.parseColor("#1A1740")) }
        img.setOnTouchListener { _, e ->
            val tm = tapMode
            if (tm != null) {
                if (e.action == MotionEvent.ACTION_UP) {
                    val inv = Matrix(); img.imageMatrix.invert(inv)
                    val pt = floatArrayOf(e.x, e.y); inv.mapPoints(pt)
                    val fx = pt[0] / preview.width; val fy = pt[1] / preview.height
                    if (fx in 0f..1f && fy in 0f..1f) tm(PointF(fx, fy))
                }
            } else when (e.action) {
                MotionEvent.ACTION_DOWN -> img.setImageBitmap(preview)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> refresh()
            }
            true
        }
        frame.addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
        busy = ProgressBar(this).apply { visibility = View.GONE; indeterminateTintList = android.content.res.ColorStateList.valueOf(C.CYAN) }
        frame.addView(busy, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
        root.addView(frame, lp(MATCH, 0, 1f))

        applyRow = LinearLayout(this).apply { visibility = View.GONE; setPadding(dp(14), dp(6), dp(14), dp(6)); gravity = Gravity.CENTER }
        applyRow.addView(ghostButton("✕") { clearPending() }, lp(0, WRAP, 1f))
        applyRow.addView(View(this), lp(dp(10), 1))
        applyRow.addView(gradButton("✓") { bake() }, lp(0, WRAP, 1f))
        root.addView(applyRow)

        val tabRow = LinearLayout(this).apply { setPadding(dp(8), dp(6), dp(8), dp(2)) }
        tabs.forEachIndexed { i, t -> val v = tile(t.first, t.second, i == 0) { selectTab(i) }; tabViews.add(v); tabRow.addView(v) }
        root.addView(hscroll(tabRow))
        panel = FrameLayout(this).apply { background = rect(C.PANEL, 22); setPadding(dp(8), dp(10), dp(8), dp(12)) }
        root.addView(panel, lp(MATCH, WRAP).apply { setMargins(dp(8), dp(4), dp(8), dp(10)) })
        setContentView(root)
        selectTab(0)
        val mp = base.width.toLong() * base.height / 1_000_000.0
        Toast.makeText(this, String.format("%dx%d (%.1f MP)", base.width, base.height, mp), Toast.LENGTH_SHORT).show()
    }

    private fun selectTab(i: Int) {
        if (hasAlpha && i != 8) { Toast.makeText(this, "🧩 ↩", Toast.LENGTH_SHORT).show(); return }
        currentTab = i
        tabViews.forEachIndexed { k, v ->
            val sel = k == i
            v.background = if (sel) grad(C.PURPLE, C.BLUE, 16) else rect(C.PANEL2, 16)
            (v.getChildAt(1) as? TextView)?.setTextColor(if (sel) Color.WHITE else C.MUTED)
        }
        tapMode = null
        pending = null; applyRow.visibility = View.GONE; refresh()
        panel.removeAllViews()
        panel.addView(when (i) { 0 -> presetsPanel(); 1 -> filtersPanel(); 2 -> enhancePanel(); 3 -> adjustPanel(); 4 -> effectsPanel(); 5 -> textPanel(); 6 -> framePanel(); 7 -> cropPanel(); else -> bgPanel() })
    }

    private fun clearPending() { pending = null; applyRow.visibility = View.GONE; refresh() }

    // ---------- pipeline ----------
    private fun setPending(op: ((Bitmap) -> Bitmap?)?) {
        pending = op
        applyRow.visibility = if (op == null) View.GONE else View.VISIBLE
        refresh()
    }

    private fun refresh() {
        val op = pending
        if (op == null) { img.setImageBitmap(preview); busy.visibility = View.GONE; return }
        val g = ++gen
        busy.visibility = View.VISIBLE
        val src = preview
        bg.execute {
            val out = try { op(src) } catch (e: Throwable) { null }
            ui.post {
                if (g == gen) {
                    busy.visibility = View.GONE
                    if (out != null) img.setImageBitmap(out) else { pending = null; applyRow.visibility = View.GONE; img.setImageBitmap(preview); Toast.makeText(this, "😕", Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }

    private fun push() { undo.add(Snap(base, preview, hasAlpha)); if (undo.size > 3) undo.removeAt(0) }

    private fun bake() {
        val op = pending ?: return
        gen++
        busy.visibility = View.VISIBLE
        val b0 = base
        val alphaOp = currentTab == 8
        bg.execute {
            try {
                val nb = op(b0)
                if (nb == null) { ui.post { busy.visibility = View.GONE }; return@execute }
                val np = Ops.scaleDown(nb, 1080)
                ui.post {
                    push()
                    base = nb; preview = np; pending = null
                    if (alphaOp) hasAlpha = true
                    applyRow.visibility = View.GONE; busy.visibility = View.GONE
                    img.setImageBitmap(preview)
                    selectTab(currentTab)
                }
            } catch (e: Throwable) {
                ui.post { busy.visibility = View.GONE; Toast.makeText(this, "⚠ RAM", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun doUndo() {
        if (undo.isEmpty()) { Toast.makeText(this, "↩ 0", Toast.LENGTH_SHORT).show(); return }
        val s = undo.removeAt(undo.size - 1)
        base = s.base; preview = s.preview; hasAlpha = s.alpha; pending = null; applyRow.visibility = View.GONE
        img.setImageBitmap(preview)
        selectTab(currentTab)
    }

    private fun immediate(op: (Bitmap) -> Bitmap) {
        busy.visibility = View.VISIBLE
        val b0 = base
        bg.execute {
            try {
                val nb = op(b0); val np = Ops.scaleDown(nb, 1080)
                ui.post { push(); base = nb; preview = np; busy.visibility = View.GONE; img.setImageBitmap(preview) }
            } catch (e: Throwable) { ui.post { busy.visibility = View.GONE; Toast.makeText(this, "⚠ RAM", Toast.LENGTH_LONG).show() } }
        }
    }

    // ---------- helpers ----------
    private fun col() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }

    /** Row of tiles; returns the scroller. onPick(index). */
    private fun tileRow(items: List<Pair<String, String>>, onPick: (Int) -> Unit): HorizontalScrollView {
        val row = LinearLayout(this)
        var sel = -1
        fun build() {
            row.removeAllViews()
            items.forEachIndexed { i, it -> row.addView(tile(it.first, it.second, i == sel) { sel = i; build(); onPick(i) }) }
        }
        build()
        return hscroll(row)
    }

    private fun valueLabel(t: String) = label(t, 13f, C.CYAN, true).oneLine().apply { setPadding(dp(6), dp(8), 0, 0) }

    // ---------- panels ----------
    private fun thumbCell(icon: String, word: String, bmpMaker: () -> Bitmap?, onClick: () -> Unit): View {
        val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(3), 0, dp(3), 0) }
        val f = FrameLayout(this)
        val iv = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rect(C.PANEL2, 12); clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND }
        f.addView(iv, FrameLayout.LayoutParams(dp(68), dp(68)))
        if (icon.isNotEmpty()) f.addView(label(icon, 14f).apply { setShadowLayer(6f, 0f, 0f, Color.BLACK) }, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.START).apply { setMargins(dp(4), dp(2), 0, 0) })
        cell.addView(f, lp(dp(68), dp(68)))
        if (word.isNotEmpty()) cell.addView(label(word, 10f, C.MUTED).oneLine().apply { gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0) }, lp(dp(68), WRAP))
        cell.setOnClickListener { onClick() }
        bg.execute { val t = try { bmpMaker() } catch (e: Throwable) { null }; if (t != null) ui.post { iv.setImageBitmap(t) } }
        return cell
    }

    private fun presetsPanel(): View {
        val c = col()
        var strength = 100
        var selected: Preset? = null
        val l = valueLabel("💪 100")
        val sl = slider(100, 100) { p, user -> strength = p; l.text = "💪 $p"; if (user) selected?.let { pr -> setPending { b -> Ops.mix(b, pr.apply(b), strength / 100f) } } }
        val row = LinearLayout(this)
        val thumbSrc = Ops.scaleDown(preview, 120)
        Preset.all.forEach { pr ->
            row.addView(thumbCell(pr.icon, pr.word, { pr.apply(thumbSrc) }) {
                selected = pr; strength = 100; sl.progress = 100; l.text = "💪 100"
                setPending { b -> pr.apply(b) }
            })
        }
        c.addView(hscroll(row)); c.addView(l); c.addView(sl)
        return c
    }

    private fun filtersPanel(): View {
        val c = col()
        val gIcons = listOf("🎬", "🧑", "💼", "🌿", "📼", "🌙", "⚫", "🌡")
        val gWords = listOf("سينما", "بورتريه", "برو", "طبيعة", "قديم", "ليل", "أ/أس", "دافئ")
        var group = 0
        var strength = 100
        var selected: FilterDef? = null
        val thumbRow = LinearLayout(this)
        val l = valueLabel("💪 100")
        val sl = slider(100, 100) { p, user -> strength = p; l.text = "💪 $p"; if (user) selected?.let { f -> setPending { b -> Filters.apply(b, f, strength) } } }
        val thumbSrc = Ops.scaleDown(preview, 120)
        fun fill() {
            thumbRow.removeAllViews()
            Filters.all.filter { it.group == Filters.groups[group] }.forEachIndexed { n, f ->
                thumbRow.addView(thumbCell("", "${n + 1}", { Filters.apply(thumbSrc, f, 100) }) {
                    selected = f; strength = 100; sl.progress = 100; l.text = "💪 100"
                    setPending { b -> Filters.apply(b, f, strength) }
                })
            }
        }
        c.addView(tileRow(gIcons.zip(gWords)) { group = it; fill() })
        c.addView(View(this), lp(1, dp(8)))
        c.addView(hscroll(thumbRow)); c.addView(l); c.addView(sl)
        fill()
        return c
    }

    private fun enhancePanel(): View {
        val c = col()
        data class T(val op: (Bitmap, Float) -> Bitmap?)
        val tools = listOf(
            T { b, a -> Ops.autoEnhance(b, a) }, T { b, a -> Ops.sharpen(b, a) }, T { b, a -> Ops.denoise(b, a) },
            T { b, a -> Ops.faceEnhance(b, a) }, T { b, a -> Ops.skinSmooth(b, a) }, T { b, a -> Ops.hdr(b, a) },
            T { b, a -> Ops.lightCorrection(b, a) }, T { b, a -> Ops.shadowRecovery(b, a) }, T { b, a -> Ops.highlightRecovery(b, a) }
        )
        var cur = -1; var amount = 60
        val l = valueLabel("💪 60")
        val sl = slider(100, 60) { p, user -> amount = p; l.text = "💪 $p"; if (user && cur >= 0) setPending { b -> tools[cur].op(b, amount / 100f) } }
        val items = listOf("🪄" to "تلقائي", "🔺" to "حدة", "🧹" to "نقاء", "😊" to "وجه", "🧴" to "بشرة", "🌗" to "HDR", "💡" to "إضاءة", "🌑" to "ظل", "🔆" to "لمعان", "🔍" to "2x")
        c.addView(tileRow(items) { i ->
            if (i == 9) { Toast.makeText(this, "🔍 2x", Toast.LENGTH_SHORT).show(); immediate { b -> Ops.upscale2x(b, Media.editPixelBudget()) } }
            else { cur = i; setPending { b -> tools[i].op(b, amount / 100f) } }
        })
        c.addView(l); c.addView(sl)
        return c
    }

    private fun adjustPanel(): View {
        val c = col()
        val v = IntArray(11)
        val items = listOf("☀" to "سطوع", "◐" to "تباين", "🎨" to "ألوان", "🌡" to "حرارة", "💧" to "صبغة", "🌁" to "بهتان", "◎" to "حواف", "▒" to "حبيبات", "🌑" to "ظل", "🔆" to "لمعان", "🔺" to "حدة")
        val mins = intArrayOf(-100, -100, -100, -100, -100, 0, 0, 0, 0, 0, 0)
        var cur = 0
        var syncing = false
        val l = valueLabel("${items[0].first} 0")
        val sl = slider(200, 100) { p, user ->
            if (!syncing) v[cur] = if (mins[cur] < 0) p - 100 else p
            l.text = "${items[cur].first} ${v[cur]}"
            if (user) setPending { b -> Ops.adjustAll(b, v.copyOf()) }
        }
        fun sync() { syncing = true; sl.max = if (mins[cur] < 0) 200 else 100; sl.progress = if (mins[cur] < 0) v[cur] + 100 else v[cur]; l.text = "${items[cur].first} ${v[cur]}"; syncing = false }
        c.addView(tileRow(items) { cur = it; sync() })
        c.addView(l); c.addView(sl)
        return c
    }

    private fun effectsPanel(): View {
        val c = col()
        val ops = listOf<(Bitmap, Float) -> Bitmap>({ b, a -> Ops.blurFull(b, a) }, { b, a -> Ops.radialBlur(b, a) }, { b, a -> Ops.tiltBlur(b, a) }, { b, a -> Ops.mosaic(b, a) })
        var cur = -1; var amount = 50
        val l = valueLabel("💪 50")
        val sl = slider(100, 50) { p, user -> amount = p; l.text = "💪 $p"; if (user && cur >= 0) setPending { b -> ops[cur](b, amount / 100f) } }
        c.addView(tileRow(listOf("🌫" to "طمس", "⭕" to "دائري", "═" to "مائل", "▦" to "بكسل")) { cur = it; setPending { b -> ops[it](b, amount / 100f) } })
        c.addView(l); c.addView(sl)
        return c
    }

    private fun textPanel(): View {
        val c = col()
        var txt = ""; var size = 40; var x = 50; var y = 85; var color = Color.WHITE
        fun upd() { if (txt.isBlank()) setPending(null) else { val t = txt; val s = size; val xx = x; val yy = y; val co = color; setPending { b -> Ops.text(b, t, s, xx, yy, co) } } }
        val et = EditText(this).apply {
            hint = "Aa"; setHintTextColor(C.MUTED); setTextColor(C.TEXT); maxLines = 2; textSize = 16f
            background = rect(C.PANEL2, 14); setPadding(dp(12), dp(8), dp(12), dp(8)); layoutDirection = View.LAYOUT_DIRECTION_RTL
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { txt = s?.toString() ?: ""; upd() }
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            })
        }
        c.addView(et, lp(MATCH, WRAP))
        fun row(icon: String, max: Int, init: Int, set: (Int) -> Unit) {
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            r.addView(label(icon, 16f), lp(dp(30), WRAP))
            r.addView(slider(max, init) { p, u -> set(p); if (u) upd() }, lp(0, WRAP, 1f))
            c.addView(r)
        }
        row("🔠", 100, size) { size = it }
        row("↔", 100, x) { x = it }
        row("↕", 100, y) { y = it }
        val dots = LinearLayout(this).apply { setPadding(0, dp(6), 0, 0) }
        listOf("#FFFFFF", "#000000", "#8B5CF6", "#22D3EE", "#FACC15", "#EF4444", "#22C55E").forEach { hex ->
            dots.addView(View(this).apply { background = rect(Color.parseColor(hex), 16, Color.WHITE, 1); setOnClickListener { color = Color.parseColor(hex); upd() } },
                lp(dp(32), dp(32)).apply { marginEnd = dp(8) })
        }
        c.addView(hscroll(dots))
        return c
    }

    private fun framePanel(): View {
        val c = col()
        var cur = -1; var t = 30
        val l = valueLabel("▭ 30")
        val sl = slider(100, 30) { p, u -> t = p; l.text = "▭ $p"; if (u && cur >= 0) setPending { b -> Ops.frame(b, cur, t) } }
        c.addView(tileRow(listOf("⬜" to "أبيض", "⬛" to "أسود", "📸" to "بولا", "🌈" to "تدرج", "🎞" to "فيلم", "💠" to "نيون")) { cur = it; setPending { b -> Ops.frame(b, it, t) } })
        c.addView(l); c.addView(sl)
        return c
    }

    private fun cropPanel(): View {
        val c = col()
        val ratios = listOf("1:1" to (1 to 1), "4:3" to (4 to 3), "3:2" to (3 to 2), "16:9" to (16 to 9), "5:4" to (5 to 4), "9:16" to (9 to 16))
        c.addView(tileRow(ratios.map { "▢" to it.first }) { i -> val r = ratios[i].second; setPending { b -> Ops.cropRatio(b, r.first, r.second) } })
        c.addView(View(this), lp(1, dp(8)))
        val row = LinearLayout(this)
        listOf<Triple<String, String, () -> Unit>>(
            Triple("⟲", "يسار") { immediate { Ops.rotate(it, -90f) } }, Triple("⟳", "يمين") { immediate { Ops.rotate(it, 90f) } },
            Triple("⇋", "أفقي") { immediate { Ops.flip(it, true) } }, Triple("⇅", "رأسي") { immediate { Ops.flip(it, false) } }
        ).forEach { (i, w, a) -> row.addView(tile(i, w) { a() }) }
        c.addView(hscroll(row))
        return c
    }

    private fun bgPanel(): View {
        val c = col()
        val seeds = ArrayList<PointF>()
        var tol = 40
        val l = valueLabel("👆 🎚 40")
        fun upd() { if (seeds.isEmpty()) setPending(null) else { val s = ArrayList(seeds); val t = tol; setPending { b -> Ops.removeBg(b, s, t) } } }
        tapMode = { p -> seeds.add(p); upd() }
        val sl = slider(120, 40) { p, u -> tol = p; l.text = "👆 🎚 $p"; if (u) upd() }
        val row = LinearLayout(this)
        row.addView(tile("🗑", "مسح") { seeds.clear(); upd() })
        c.addView(l); c.addView(sl); c.addView(hscroll(row))
        return c
    }

    // ---------- save ----------
    private fun save() {
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 7); return
        }
        busy.visibility = View.VISIBLE
        val b = base; val png = hasAlpha
        bg.execute {
            val u = Media.save(this, b, png)
            ui.post {
                busy.visibility = View.GONE
                Toast.makeText(this, if (u == null) "⚠" else "✓ ${b.width}x${b.height}" + (if (png) " PNG" else ""), Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) save()
    }
}
