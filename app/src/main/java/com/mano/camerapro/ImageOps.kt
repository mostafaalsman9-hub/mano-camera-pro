package com.mano.camerapro

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.PointF
import android.media.FaceDetector
import kotlin.math.*

/** One colour-grade filter. All numbers are simple, real per-pixel maths (no AI). */
data class FilterDef(
    val name: String, val group: String,
    val bri: Float = 0f, val con: Float = 1f, val sat: Float = 1f,
    val temp: Float = 0f, val tint: Float = 0f, val fade: Float = 0f,
    val vig: Float = 0f, val grain: Float = 0f, val mono: Int = 0,
    val r: Float = 1f, val g: Float = 1f, val b: Float = 1f
)

object Filters {
    val groups = listOf("سينمائي", "بورتريه", "احترافي", "طبيعة", "قديم", "ليل", "أبيض وأسود", "دافئ وبارد")
    val all: List<FilterDef> = listOf(
        // Cinematic (8)
        FilterDef("تيل وبرتقالي", groups[0], con = 1.15f, sat = 1.1f, temp = 14f, tint = -6f, b = 1.06f, vig = 0.25f),
        FilterDef("سينما دافئة", groups[0], con = 1.1f, sat = 0.95f, temp = 18f, fade = 0.06f, vig = 0.3f),
        FilterDef("نوار", groups[0], con = 1.3f, sat = 0.5f, bri = -12f, vig = 0.45f, b = 1.04f),
        FilterDef("ملحمي", groups[0], con = 1.25f, sat = 1.25f, bri = -6f, vig = 0.35f),
        FilterDef("فيلم قديم", groups[0], con = 1.05f, sat = 0.8f, fade = 0.12f, grain = 14f, temp = 8f, vig = 0.3f),
        FilterDef("دراما", groups[0], con = 1.35f, sat = 0.85f, bri = -10f, vig = 0.4f),
        FilterDef("ذهبي", groups[0], con = 1.1f, sat = 1.1f, temp = 26f, tint = 4f, vig = 0.2f),
        FilterDef("بارد سينمائي", groups[0], con = 1.12f, sat = 0.9f, temp = -18f, b = 1.05f, vig = 0.3f),
        // Portrait (6)
        FilterDef("ناعم", groups[1], con = 0.92f, bri = 8f, sat = 0.95f, fade = 0.04f),
        FilterDef("بشرة دافئة", groups[1], bri = 6f, temp = 12f, sat = 1.05f, con = 0.97f),
        FilterDef("إشراقة", groups[1], bri = 16f, con = 0.95f, sat = 1.05f),
        FilterDef("وردي", groups[1], bri = 6f, tint = 10f, temp = 6f, sat = 1.1f, r = 1.04f),
        FilterDef("حلم", groups[1], bri = 12f, con = 0.88f, sat = 0.9f, fade = 0.08f, temp = 4f),
        FilterDef("نقاء طبيعي", groups[1], bri = 4f, con = 1.04f, sat = 1.02f),
        // Professional (6)
        FilterDef("حاد وواضح", groups[2], con = 1.2f, sat = 1.08f),
        FilterDef("ألوان غنية", groups[2], con = 1.1f, sat = 1.35f),
        FilterDef("محايد", groups[2], con = 1.03f, sat = 0.98f),
        FilterDef("تباين عالٍ", groups[2], con = 1.4f, sat = 1.05f, bri = -6f),
        FilterDef("ستوديو", groups[2], con = 1.08f, bri = 8f, sat = 1.04f),
        FilterDef("مجلات", groups[2], con = 1.18f, sat = 1.15f, temp = 4f, bri = 4f),
        // Nature (5)
        FilterDef("غابة", groups[3], sat = 1.25f, con = 1.1f, g = 1.07f, temp = -4f, tint = -8f),
        FilterDef("سماء", groups[3], sat = 1.25f, con = 1.12f, b = 1.1f, temp = -10f),
        FilterDef("ربيع", groups[3], sat = 1.3f, bri = 8f, g = 1.05f, temp = 4f),
        FilterDef("صحراء", groups[3], sat = 1.1f, con = 1.15f, temp = 24f, r = 1.04f),
        FilterDef("محيط", groups[3], sat = 1.2f, con = 1.1f, temp = -16f, g = 1.03f, b = 1.08f),
        // Vintage (5)
        FilterDef("كلاسيك", groups[4], con = 1.05f, sat = 0.75f, fade = 0.12f, temp = 8f, vig = 0.25f),
        FilterDef("بولارويد", groups[4], con = 0.95f, sat = 0.9f, fade = 0.14f, temp = 10f, tint = 4f, bri = 8f, vig = 0.2f),
        FilterDef("السبعينات", groups[4], con = 0.95f, sat = 0.85f, temp = 22f, fade = 0.1f, grain = 10f, r = 1.04f),
        FilterDef("ريترو", groups[4], con = 1.1f, sat = 0.7f, fade = 0.16f, temp = -6f, tint = 6f, grain = 8f),
        FilterDef("سيبيا", groups[4], con = 1.05f, mono = 2, vig = 0.3f),
        // Night (5)
        FilterDef("ليل أزرق", groups[5], bri = 14f, con = 1.2f, temp = -22f, b = 1.1f, sat = 1.1f),
        FilterDef("نيون", groups[5], bri = 8f, con = 1.35f, sat = 1.6f, tint = 12f, b = 1.06f),
        FilterDef("مدينة", groups[5], bri = 12f, con = 1.2f, sat = 1.2f, temp = 8f, tint = -4f),
        FilterDef("نجوم", groups[5], bri = 18f, con = 1.3f, sat = 0.9f, temp = -14f, b = 1.08f, vig = 0.4f),
        FilterDef("ضوء خافت", groups[5], bri = 22f, con = 1.1f, sat = 1.0f, fade = 0.04f),
        // B&W (5)
        FilterDef("أبيض وأسود", groups[6], mono = 1),
        FilterDef("تباين قوي", groups[6], mono = 1, con = 1.45f, bri = -6f),
        FilterDef("رمادي ناعم", groups[6], mono = 1, con = 0.88f, fade = 0.08f, bri = 6f),
        FilterDef("فيلم أبيض وأسود", groups[6], mono = 1, con = 1.15f, grain = 18f, vig = 0.3f),
        FilterDef("نوار مظلم", groups[6], mono = 1, con = 1.35f, bri = -16f, vig = 0.5f),
        // Warm & Cold (6)
        FilterDef("دافئ", groups[7], temp = 14f, sat = 1.05f),
        FilterDef("دافئ جدًا", groups[7], temp = 30f, tint = 3f, sat = 1.1f),
        FilterDef("غروب", groups[7], temp = 34f, tint = 8f, sat = 1.2f, con = 1.1f, r = 1.04f),
        FilterDef("بارد", groups[7], temp = -14f, sat = 1.02f),
        FilterDef("جليدي", groups[7], temp = -30f, sat = 0.95f, b = 1.06f, bri = 6f),
        FilterDef("دافئ هادئ", groups[7], temp = 8f, sat = 0.92f, fade = 0.05f)
    )

