package com.mano.camerapro

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import android.view.Gravity
import android.view.MotionEvent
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
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalCamera2Interop::class)
class CameraActivity : AppCompatActivity() {
    private data class Tier(val label: String, val size: Size)
    private data class VQ(val label: String, val q: Quality)

    private lateinit var previewView: PreviewView
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var capture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())

    private var video = false
    private var front = false
    private var ratio43 = true
    private var flash = 0
    private var torch = false
    private var timer = 0
    private var grid = false
    private var hdr = false

    private var photoTiers = listOf<Tier>()
    private var photoLabel = ""
    private val badSizes = HashSet<Size>()
    private var videoQs = listOf<VQ>()
    private var videoLabel = ""

    private var manualExp = false
    private var isoPos = 30; private var shutPos = 50
    private var manualFocus = false; private var focusPos = 0
    private var wb = 0
    private var evIndex = 0
    private var isoRange: android.util.Range<Int>? = null
    private var expRange: android.util.Range<Long>? = null
    private var minFocus = 0f

    private lateinit var gridView: View
    private lateinit var countdown: TextView
    private lateinit var thumb: ImageView
    private lateinit var proPanel: FrameLayout
    private lateinit var topBtns: LinearLayout
    private lateinit var zoomRow: LinearLayout
    private lateinit var modeBtn: TextView
    private lateinit var shutterCore: View
    private lateinit var recTime: TextView
    private var lastUri: Uri? = null
    private var lastIsVideo = false
    private var busy = false
    private var recStart = 0L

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

        val topWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.argb(150, 7, 6, 15)); setPadding(0, dp(30), 0, dp(4)) }
        topBtns = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(dp(6), dp(4), dp(6), dp(2)) }
        topWrap.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; isFillViewport = true; addView(topBtns, FrameLayout.LayoutParams(MATCH, WRAP)) })
        recTime = TextView(this).apply { textSize = 15f; setTextColor(Color.parseColor("#FF4D6D")); gravity = Gravity.CENTER; visibility = View.GONE; typeface = android.graphics.Typeface.DEFAULT_BOLD }
        topWrap.addView(recTime)
        root.addView(topWrap, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))
        buildTop()

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.argb(190, 7, 6, 15)); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        zoomRow = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4)) }
        bottom.addView(zoomRow)
        proPanel = FrameLayout(this).apply { setPadding(dp(14), dp(2), dp(14), dp(2)) }
        bottom.addView(proPanel)
        bottom.addView(proTabs())
        val shutterRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(24), dp(8), dp(24), dp(22)); layoutDirection = View.LAYOUT_DIRECTION_LTR }
        thumb = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rect(C.PANEL2, 14); clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            setOnClickListener {
                val u = lastUri ?: return@setOnClickListener
                if (lastIsVideo) startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(u, "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                else startActivity(Intent(this@CameraActivity, EnhanceActivity::class.java).setData(u))
            } }
        shutterRow.addView(thumb, lp(dp(54), dp(54)))
        val sb = FrameLayout(this)
        val ring = View(this).apply { background = rect(Color.TRANSPARENT, 40, Color.WHITE, 4) }
        shutterCore = View(this).apply { background = grad(C.PURPLE, C.BLUE, 32) }
        sb.addView(ring, FrameLayout.LayoutParams(dp(78), dp(78), Gravity.CENTER))
        sb.addView(shutterCore, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.CENTER))
        sb.setOnClickListener { onShutter() }
        shutterRow.addView(sb, lp(0, dp(80), 1f))
        modeBtn = iconChip("🎥", false, 22f) { switchMode() }
        shutterRow.addView(modeBtn, lp(dp(54), dp(54)))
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
            if (e.action == MotionEvent.ACTION_UP && e.pointerCount == 1 && !scale.isInProgress) {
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
        val ok = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        when (requestCode) {
            1 -> if (ok) startCamera() else { Toast.makeText(this, "📷 ⛔", Toast.LENGTH_LONG).show(); finish() }
            2 -> if (ok) onShutter()
            3 -> startRecording(ok)
        }
    }

    // ---------- UI ----------
    private fun topChip(t: String, on: Boolean = false, a: () -> Unit) {
        topBtns.addView(iconChip(t, on, 15f) { a() }.apply { minWidth = dp(40); setPadding(dp(9), dp(7), dp(9), dp(7)) },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(3); marginEnd = dp(3) })
    }

    private fun buildTop() {
        topBtns.removeAllViews()
        if (!video) {
            topChip(listOf("⚡✕", "⚡A", "⚡")[flash], flash != 0) { flash = (flash + 1) % 3; capture?.flashMode = listOf(ImageCapture.FLASH_MODE_OFF, ImageCapture.FLASH_MODE_AUTO, ImageCapture.FLASH_MODE_ON)[flash]; buildTop() }
            topChip(if (timer == 0) "⏱" else "⏱$timer", timer != 0) { timer = when (timer) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 }; buildTop() }
            topChip("▦", grid) { grid = !grid; gridView.visibility = if (grid) View.VISIBLE else View.GONE; buildTop() }
            topChip(if (ratio43) "4:3" else "16:9") { ratio43 = !ratio43; bind(); buildTop() }
            topChip(if (photoLabel.isEmpty()) "HD" else photoLabel, true) { cycleRes() }
            topChip("HDR", hdr) { hdr = !hdr; buildTop() }
        } else {
            topChip(if (torch) "🔦✓" else "🔦", torch) { torch = !torch; camera?.cameraControl?.enableTorch(torch); buildTop() }
            topChip("▦", grid) { grid = !grid; gridView.visibility = if (grid) View.VISIBLE else View.GONE; buildTop() }
            topChip(if (videoLabel.isEmpty()) "HD" else videoLabel, true) { cycleRes() }
        }
        topChip("🔄") { if (recording == null) { front = !front; manualExp = false; manualFocus = false; wb = 0; evIndex = 0; torch = false; bind() } }
    }

    private fun cycleRes() {
        if (recording != null) return
        if (!video) {
            if (photoTiers.size < 2) { Toast.makeText(this, photoLabel.ifEmpty { "HD" } + " ✓", Toast.LENGTH_SHORT).show(); return }
            val i = photoTiers.indexOfFirst { it.label == photoLabel }
            val n = photoTiers[(i + 1) % photoTiers.size]; photoLabel = n.label
            Toast.makeText(this, "${n.label}  ${n.size.width}x${n.size.height}", Toast.LENGTH_SHORT).show()
        } else {
            if (videoQs.size < 2) { Toast.makeText(this, videoLabel.ifEmpty { "HD" } + " ✓", Toast.LENGTH_SHORT).show(); return }
            val i = videoQs.indexOfFirst { it.label == videoLabel }
            videoLabel = videoQs[(i + 1) % videoQs.size].label
            Toast.makeText(this, videoLabel, Toast.LENGTH_SHORT).show()
        }
        bind(); buildTop()
    }

    private fun switchMode() {
        if (recording != null) return
        video = !video
        modeBtn.text = if (video) "📷" else "🎥"
        torch = false
        bind(); buildTop()
    }

    private var proTab = 0
    private fun proTabs(): View {
        val row = LinearLayout(this).apply { setPadding(dp(8), dp(4), dp(8), dp(4)) }
        fun fill() {
            row.removeAllViews()
            listOf("ISO" to "ISO", "⏲" to "غالق", "🎯" to "فوكس", "🌡" to "توازن", "±" to "EV").forEachIndexed { i, t ->
                row.addView(tile(t.first, t.second, proTab == i) { proTab = if (proTab == i) -1 else i; fill(); showPro() })
            }
        }
        fill(); showPro()
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; isFillViewport = true; layoutDirection = View.LAYOUT_DIRECTION_RTL; addView(row) }
    }

    private fun toggleRow(icon: String, on: Boolean, onToggle: () -> Unit): View =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label(icon, 14f, C.MUTED).oneLine(), lp(0, WRAP, 1f))
            addView(chip(if (on) "M" else "A", on) { onToggle() })
        }

    private fun shutterText(ns: Long): String { val s = ns / 1e9; return if (s >= 0.4) String.format("%.1fs", s) else "1/" + (1.0 / s).roundToInt() }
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
                if (!manualOk) col.addView(label("⛔ ISO / ⏲", 12f, C.MUTED).oneLine()) else {
                    col.addView(toggleRow(if (proTab == 0) "ISO" else "⏲", manualExp) { manualExp = !manualExp; applyControls(); showPro() })
                    val isIso = proTab == 0
                    val l = label("", 13f, C.CYAN, true).oneLine()
                    fun upd() { l.text = if (isIso) "ISO ${isoValue()}" else "⏲ ${shutterText(expValue())}" }
                    upd(); col.addView(l)
                    col.addView(slider(100, if (isIso) isoPos else shutPos) { p, u -> if (isIso) isoPos = p else shutPos = p; upd(); if (u) { manualExp = true; applyControls() } })
                }
            }
            2 -> {
                if (minFocus <= 0f) col.addView(label("⛔ 🎯", 12f, C.MUTED).oneLine()) else {
                    col.addView(toggleRow("🎯", manualFocus) { manualFocus = !manualFocus; applyControls(); showPro() })
                    val l = label(if (focusPos == 0) "🎯 ∞" else "🎯 $focusPos%", 13f, C.CYAN, true).oneLine()
                    col.addView(l)
                    col.addView(slider(100, focusPos) { p, u -> focusPos = p; l.text = if (p == 0) "🎯 ∞" else "🎯 $p%"; if (u) { manualFocus = true; applyControls() } })
                }
            }
            3 -> {
                val r = LinearLayout(this)
                listOf("A" to "تلقائي", "💡" to "تنجستن", "🏢" to "فلورسنت", "☀" to "نهار", "☁" to "غائم").forEachIndexed { i, t -> r.addView(tile(t.first, t.second, wb == i) { wb = i; applyControls(); showPro() }) }
                col.addView(hscroll(r))
            }
            4 -> {
                val rng = camera?.cameraInfo?.exposureState?.exposureCompensationRange
                val step = camera?.cameraInfo?.exposureState?.exposureCompensationStep?.toFloat() ?: 0f
                if (rng == null || rng.upper == 0 || manualExp) col.addView(label("⛔ ±", 12f, C.MUTED).oneLine()) else {
                    val l = label("± " + String.format("%+.1f", evIndex * step), 13f, C.CYAN, true).oneLine()
                    col.addView(l)
                    col.addView(slider(rng.upper - rng.lower, evIndex - rng.lower) { p, u ->
                        evIndex = p + rng.lower; l.text = "± " + String.format("%+.1f", evIndex * step)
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

    private fun selector() = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA

    private fun computePhotoTiers(sel: CameraSelector): List<Tier> {
        val p = provider ?: return emptyList()
        return try {
            val info = sel.filter(p.availableCameraInfos).firstOrNull() ?: return emptyList()
            val map = Camera2CameraInfo.from(info).getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return emptyList()
            val all = (map.getOutputSizes(ImageFormat.JPEG)?.toList() ?: emptyList()) + (map.getHighResolutionOutputSizes(ImageFormat.JPEG)?.toList() ?: emptyList())
            val target = if (ratio43) 4f / 3f else 16f / 9f
            val fit = all.filter { val l = max(it.width, it.height); val s = min(it.width, it.height); abs(l.toFloat() / s - target) < 0.03f && it !in badSizes }
                .distinct().sortedBy { it.width.toLong() * it.height }
            val out = ArrayList<Tier>()
            for ((t, label) in listOf(7680 to "8K", 6000 to "6K", 3840 to "4K", 1920 to "2K", 1280 to "HD")) {
                val s = fit.firstOrNull { max(it.width, it.height) >= t * 0.97 } ?: continue
                if (out.none { it.size == s }) out.add(Tier(label, s))
            }
            out
        } catch (_: Throwable) { emptyList() }
    }

    private fun computeVideoQualities(sel: CameraSelector): List<VQ> {
        val p = provider ?: return emptyList()
        return try {
            val info = sel.filter(p.availableCameraInfos).firstOrNull() ?: return emptyList()
            QualitySelector.getSupportedQualities(info).mapNotNull { q ->
                when (q) { Quality.UHD -> VQ("4K", q); Quality.FHD -> VQ("FHD", q); Quality.HD -> VQ("HD", q); Quality.SD -> VQ("SD", q); else -> null }
            }
        } catch (_: Throwable) { emptyList() }
    }

    private fun bind(attempt: Int = 0) {
        val p = provider ?: return
        p.unbindAll(); capture = null; videoCapture = null
        val sel = selector()
        try {
            if (!video) {
                photoTiers = computePhotoTiers(sel)
                if (photoTiers.none { it.label == photoLabel }) photoLabel = (photoTiers.firstOrNull { it.label == "4K" } ?: photoTiers.firstOrNull())?.label ?: ""
                val tier = photoTiers.firstOrNull { it.label == photoLabel }
                val ar = AspectRatioStrategy(if (ratio43) AspectRatio.RATIO_4_3 else AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO)
                val capB = ResolutionSelector.Builder().setAspectRatioStrategy(ar)
                if (tier != null) {
                    capB.setResolutionStrategy(ResolutionStrategy(tier.size, ResolutionStrategy.FALLBACK_RULE_NONE))
                    if (tier.size.width.toLong() * tier.size.height > 13_000_000L) capB.setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE)
                }
                val prev = Preview.Builder().setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(ar).build()).build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val cap = ImageCapture.Builder().setResolutionSelector(capB.build()).setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setJpegQuality(95)
                    .setFlashMode(listOf(ImageCapture.FLASH_MODE_OFF, ImageCapture.FLASH_MODE_AUTO, ImageCapture.FLASH_MODE_ON)[flash]).build()
                capture = cap
                camera = p.bindToLifecycle(this, sel, prev, cap)
            } else {
                videoQs = computeVideoQualities(sel)
                if (videoQs.none { it.label == videoLabel }) videoLabel = (videoQs.firstOrNull { it.label == "FHD" } ?: videoQs.firstOrNull())?.label ?: ""
                val vq = videoQs.firstOrNull { it.label == videoLabel }
                val recB = Recorder.Builder()
                if (vq != null) recB.setQualitySelector(QualitySelector.from(vq.q))
                val vc = VideoCapture.withOutput(recB.build())
                videoCapture = vc
                val prev = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                camera = p.bindToLifecycle(this, sel, prev, vc)
            }
        } catch (e: Throwable) {
            if (!video && attempt < 5) {
                val t = photoTiers.firstOrNull { it.label == photoLabel }
                if (t != null) {
                    badSizes.add(t.size)
                    Toast.makeText(this, "${t.label} ⛔", Toast.LENGTH_SHORT).show()
                    photoLabel = ""
                    bind(attempt + 1); buildTop(); return
                }
            }
            Toast.makeText(this, "⚠ 📷", Toast.LENGTH_LONG).show(); return
        }
        readCharacteristics(); buildZoom(); applyControls(); showPro(); buildTop()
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
            b.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, expValue()); any = true
        }
        if (manualFocus && minFocus > 0f) {
            b.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            b.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, minFocus * focusPos / 100f); any = true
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

    // ---------- shooting / recording ----------
    private fun needStorageLegacy() = Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    private fun onShutter() {
        if (needStorageLegacy()) { requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 2); return }
        if (video) {
            if (recording != null) { recording?.stop(); return }
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 3)
            else startRecording(true)
            return
        }
        if (busy) return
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

    private fun startRecording(withAudio: Boolean) {
        val vc = videoCapture ?: return
        val v = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "MANO_" + System.currentTimeMillis())
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ManoCamera")
        }
        val opts = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(v).build()
        var pr = vc.output.prepareRecording(this, opts)
        if (withAudio) pr = pr.withAudioEnabled()
        recording = pr.start(ContextCompat.getMainExecutor(this)) { ev ->
            when (ev) {
                is VideoRecordEvent.Start -> {
                    recStart = System.currentTimeMillis(); recTime.visibility = View.VISIBLE
                    shutterCore.background = rect(Color.parseColor("#FF3B5C"), 8)
                    ui.post(object : Runnable { override fun run() {
                        if (recording == null) return
                        val s = (System.currentTimeMillis() - recStart) / 1000
                        recTime.text = String.format("● %02d:%02d", s / 60, s % 60); ui.postDelayed(this, 500)
                    } })
                }
                is VideoRecordEvent.Finalize -> {
                    recording = null; recTime.visibility = View.GONE
                    shutterCore.background = grad(C.PURPLE, C.BLUE, 32)
                    if (ev.hasError()) Toast.makeText(this, "⚠ 🎥 (${ev.error})", Toast.LENGTH_LONG).show()
                    else {
                        val u = ev.outputResults.outputUri
                        lastUri = u; lastIsVideo = true
                        worker.execute {
                            val bmp = try { MediaMetadataRetriever().use { r -> r.setDataSource(this, u); r.getFrameAtTime(0) } } catch (_: Throwable) { null }
                            if (bmp != null) ui.post { thumb.setImageBitmap(bmp) }
                        }
                        Toast.makeText(this, "🎥 ✓", Toast.LENGTH_SHORT).show()
                    }
                }
                else -> {}
            }
        }
    }

    private fun takeNow() {
        val cap = capture ?: run { busy = false; return }
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "MANO_" + System.currentTimeMillis() + ".jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ManoCamera")
        }
        val opts = ImageCapture.OutputFileOptions.Builder(contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v).build()
        cap.takePicture(opts, ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                val u = r.savedUri
                if (u == null) { busy = false; return }
                if (!hdr) { done(u); return }
                worker.execute {
                    try {
                        val bmp = Media.loadPixels(this@CameraActivity, u, Media.editPixelBudget())
                        if (bmp != null) {
                            val out = Ops.lightCorrection(Ops.hdr(bmp, 0.7f), 0.5f)
                            contentResolver.openOutputStream(u, "wt")?.use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }
                        }
                    } catch (_: Throwable) {}
                    ui.post { done(u) }
                }
            }
            override fun onError(e: ImageCaptureException) { busy = false; Toast.makeText(this@CameraActivity, "⚠ 📷", Toast.LENGTH_SHORT).show() }
        })
    }

    private fun done(u: Uri) {
        busy = false; lastUri = u; lastIsVideo = false
        Media.load(this, u, 160)?.let { thumb.setImageBitmap(it) }
        Toast.makeText(this, "✓", Toast.LENGTH_SHORT).show()
    }
}
