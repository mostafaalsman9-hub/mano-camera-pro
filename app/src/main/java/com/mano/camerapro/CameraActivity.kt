package com.mano.camerapro

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Gravity
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.*
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.*
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import kotlin.math.ln
import kotlin.math.exp
import kotlin.math.roundToInt

@OptIn(ExperimentalCamera2Interop::class)
class CameraActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var capture: ImageCapture? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())

    // settings
    private var front = false
    private var ratio43 = true
    private var quality = 0            // 0 max, 1 medium, 2 low
    private var flash = 0              // 0 off 1 auto 2 on
    private var timer = 0              // 0,3,5,10
    private var grid = false
    private var hdr = false

    // manual state
    private var manualExp = false
    private var isoPos = 30; private var shutPos = 50
    private var manualFocus = false; private var focusPos = 0
    private var wb = 0
    private var evIndex = 0

    // characteristics
    private var isoRange: android.util.Range<Int>? = null
    private var expRange: android.util.Range<Long>? = null
    private var minFocus = 0f

    private lateinit var gridView: View
    private lateinit var countdown: TextView
    private lateinit var thumb: ImageView
    private lateinit var proPanel: FrameLayout
    private lateinit var topBtns: LinearLayout
    private lateinit var zoomRow: LinearLayout
    private var lastUri: Uri? = null
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); layoutDirection = View.LAYOUT_DIRECTION_LTR }
        previewView = PreviewView(this).apply { scaleType = PreviewView.ScaleType.FIT_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
        root.addView(previewView, FrameLayout.LayoutParams(MATCH, MATCH))
        gridView = object : View(this) {
            val p = android.graphics.Paint().apply { color = Color.argb(110, 255, 255, 255); strokeWidth = 2f }
            override fun onDraw(c: android.graphics.Canvas) {
                for (i in 1..2) { c.drawLine(width * i / 3f, 0f, width * i / 3f, height.toFloat(), p); c.drawLine(0f, height * i / 3f, width.toFloat(), height * i / 3f, p) }
            }
        }.apply { visibility = View.GONE }
        root.addView(gridView, FrameLayout.LayoutParams(MATCH, MATCH))
        countdown = TextView(this).apply { textSize = 96f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; visibility = View.GONE; setShadowLayer(12f, 0f, 0f, Color.BLACK) }
        root.addView(countdown, FrameLayout.LayoutParams(MATCH, MATCH))

        // top bar
        topBtns = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(dp(8), dp(34), dp(8), dp(6)); setBackgroundColor(Color.argb(150, 7, 6, 15)) }
        root.addView(topBtns, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))
        buildTop()

        // bottom stack
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.argb(190, 7, 6, 15)); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        zoomRow = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4)) }
        bottom.addView(zoomRow)
        proPanel = FrameLayout(this).apply { setPadding(dp(14), dp(2), dp(14), dp(2)) }
        bottom.addView(proPanel)
        bottom.addView(proTabs())
        val shutterRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(24), dp(8), dp(24), dp(22)) }
        thumb = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rect(C.PANEL2, 14); clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            setOnClickListener { lastUri?.let { startActivity(Intent(this@CameraActivity, EnhanceActivity::class.java).setData(it)) } } }
        shutterRow.addView(thumb, lp(dp(54), dp(54)))
        val sb = FrameLayout(this)
        val ring = View(this).apply { background = rect(Color.TRANSPARENT, 40, Color.WHITE, 4) }
        val core = View(this).apply { background = grad(C.PURPLE, C.BLUE, 32) }
        sb.addView(ring, FrameLayout.LayoutParams(dp(78), dp(78), Gravity.CENTER))
        sb.addView(core, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.CENTER))
        sb.setOnClickListener { shoot() }
        shutterRow.addView(sb, lp(0, dp(80), 1f))
        shutterRow.addView(label(if (hdr) "HDR" else "", 1f), lp(dp(54), dp(54)))
        bottom.addView(shutterRow)
        root.addView(bottom, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM))
        setContentView(root)

        val scale = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean {
                val c = camera ?: return true
                val z = c.cameraInfo.zoomState.value ?: return true
                c.cameraControl.setZoomRatio((z.zoomRatio * d.scaleFactor).coerceIn(z.minZoomRatio, z.maxZoomRatio)); return true
            }
        })
        previewView.setOnTouchListener { v, e ->
            scale.onTouchEvent(e)
            if (e.action == android.view.MotionEvent.ACTION_UP && e.pointerCount == 1 && !scale.isInProgress) {
                try {
                    val pt = previewView.meteringPointFactory.createPoint(e.x, e.y)
                    camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(pt).build())
                } catch (_: Throwable) {}
                v.performClick()
            }
            true
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startCamera()
            else { Toast.makeText(this, "محتاج إذن الكاميرا عشان الكاميرا تشتغل", Toast.LENGTH_LONG).show(); finish() }
        }
        if (requestCode == 2 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) shoot()
    }

    // ---------- UI pieces ----------
    private fun buildTop() {
        topBtns.removeAllViews()
        fun add(t: String, a: () -> Unit) { topBtns.addView(chip(t, false) { a() }, lp(0, WRAP, 1f).apply { marginStart = dp(3); marginEnd = dp(3) }) }
        add(listOf("⚡ إيقاف", "⚡ تلقائي", "⚡ تشغيل")[flash]) { flash = (flash + 1) % 3; capture?.flashMode = listOf(ImageCapture.FLASH_MODE_OFF, ImageCapture.FLASH_MODE_AUTO, ImageCapture.FLASH_MODE_ON)[flash]; buildTop() }
        add(if (timer == 0) "⏱ بدون" else "⏱ ${timer}ث") { timer = when (timer) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 }; buildTop() }
        add(if (grid) "▦ شبكة ✓" else "▦ شبكة") { grid = !grid; gridView.visibility = if (grid) View.VISIBLE else View.GONE; buildTop() }
        add(if (ratio43) "4:3" else "16:9") { ratio43 = !ratio43; bind(); buildTop() }
        add(listOf("دقة: أعلى", "دقة: متوسطة", "دقة: منخفضة")[quality]) { quality = (quality + 1) % 3; bind(); buildTop() }
        add(if (hdr) "HDR ✓" else "HDR") { hdr = !hdr; buildTop(); Toast.makeText(this, if (hdr) "HDR برمجي: بيتطبق على الصورة بعد التصوير" else "HDR مقفول", Toast.LENGTH_SHORT).show() }
        add("🔄") { front = !front; manualExp = false; manualFocus = false; wb = 0; evIndex = 0; bind() }
    }

    private var proTab = 0
    private fun proTabs(): View {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(dp(8), dp(4), dp(8), dp(4)) }
        fun fill() {
            row.removeAllViews()
            listOf("ISO", "الغالق", "فوكس", "WB", "EV").forEachIndexed { i, n ->
                row.addView(chip(n, proTab == i) { proTab = if (proTab == i) -1 else i; fill(); showPro() }, lp(0, WRAP, 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
            }
        }
        fill(); showPro()
        return row
    }

    private fun toggleRow(text: String, on: Boolean, onToggle: () -> Unit): View =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label(text, 12f, C.MUTED), lp(0, WRAP, 1f))
            addView(chip(if (on) "يدوي" else "تلقائي", on) { onToggle() })
        }

    private fun shutterText(ns: Long): String {
        val s = ns / 1e9
        return if (s >= 0.4) String.format("%.1f ث", s) else "1/" + (1.0 / s).roundToInt()
    }
    private fun isoValue(): Int { val r = isoRange ?: return 100; return exp(ln(r.lower.toDouble()) + (ln(r.upper.toDouble()) - ln(r.lower.toDouble())) * isoPos / 100.0).roundToInt() }
    private fun expValue(): Long {
        val r = expRange ?: return 16_000_000L
        val hi = minOf(r.upper, 500_000_000L).toDouble()
        return exp(ln(r.lower.toDouble()) + (ln(hi) - ln(r.lower.toDouble())) * shutPos / 100.0).toLong()
    }

    private fun showPro() {
        proPanel.removeAllViews()
        if (proTab < 0) return
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val manualOk = isoRange != null && expRange != null
        when (proTab) {
            0, 1 -> {
                if (!manualOk) { col.addView(label("الجهاز ده مبيدعمش التحكم اليدوي في التعريض", 12f, C.MUTED)) } else {
                    col.addView(toggleRow("تعريض يدوي (ISO + الغالق)", manualExp) { manualExp = !manualExp; applyControls(); showPro() })
                    val isIso = proTab == 0
                    val l = label("", 13f, C.CYAN, true)
                    fun upd() { l.text = if (isIso) "ISO ${isoValue()}" else "الغالق ${shutterText(expValue())}" }
                    upd()
                    col.addView(l)
                    col.addView(slider(100, if (isIso) isoPos else shutPos) { p, u -> if (isIso) isoPos = p else shutPos = p; upd(); if (u) { manualExp = true; applyControls() } })
                }
            }
            2 -> {
                if (minFocus <= 0f) col.addView(label("الكاميرا دي فوكسها ثابت أو مبيدعمش الفوكس اليدوي", 12f, C.MUTED)) else {
                    col.addView(toggleRow("فوكس يدوي", manualFocus) { manualFocus = !manualFocus; applyControls(); showPro() })
                    val l = label(if (focusPos == 0) "الفوكس: ∞ (بعيد)" else "الفوكس: ${focusPos}% (أقرب)", 13f, C.CYAN, true)
                    col.addView(l)
                    col.addView(slider(100, focusPos) { p, u -> focusPos = p; l.text = if (p == 0) "الفوكس: ∞ (بعيد)" else "الفوكس: $p% (أقرب)"; if (u) { manualFocus = true; applyControls() } })
                }
            }
            3 -> {
                val names = listOf("تلقائي", "تنجستن", "فلورسنت", "نهار", "غائم")
                val r = LinearLayout(this)
                val sc = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(r) }
                names.forEachIndexed { i, n -> r.addView(chip(n, wb == i) { wb = i; applyControls(); showPro() }, lp(WRAP, WRAP).apply { marginEnd = dp(6) }) }
                col.addView(label("توازن الأبيض", 12f, C.MUTED)); col.addView(sc)
            }
            4 -> {
                val rng = camera?.cameraInfo?.exposureState?.exposureCompensationRange
                val step = camera?.cameraInfo?.exposureState?.exposureCompensationStep?.toFloat() ?: 0f
                if (rng == null || rng.upper == 0 || manualExp) col.addView(label(if (manualExp) "التعريض اليدوي شغال، EV متوقف" else "تعويض التعريض غير مدعوم", 12f, C.MUTED)) else {
                    val l = label("EV " + String.format("%+.1f", evIndex * step), 13f, C.CYAN, true)
                    col.addView(l)
                    col.addView(slider(rng.upper - rng.lower, evIndex - rng.lower) { p, u ->
                        evIndex = p + rng.lower; l.text = "EV " + String.format("%+.1f", evIndex * step)
                        if (u) camera?.cameraControl?.setExposureCompensationIndex(evIndex)
                    })
                }
            }
        }
        proPanel.addView(col)
    }

    // ---------- camera ----------
    private fun startCamera() {
        val f = ProcessCameraProvider.getInstance(this)
        f.addListener({ provider = f.get(); bind() }, ContextCompat.getMainExecutor(this))
    }

    private fun bind() {
        val p = provider ?: return
        p.unbindAll()
        val ar = AspectRatioStrategy(if (ratio43) AspectRatio.RATIO_4_3 else AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO)
        val bound = when (quality) { 0 -> Size(4160, 3120); 1 -> Size(1920, 1440); else -> Size(1280, 960) }
        val capSel = ResolutionSelector.Builder().setAspectRatioStrategy(ar)
            .setResolutionStrategy(ResolutionStrategy(bound, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()
        val preSel = ResolutionSelector.Builder().setAspectRatioStrategy(ar).build()
        val prev = Preview.Builder().setResolutionSelector(preSel).build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val cap = ImageCapture.Builder().setResolutionSelector(capSel).setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setJpegQuality(95)
            .setFlashMode(listOf(ImageCapture.FLASH_MODE_OFF, ImageCapture.FLASH_MODE_AUTO, ImageCapture.FLASH_MODE_ON)[flash]).build()
        capture = cap
        try {
            val sel = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            camera = p.bindToLifecycle(this, sel, prev, cap)
        } catch (e: Throwable) {
            Toast.makeText(this, "ما قدرتش أشغل الكاميرا", Toast.LENGTH_LONG).show(); return
        }
        readCharacteristics()
        buildZoom()
        applyControls()
        showPro()
    }

    private fun readCharacteristics() {
        val c = camera ?: return
        try {
            val info = Camera2CameraInfo.from(c.cameraInfo)
            isoRange = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            expRange = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            minFocus = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            val caps = info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            if (caps == null || !caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)) { isoRange = null; expRange = null }
        } catch (_: Throwable) { isoRange = null; expRange = null; minFocus = 0f }
    }

    private fun buildZoom() {
        zoomRow.removeAllViews()
        val z = camera?.cameraInfo?.zoomState?.value ?: return
        val opts = ArrayList<Float>()
        if (z.minZoomRatio < 0.95f) opts.add(z.minZoomRatio)
        opts.add(1f); if (z.maxZoomRatio >= 2f) opts.add(2f); if (z.maxZoomRatio >= 5f) opts.add(5f)
        opts.forEach { r -> zoomRow.addView(chip(String.format("%.1fx", r).replace(".0x", "x"), false) { camera?.cameraControl?.setZoomRatio(r) }, lp(WRAP, WRAP).apply { marginStart = dp(4); marginEnd = dp(4) }) }
    }

    private fun applyControls() {
        val c = camera ?: return
        val b = CaptureRequestOptions.Builder()
        var any = false
        if (manualExp && isoRange != null && expRange != null) {
            b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            b.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, isoValue())
            b.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, expValue())
            any = true
        }
        if (manualFocus && minFocus > 0f) {
            b.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            b.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, minFocus * focusPos / 100f)
            any = true
        }
        if (wb != 0) {
            val m = intArrayOf(0, CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT, CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT, CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT, CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT)[wb]
            b.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, m); any = true
        }
        val cc = Camera2CameraControl.from(c.cameraControl)
        try {
            if (any) cc.setCaptureRequestOptions(b.build()) else cc.clearCaptureRequestOptions()
            if (manualExp) c.cameraControl.setExposureCompensationIndex(0)
        } catch (_: Throwable) {}
    }

    // ---------- shooting ----------
    private fun shoot() {
        if (busy) return
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 2); return
        }
        busy = true
        if (timer == 0) takeNow() else {
            countdown.visibility = View.VISIBLE
            var left = timer
            val r = object : Runnable { override fun run() {
                if (left > 0) { countdown.text = left.toString(); left--; ui.postDelayed(this, 1000) }
                else { countdown.visibility = View.GONE; takeNow() }
            } }
            r.run()
        }
    }

    private fun takeNow() {
        val cap = capture ?: run { busy = false; return }
        val v = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "MANO_" + System.currentTimeMillis() + ".jpg")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ManoCamera")
        }
        val opts = ImageCapture.OutputFileOptions.Builder(contentResolver, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v).build()
        cap.takePicture(opts, ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                val u = r.savedUri
                if (u == null) { busy = false; return }
                if (!hdr) { done(u); return }
                worker.execute {
                    try {
                        val bmp = Media.load(this@CameraActivity, u, 4096)
                        if (bmp != null) {
                            val out = Ops.lightCorrection(Ops.hdr(bmp, 0.7f), 0.5f)
                            contentResolver.openOutputStream(u, "wt")?.use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }
                        }
                    } catch (_: Throwable) {}
                    ui.post { done(u) }
                }
            }
            override fun onError(e: ImageCaptureException) { busy = false; Toast.makeText(this@CameraActivity, "فشل التصوير", Toast.LENGTH_SHORT).show() }
        })
    }

    private fun done(u: Uri) {
        busy = false; lastUri = u
        Media.load(this, u, 160)?.let { thumb.setImageBitmap(it) }
        Toast.makeText(this, "اتحفظت ✓ اضغط المصغّرة للتحسين", Toast.LENGTH_SHORT).show()
    }
}