    /** strength 0..100 blends filtered result with the original. */
    fun apply(src: Bitmap, f: FilterDef, strength: Int): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        val s = strength.coerceIn(0, 100) / 100f
        val cx = w / 2f; val cy = h / 2f; val maxD2 = cx * cx + cy * cy
        var seed = 1234567
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val p = px[i]
            val or = (p shr 16) and 255; val og = (p shr 8) and 255; val ob = p and 255
            var r = or.toFloat(); var g = og.toFloat(); var b = ob.toFloat()
            r += f.bri; g += f.bri; b += f.bri
            r = (r - 128f) * f.con + 128f; g = (g - 128f) * f.con + 128f; b = (b - 128f) * f.con + 128f
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            if (f.mono != 0) { r = lum; g = lum; b = lum } else {
                r = lum + (r - lum) * f.sat; g = lum + (g - lum) * f.sat; b = lum + (b - lum) * f.sat
            }
            if (f.mono == 2) { r = lum * 1.07f + 12f; g = lum * 0.95f + 6f; b = lum * 0.78f }
            r += f.temp; b -= f.temp; g += f.tint
            r *= f.r; g *= f.g; b *= f.b
            if (f.fade > 0f) { r = r * (1 - f.fade) + 255f * f.fade * 0.18f; g = g * (1 - f.fade) + 255f * f.fade * 0.18f; b = b * (1 - f.fade) + 255f * f.fade * 0.2f }
            if (f.vig > 0f) {
                val dx = x - cx; val dy = y - cy
                val d = (dx * dx + dy * dy) / maxD2
                val k = 1f - f.vig * d * d.coerceAtMost(1f) * 1.4f - f.vig * 0.25f * d
                r *= k; g *= k; b *= k
            }
            if (f.grain > 0f) {
                seed = seed * 1103515245 + 12345
                val n = (((seed shr 16) and 255) - 128) / 128f * f.grain
                r += n; g += n; b += n
            }
            val rr = (or + (r - or) * s).roundToInt().coerceIn(0, 255)
            val gg = (og + (g - og) * s).roundToInt().coerceIn(0, 255)
            val bb = (ob + (b - ob) * s).roundToInt().coerceIn(0, 255)
            px[i] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}

