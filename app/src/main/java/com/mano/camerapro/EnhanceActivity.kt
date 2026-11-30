package com.mano.camerapro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.Executors

class EnhanceActivity : AppCompatActivity() {
    private val bg = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var base: Bitmap      // working-size image (<= 3072 px)
    private lateinit var preview: Bitmap   // <= 1080 px
    private val undo = ArrayList<Pair<Bitmap, Bitmap>>()
    private var pending: ((Bitmap) -> Bitmap?)? = null
    private var gen = 0
    private lateinit var img: ImageView
    private lateinit var busy: ProgressBar
    private lateinit var panel: FrameLayout
    private lateinit var applyRow: LinearLayout
    private var tabViews = ArrayList<TextView>()
    private var lastSaved: android.net.Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        val loaded = uri?.let { Media.load(this, it, 3072) }
        if (loaded == null) { Toast.makeText(this, "ما قدرتش أفتح الصورة", Toast.LENGTH_LONG).show(); finish(); return }
        base = loaded; preview = Ops.scaleDown(base, 1080)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(C.BG)
            setPadding(0, dp(30), 0, 0)
        }
        // top bar
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(6), dp(12), dp(6)) }
        top.addView(ghostButton("←") { finish() })
        top.addView(label("PHOTO ENHANCER", 15f, C.TEXT, true).apply { gravity = Gravity.CENTER }, lp(0, WRAP, 1f))
        top.addView(ghostButton("↩") { doUndo() }.apply { setPadding(dp(14), dp(11), dp(14), dp(11)) })
        top.addView(View(this), lp(dp(8), 1))
        top.addView(gradButton("حفظ") { save(false) })
        root.addView(top)

        // image
        val frame = FrameLayout(this)
        img = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageBitmap(preview) }
        img.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { img.setImageBitmap(preview); true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { refresh(); true }
                else -> true
            }
        }
        frame.addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
        busy = ProgressBar(this).apply { visibility = View.GONE; indeterminateTintList = android.content.res.ColorStateList.valueOf(C.CYAN) }
        frame.addView(busy, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
        frame.addView(label("اضغط مطولاً على الصورة للمقارنة بالقبل", 11f, C.MUTED).apply { setPadding(dp(10), dp(4), dp(10), dp(4)) },
            FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        root.addView(frame, lp(MATCH, 0, 1f))

        // apply row
        applyRow = LinearLayout(this).apply { visibility = View.GONE; setPadding(dp(14), dp(6), dp(14), dp(6)); gravity = Gravity.CENTER }
        applyRow.addView(ghostButton("إلغاء") { pending = null; applyRow.visibility = View.GONE; refresh() }, lp(0, WRAP, 1f))
        applyRow.addView(View(this), lp(dp(10), 1))
        applyRow.addView(gradButton("تطبيق") { bake() }, lp(0, WRAP, 1f))
        root.addView(applyRow)

        // tabs + panel
        val tabs = LinearLayout(this).apply { setPadding(dp(8), dp(8), dp(8), dp(4)); gravity = Gravity.CENTER }
        val names = listOf("🎨 فلاتر", "✨ تحسين", "🎚 تعديل", "✂ قص")
        names.forEachIndexed { i, n ->
            val t = chip(n, i == 0) { selectTab(i) }
            tabViews.add(t)
            tabs.addView(t, lp(0, WRAP, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        }
        root.addView(tabs)
        panel = FrameLayout(this).apply { background = rect(C.PANEL, 24); setPadding(dp(8), dp(10), dp(8), dp(12)) }
        root.addView(panel, lp(MATCH, WRAP).apply { setMargins(dp(8), dp(4), dp(8), dp(10)) })
        setContentView(root)
        selectTab(0)
    }

    private fun selectTab(i: Int) {
        tabViews.forEachIndexed { k, t ->
            val sel = k == i
            t.setTextColor(if (sel) Color.WHITE else C.MUTED)
            t.background = if (sel) grad(C.PURPLE, C.BLUE, 20) else rect(C.PANEL2, 20)
        }
        pending = null; applyRow.visibility = View.GONE; refresh()
        panel.removeAllViews()
        panel.addView(when (i) { 0 -> filtersPanel(); 1 -> enhancePanel(); 2 -> adjustPanel(); else -> cropPanel() })
    }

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
                    if (out != null) img.setImageBitmap(out) else {
                        Toast.makeText(this, "ما لقيتش وجوه في الصورة", Toast.LENGTH_SHORT).show()
                        pending = null; applyRow.visibility = View.GONE; img.setImageBitmap(preview)
                    }
                }
            }
        }
    }

    private fun bake() {
        val op = pending ?: return
        gen++
        busy.visibility = View.VISIBLE
        val b0 = base; val p0 = preview
        bg.execute {
            try {
                val nb = op(b0)
                if (nb == null) { ui.post { busy.visibility = View.GONE }; return@execute }
                val np = Ops.scaleDown(nb, 1080)
                ui.post {
                    undo.add(Pair(b0, p0)); if (undo.size > 6) undo.removeAt(0)
                    base = nb; preview = np; pending = null
                    applyRow.visibility = View.GONE; busy.visibility = View.GONE
                    img.setImageBitmap(preview)
                    selectTab(currentTab)
                }
            } catch (e: Throwable) {
                ui.post { busy.visibility = View.GONE; Toast.makeText(this, "الصورة كبيرة على الذاكرة، جرب أداة تانية", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private var currentTab = 0
    private fun doUndo() {
        if (undo.isEmpty()) { Toast.makeText(this, "مفيش حاجة للتراجع عنها", Toast.LENGTH_SHORT).show(); return }
        val (b, p) = undo.removeAt(undo.size - 1)
        base = b; preview = p; pending = null; applyRow.visibility = View.GONE
        img.setImageBitmap(preview)
    }

    private fun immediate(op: (Bitmap) -> Bitmap) {
        busy.visibility = View.VISIBLE
        val b0 = base; val p0 = preview
        bg.execute {
            try {
                val nb = op(b0)
                val np = Ops.scaleDown(nb, 1080)
                ui.post {
                    undo.add(Pair(b0, p0)); if (undo.size > 6) undo.removeAt(0)
                    base = nb; preview = np; busy.visibility = View.GONE; img.setImageBitmap(preview)
                }
            } catch (e: Throwable) { ui.post { busy.visibility = View.GONE; Toast.makeText(this, "فشلت العملية (ذاكرة)", Toast.LENGTH_LONG).show() } }
        }
    }

    // ---------- panels ----------
    private fun filtersPanel(): View {
        currentTab = 0
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var group = Filters.groups[0]
        var strength = 100
        var selected: FilterDef? = null
        val thumbRow = LinearLayout(this)
        val thumbScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(thumbRow) }
        val sliderLabel = label("قوة الفلتر: 100%", 12f, C.MUTED)
        val sl = slider(100, 100) { p, user ->
            strength = p; sliderLabel.text = "قوة الفلتر: $p%"
            if (user) selected?.let { f -> setPending { b -> Filters.apply(b, f, strength) } }
        }
        val thumbSrc = Ops.scaleDown(preview, 110)
        fun fill() {
            thumbRow.removeAllViews()
            Filters.all.filter { it.group == group }.forEach { f ->
                val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(4), 0, dp(4), 0) }
                val iv = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rect(C.PANEL2, 12); clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND }
                cell.addView(iv, lp(dp(70), dp(70)))
                cell.addView(label(f.name, 11f, C.MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0) }, lp(dp(74), WRAP))
                cell.setOnClickListener {
                    selected = f; sl.progress = 100; strength = 100; sliderLabel.text = "قوة الفلتر: 100%"
                    setPending { b -> Filters.apply(b, f, strength) }
                }
                thumbRow.addView(cell)
                bg.execute { val t = Filters.apply(thumbSrc, f, 100); ui.post { iv.setImageBitmap(t) } }
            }
        }
        val groupRow = LinearLayout(this)
        val groupScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(groupRow) }
        fun groups() {
            groupRow.removeAllViews()
            Filters.groups.forEach { g ->
                groupRow.addView(chip("$g (${Filters.all.count { it.group == g }})", g == group) { group = g; groups(); fill() },
                    lp(WRAP, WRAP).apply { marginEnd = dp(6) })
            }
        }
        groups(); fill()
        col.addView(groupScroll); col.addView(View(this), lp(1, dp(8))); col.addView(thumbScroll)
        col.addView(sliderLabel.apply { setPadding(dp(6), dp(8), 0, 0) }); col.addView(sl)
        return col
    }

    private fun enhancePanel(): View {
        currentTab = 1
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        data class T(val name: String, val op: (Bitmap, Float) -> Bitmap?)
        val tools = listOf(
            T("تحسين تلقائي") { b, a -> Ops.autoEnhance(b, a) },
            T("حدة") { b, a -> Ops.sharpen(b, a) },
            T("إزالة تشويش") { b, a -> Ops.denoise(b, a) },
            T("تحسين الوجوه") { b, a -> Ops.faceEnhance(b, a) },
            T("تنعيم البشرة") { b, a -> Ops.skinSmooth(b, a) },
            T("HDR") { b, a -> Ops.hdr(b, a) },
            T("تصحيح الإضاءة") { b, a -> Ops.lightCorrection(b, a) },
            T("استعادة الظلال") { b, a -> Ops.shadowRecovery(b, a) },
            T("تقليل السطوع الزايد") { b, a -> Ops.highlightRecovery(b, a) }
        )
        var cur: T? = null
        var amount = 60
        val sliderLabel = label("اختار أداة", 12f, C.MUTED)
        val sl = slider(100, 60) { p, user ->
            amount = p; sliderLabel.text = (cur?.name ?: "") + ": $p%"
            if (user) cur?.let { t -> setPending { b -> t.op(b, amount / 100f) } }
        }
        val row = LinearLayout(this)
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        fun chips() {
            row.removeAllViews()
            tools.forEach { t ->
                row.addView(chip(t.name, cur === t) {
                    cur = t; sliderLabel.text = t.name + ": $amount%"; chips()
                    setPending { b -> t.op(b, amount / 100f) }
                }, lp(WRAP, WRAP).apply { marginEnd = dp(6) })
            }
            row.addView(chip("رفع الدقة 2x", false) {
                Toast.makeText(this, "تكبير 2x بحدة (مش ذكاء اصطناعي)", Toast.LENGTH_SHORT).show()
                immediate { b -> Ops.upscale2x(b) }
            }.also { it.background = grad(C.BLUE, C.CYAN, 20); it.setTextColor(Color.WHITE) })
        }
        chips()
        col.addView(scroll); col.addView(sliderLabel.apply { setPadding(dp(6), dp(10), 0, 0) }); col.addView(sl)
        return col
    }

    private fun adjustPanel(): View {
        currentTab = 2
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val v = intArrayOf(0, 0, 0, 0)
        val names = listOf("السطوع", "التباين", "التشبع", "الحرارة (دافئ/بارد)")
        names.forEachIndexed { i, n ->
            val l = label("$n: 0", 12f, C.MUTED).apply { setPadding(dp(6), dp(4), 0, 0) }
            col.addView(l)
            col.addView(slider(200, 100) { p, user ->
                v[i] = p - 100; l.text = "$n: ${v[i]}"
                if (user) setPending { b -> Ops.adjust(b, v[0], v[1], v[2], v[3]) }
            })
        }
        return col
    }

    private fun cropPanel(): View {
        currentTab = 3
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val ratios = listOf("1:1" to (1 to 1), "4:3" to (4 to 3), "3:2" to (3 to 2), "16:9" to (16 to 9), "5:4" to (5 to 4))
        val row = LinearLayout(this)
        val sc = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        ratios.forEach { (n, r) ->
            row.addView(chip("قص $n", false) { setPending { b -> Ops.cropRatio(b, r.first, r.second) } }, lp(WRAP, WRAP).apply { marginEnd = dp(6) })
        }
        col.addView(sc)
        val row2 = LinearLayout(this).apply { setPadding(0, dp(10), 0, 0) }
        val sc2 = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row2) }
        listOf<Pair<String, () -> Unit>>(
            "⟲ تدوير يسار" to { immediate { Ops.rotate(it, -90f) } },
            "⟳ تدوير يمين" to { immediate { Ops.rotate(it, 90f) } },
            "⇋ قلب أفقي" to { immediate { Ops.flip(it, true) } },
            "⇅ قلب رأسي" to { immediate { Ops.flip(it, false) } }
        ).forEach { (n, a) -> row2.addView(chip(n, false) { a() }, lp(WRAP, WRAP).apply { marginEnd = dp(6) }) }
        col.addView(sc2)
        col.addView(label("القص من المنتصف حسب النسبة. بعد الاختيار اضغط تطبيق.", 11f, C.MUTED).apply { setPadding(dp(6), dp(10), 0, 0) })
        return col
    }

    // ---------- save ----------
    private fun save(retried: Boolean) {
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 7); return
        }
        busy.visibility = View.VISIBLE
        val b = base
        bg.execute {
            val u = Media.save(this, b)
            ui.post {
                busy.visibility = View.GONE
                if (u == null) Toast.makeText(this, "فشل الحفظ", Toast.LENGTH_LONG).show() else {
                    lastSaved = u
                    Toast.makeText(this, "اتحفظت في Pictures/ManoCamera ✓", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) save(true)
    }
}