object Ops {
    private fun px(b: Bitmap): IntArray { val a = IntArray(b.width * b.height); b.getPixels(a, 0, b.width, 0, 0, b.width, b.height); return a }
    private fun bmp(a: IntArray, w: Int, h: Int): Bitmap = Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888)
    private fun rad(w: Int, h: Int, frac: Float, minR: Int = 1) = max(minR, (min(w, h) * frac).toInt())
    private fun cl(v: Float) = v.roundToInt().coerceIn(0, 255)
    private fun pack(r: Float, g: Float, b: Float) = (0xFF shl 24) or (cl(r) shl 16) or (cl(g) shl 8) or cl(b)
    private fun lumOf(p: Int) = 0.299f * ((p shr 16) and 255) + 0.587f * ((p shr 8) and 255) + 0.114f * (p and 255)

    fun boxBlur(src: IntArray, w: Int, h: Int, r: Int): IntArray {
        if (r < 1) return src.copyOf()
        val tmp = IntArray(w * h); val out = IntArray(w * h); val d = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) { val p = src[row + i.coerceIn(0, w - 1)]; sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255 }
            for (x in 0 until w) {
                tmp[row + x] = (0xFF shl 24) or ((sr / d) shl 16) or ((sg / d) shl 8) or (sb / d)
                val a = src[row + min(x + r + 1, w - 1)]; val b = src[row + max(x - r, 0)]
                sr += ((a shr 16) and 255) - ((b shr 16) and 255)
                sg += ((a shr 8) and 255) - ((b shr 8) and 255)
                sb += (a and 255) - (b and 255)
            }
        }
        for (x in 0 until w) {
            var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) { val p = tmp[i.coerceIn(0, h - 1) * w + x]; sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255 }
            for (y in 0 until h) {
                out[y * w + x] = (0xFF shl 24) or ((sr / d) shl 16) or ((sg / d) shl 8) or (sb / d)
                val a = tmp[min(y + r + 1, h - 1) * w + x]; val b = tmp[max(y - r, 0) * w + x]
                sr += ((a shr 16) and 255) - ((b shr 16) and 255)
                sg += ((a shr 8) and 255) - ((b shr 8) and 255)
                sb += (a and 255) - (b and 255)
            }
        }
        return out
    }

    /** Unsharp mask. amount 0..1 */
    fun sharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        val bl = boxBlur(p, w, h, rad(w, h, 0.003f))
        val k = amount * 1.8f
        for (i in p.indices) {
            val a = p[i]; val b = bl[i]
            val r = ((a shr 16) and 255).toFloat(); val g = ((a shr 8) and 255).toFloat(); val bb = (a and 255).toFloat()
            p[i] = pack(r + k * (r - ((b shr 16) and 255)), g + k * (g - ((b shr 8) and 255)), bb + k * (bb - (b and 255)))
        }
        return bmp(p, w, h)
    }

    /** Edge-aware smoothing: flat areas get blurred, edges are kept. */
    fun denoise(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        val bl = boxBlur(p, w, h, rad(w, h, 0.0025f))
        for (i in p.indices) {
            val a = p[i]; val b = bl[i]
            val diff = abs(lumOf(a) - lumOf(b))
            val m = amount * (1f - (diff / 28f).coerceAtMost(1f))
            val r = ((a shr 16) and 255) + m * (((b shr 16) and 255) - ((a shr 16) and 255))
            val g = ((a shr 8) and 255) + m * (((b shr 8) and 255) - ((a shr 8) and 255))
            val bb = (a and 255) + m * ((b and 255) - (a and 255))
            p[i] = pack(r, g, bb)
        }
        return bmp(p, w, h)
    }

    private fun isSkin(p: Int): Boolean {
        val r = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
        return r > 95 && g > 40 && b > 20 && r > g && r > b && (r - g) > 12 && (mx - mn) > 15
    }

    /** Smooths skin-coloured pixels only (colour-rule mask, not face recognition). */
    fun skinSmooth(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        val bl = boxBlur(boxBlur(p, w, h, rad(w, h, 0.006f)), w, h, rad(w, h, 0.004f))
        for (i in p.indices) {
            val a = p[i]
            if (!isSkin(a)) continue
            val b = bl[i]
            val diff = abs(lumOf(a) - lumOf(b))
            val m = amount * 0.9f * (1f - (diff / 45f).coerceAtMost(1f))
            val r = ((a shr 16) and 255) + m * (((b shr 16) and 255) - ((a shr 16) and 255))
            val g = ((a shr 8) and 255) + m * (((b shr 8) and 255) - ((a shr 8) and 255))
            val bb = (a and 255) + m * ((b and 255) - (a and 255))
            p[i] = pack(r, g, bb)
        }
        return bmp(p, w, h)
    }

    /** Uses android.media.FaceDetector; boosts detail and light inside detected faces. Returns null if no face. */
    fun faceEnhance(src: Bitmap, amount: Float): Bitmap? {
        val scale = min(1f, 640f / src.width)
        var sw = (src.width * scale).toInt(); if (sw % 2 == 1) sw -= 1
        val sh = (src.height * scale).toInt()
        val small = Bitmap.createScaledBitmap(src, sw, sh, true).copy(Bitmap.Config.RGB_565, false)
        val faces = arrayOfNulls<FaceDetector.Face>(6)
        val n = try { FaceDetector(sw, sh, 6).findFaces(small, faces) } catch (e: Exception) { 0 }
        if (n == 0) return null
        val w = src.width; val h = src.height; val p = px(src)
        val bl = boxBlur(p, w, h, rad(w, h, 0.004f))
        val inv = 1f / scale
        for (fi in 0 until n) {
            val f = faces[fi] ?: continue
            val mp = PointF(); f.getMidPoint(mp)
            val cx = mp.x * inv; val cy = mp.y * inv + f.eyesDistance() * inv * 0.4f
            val rx = f.eyesDistance() * inv * 1.9f; val ry = rx * 1.3f
            val x0 = max(0, (cx - rx).toInt()); val x1 = min(w - 1, (cx + rx).toInt())
            val y0 = max(0, (cy - ry).toInt()); val y1 = min(h - 1, (cy + ry).toInt())
            for (y in y0..y1) for (x in x0..x1) {
                val dx = (x - cx) / rx; val dy = (y - cy) / ry
                val d = dx * dx + dy * dy
                if (d >= 1f) continue
                val wgt = (1f - d).coerceAtMost(0.5f) * 2f * amount
                val a = p[y * w + x]; val b = bl[y * w + x]
                val r = ((a shr 16) and 255).toFloat(); val g = ((a shr 8) and 255).toFloat(); val bb = (a and 255).toFloat()
                val k = 1.4f * wgt
                p[y * w + x] = pack(
                    r + k * (r - ((b shr 16) and 255)) + 10f * wgt,
                    g + k * (g - ((b shr 8) and 255)) + 10f * wgt,
                    bb + k * (bb - (b and 255)) + 10f * wgt
                )
            }
        }
        return bmp(p, w, h)
    }

    /** Local tone mapping: lifts dark regions and tames bright ones, keeps detail. */
    fun hdr(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        val bl = boxBlur(boxBlur(p, w, h, rad(w, h, 0.03f)), w, h, rad(w, h, 0.02f))
        for (i in p.indices) {
            val a = p[i]
            val base = max(lumOf(bl[i]), 8f)
            val target = base + (128f - base) * 0.65f * amount
            val gain = (target / base).coerceIn(0.6f, 3.2f)
            val r = ((a shr 16) and 255).toFloat(); val g = ((a shr 8) and 255).toFloat(); val bb = (a and 255).toFloat()
            val l = lumOf(a)
            val sat = 1f + 0.15f * amount
            val rr = l + (r - l) * sat; val gg = l + (g - l) * sat; val b2 = l + (bb - l) * sat
            p[i] = pack(rr * gain, gg * gain, b2 * gain)
        }
        return bmp(p, w, h)
    }

    /** Auto levels + gamma. */
    fun lightCorrection(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        val hist = IntArray(256)
        for (v in p) hist[lumOf(v).toInt().coerceIn(0, 255)]++
        val total = p.size; var acc = 0; var lo = 0; var hi = 255
        for (i in 0..255) { acc += hist[i]; if (acc > total * 0.01) { lo = i; break } }
        acc = 0
        for (i in 255 downTo 0) { acc += hist[i]; if (acc > total * 0.01) { hi = i; break } }
        if (hi - lo < 30) { lo = 0; hi = 255 }
        var sum = 0L; for (v in p) sum += lumOf(v).toInt()
        val mean = (sum / total).toFloat()
        val norm = ((mean - lo) / (hi - lo).toFloat()).coerceIn(0.05f, 0.95f)
        val gamma = (ln(0.47f) / ln(norm)).coerceIn(0.6f, 1.6f)
        val lut = IntArray(256) { i ->
            val t = ((i - lo) / (hi - lo).toFloat()).coerceIn(0f, 1f)
            val o = t.pow(1f / gamma) * 255f
            (i + (o - i) * amount).roundToInt().coerceIn(0, 255)
        }
        for (i in p.indices) {
            val a = p[i]
            p[i] = (0xFF shl 24) or (lut[(a shr 16) and 255] shl 16) or (lut[(a shr 8) and 255] shl 8) or lut[a and 255]
        }
        return bmp(p, w, h)
    }

    fun shadowRecovery(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        for (i in p.indices) {
            val a = p[i]; val l = lumOf(a) / 255f
            val gain = 1f + amount * 1.3f * (1f - l).pow(3)
            p[i] = pack(((a shr 16) and 255) * gain, ((a shr 8) and 255) * gain, (a and 255) * gain)
        }
        return bmp(p, w, h)
    }

    fun highlightRecovery(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        for (i in p.indices) {
            val a = p[i]; val l = lumOf(a)
            if (l <= 150f) continue
            val t = ((l - 150f) / 105f).coerceIn(0f, 1f)
            val gain = 1f - amount * 0.4f * t * t
            p[i] = pack(((a shr 16) and 255) * gain, ((a shr 8) and 255) * gain, (a and 255) * gain)
        }
        return bmp(p, w, h)
    }

    /** 2x enlargement with smoothing + sharpening. Classic resampling, not AI. */
    fun upscale2x(src: Bitmap, maxSide: Int = 4096): Bitmap {
        val f = min(2f, maxSide.toFloat() / max(src.width, src.height))
        if (f <= 1.02f) return src
        val nw = (src.width * f).toInt(); val nh = (src.height * f).toInt()
        var cur = src
        if (f >= 1.9f) {
            cur = Bitmap.createScaledBitmap(cur, (src.width * 1.41f).toInt(), (src.height * 1.41f).toInt(), true)
        }
        cur = Bitmap.createScaledBitmap(cur, nw, nh, true)
        return sharpen(cur, 0.45f)
    }

    fun rotate(src: Bitmap, deg: Float): Bitmap {
        val m = Matrix(); m.postRotate(deg)
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    fun flip(src: Bitmap, horizontal: Boolean): Bitmap {
        val m = Matrix(); if (horizontal) m.postScale(-1f, 1f) else m.postScale(1f, -1f)
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    /** Centre crop to ratio w:h (portrait/landscape follows the image orientation). */
    fun cropRatio(src: Bitmap, rw: Int, rh: Int): Bitmap {
        var a = rw.toFloat(); var b = rh.toFloat()
        if ((src.width >= src.height) != (a >= b)) { val t = a; a = b; b = t }
        val target = a / b
        val cur = src.width.toFloat() / src.height
        var nw = src.width; var nh = src.height
        if (cur > target) nw = (src.height * target).toInt() else nh = (src.width / target).toInt()
        val x = (src.width - nw) / 2; val y = (src.height - nh) / 2
        return Bitmap.createBitmap(src, x, y, nw, nh)
    }

    fun autoEnhance(src: Bitmap, amount: Float): Bitmap {
        var b = lightCorrection(src, amount)
        b = hdr(b, 0.45f * amount)
        b = denoise(b, 0.35f * amount)
        return sharpen(b, 0.4f * amount)
    }

    fun adjust(src: Bitmap, bri: Int, con: Int, sat: Int, warm: Int): Bitmap =
        Filters.apply(src, FilterDef("", "", bri = bri * 0.9f, con = 1f + con / 100f * 0.8f, sat = 1f + sat / 100f, temp = warm * 0.25f), 100)

    fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val m = max(src.width, src.height)
        if (m <= maxSide) return src
        val f = maxSide.toFloat() / m
        return Bitmap.createScaledBitmap(src, (src.width * f).toInt().coerceAtLeast(1), (src.height * f).toInt().coerceAtLeast(1), true)
    }
}
