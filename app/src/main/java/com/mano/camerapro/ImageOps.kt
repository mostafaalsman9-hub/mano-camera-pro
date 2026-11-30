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
    fun upscale2x(src: Bitmap, maxPix: Int = 12_000_000): Bitmap {
        val f = min(2f, sqrt(maxPix.toFloat() / (src.width.toFloat() * src.height)))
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

    // ---------- v1.1 additions ----------
    fun mix(orig: Bitmap, res: Bitmap, s: Float): Bitmap {
        if (s >= 0.99f) return res
        val w = orig.width; val h = orig.height
        val a = px(orig); val b = px(res)
        for (i in a.indices) {
            val x = a[i]; val y = b[i]
            val r = ((x shr 16) and 255) + s * (((y shr 16) and 255) - ((x shr 16) and 255))
            val g = ((x shr 8) and 255) + s * (((y shr 8) and 255) - ((x shr 8) and 255))
            val bb = (x and 255) + s * ((y and 255) - (x and 255))
            a[i] = pack(r, g, bb)
        }
        return bmp(a, w, h)
    }

    fun blurFull(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height
        val r = (amount * 0.035f * min(w, h)).toInt()
        if (r < 1) return src
        return bmp(boxBlur(boxBlur(px(src), w, h, r), w, h, max(1, r / 2 + 1)), w, h)
    }

    private fun smooth(e0: Float, e1: Float, x: Float): Float { val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    private fun maskBlur(src: Bitmap, amount: Float, weight: (Float, Float) -> Float): Bitmap {
        val w = src.width; val h = src.height
        val o = px(src); val bl = px(blurFull(src, amount))
        for (y in 0 until h) for (x in 0 until w) {
            val m = weight(x / w.toFloat(), y / h.toFloat())
            val i = y * w + x; val a = o[i]; val b = bl[i]
            val r = ((a shr 16) and 255) + m * (((b shr 16) and 255) - ((a shr 16) and 255))
            val g = ((a shr 8) and 255) + m * (((b shr 8) and 255) - ((a shr 8) and 255))
            val bb = (a and 255) + m * ((b and 255) - (a and 255))
            o[i] = pack(r, g, bb)
        }
        return bmp(o, w, h)
    }

    fun radialBlur(src: Bitmap, amount: Float): Bitmap = maskBlur(src, amount) { x, y ->
        val d = sqrt((x - 0.5f) * (x - 0.5f) + (y - 0.5f) * (y - 0.5f)) * 2f
        smooth(0.35f, 0.95f, d)
    }

    fun tiltBlur(src: Bitmap, amount: Float): Bitmap = maskBlur(src, amount) { _, y ->
        smooth(0.12f, 0.42f, abs(y - 0.5f))
    }

    fun mosaic(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        val bs = max(2, (2 + amount * 0.05f * min(w, h)).toInt())
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                var sr = 0; var sg = 0; var sb = 0; var n = 0
                for (yy in y until min(y + bs, h)) for (xx in x until min(x + bs, w)) { val c = p[yy * w + xx]; sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255; n++ }
                val col = (0xFF shl 24) or ((sr / n) shl 16) or ((sg / n) shl 8) or (sb / n)
                for (yy in y until min(y + bs, h)) for (xx in x until min(x + bs, w)) p[yy * w + xx] = col
                x += bs
            }
            y += bs
        }
        return bmp(p, w, h)
    }

    /** v: bri,con,sat,warm,tint (-100..100); fade,vig,grain,shadows,highlights,sharp (0..100) */
    fun adjustAll(src: Bitmap, v: IntArray): Bitmap {
        var b = src
        if (v[0] != 0 || v[1] != 0 || v[2] != 0 || v[3] != 0 || v[4] != 0 || v[5] != 0 || v[6] != 0 || v[7] != 0) {
            b = Filters.apply(b, FilterDef("", "", bri = v[0] * 0.9f, con = 1f + v[1] / 100f * 0.8f, sat = 1f + v[2] / 100f,
                temp = v[3] * 0.25f, tint = v[4] * 0.2f, fade = v[5] / 100f * 0.3f, vig = v[6] / 100f * 0.8f, grain = v[7] / 100f * 30f), 100)
        }
        if (v[8] > 0) b = shadowRecovery(b, v[8] / 100f)
        if (v[9] > 0) b = highlightRecovery(b, v[9] / 100f)
        if (v[10] > 0) b = sharpen(b, v[10] / 100f)
        return b
    }

    fun frame(src: Bitmap, style: Int, t: Int): Bitmap {
        val m = min(src.width, src.height)
        val th = (m * (0.01f + 0.11f * t / 100f)).toInt().coerceAtLeast(2)
        val bottom = if (style == 2) th * 3 else th
        val top = if (style == 4) th * 2 else th
        val side = if (style == 4) 0 else th
        val w = src.width + side * 2; val h = src.height + top + bottom
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        when (style) {
            0, 2 -> c.drawColor(0xFFFFFFFF.toInt())
            1, 4 -> c.drawColor(0xFF000000.toInt())
            3 -> { paint.shader = android.graphics.LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF8B5CF6.toInt(), 0xFF22D3EE.toInt(), android.graphics.Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint); paint.shader = null }
            else -> c.drawColor(0xFF0B0A1E.toInt())
        }
        c.drawBitmap(src, side.toFloat(), top.toFloat(), null)
        if (style == 4) {
            paint.color = 0xFFEDEDED.toInt()
            val hs = top * 0.45f; var x = hs
            while (x < w - hs) { c.drawRoundRect(x, (top - hs) / 2f, x + hs, (top + hs) / 2f, hs / 4, hs / 4, paint); c.drawRoundRect(x, h - top + (top - hs) / 2f, x + hs, h - top + (top + hs) / 2f, hs / 4, hs / 4, paint); x += hs * 2f }
        }
        if (style == 5) {
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = max(2f, th / 4f)
            paint.color = 0xFF22D3EE.toInt(); c.drawRect(th / 2f, th / 2f, w - th / 2f, h - th / 2f, paint)
            paint.color = 0xFF8B5CF6.toInt(); c.drawRect(th.toFloat(), th.toFloat(), w - th.toFloat(), h - th.toFloat(), paint)
        }
        return out
    }

    fun text(src: Bitmap, txt: String, size: Int, xPct: Int, yPct: Int, color: Int): Bitmap {
        if (txt.isBlank()) return src
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val c = android.graphics.Canvas(out)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = out.width * (0.03f + 0.12f * size / 100f)
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            setShadowLayer(textSize * 0.08f, 0f, textSize * 0.04f, 0xCC000000.toInt())
        }
        var y = out.height * yPct / 100f
        val lines = txt.split("\n")
        for (ln in lines) { c.drawText(ln, out.width * xPct / 100f, y, p); y += p.textSize * 1.2f }
        return out
    }

    /** Magic-wand background removal: floods from the tapped points over similar colours. Works on plain backgrounds only. */
    fun removeBg(src: Bitmap, seeds: List<PointF>, tol: Int): Bitmap {
        val w = src.width; val h = src.height; val p = px(src)
        val gone = BooleanArray(w * h)
        val queue = IntArray(w * h)
        val t2 = tol * tol
        for (s in seeds) {
            val sx = (s.x * w).toInt().coerceIn(0, w - 1); val sy = (s.y * h).toInt().coerceIn(0, h - 1)
            val sc = p[sy * w + sx]
            val sr = (sc shr 16) and 255; val sg = (sc shr 8) and 255; val sb = sc and 255
            if (gone[sy * w + sx]) continue
            var qh = 0; var qt = 0
            queue[qt++] = sy * w + sx; gone[sy * w + sx] = true
            while (qh < qt) {
                val i = queue[qh++]; val x = i % w; val y = i / w
                for (k in 0..3) {
                    val nx = x + (if (k == 0) 1 else if (k == 1) -1 else 0); val ny = y + (if (k == 2) 1 else if (k == 3) -1 else 0)
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val j = ny * w + nx
                    if (gone[j]) continue
                    val c = p[j]
                    val dr = ((c shr 16) and 255) - sr; val dg = ((c shr 8) and 255) - sg; val db = (c and 255) - sb
                    if (dr * dr + dg * dg + db * db <= t2) { gone[j] = true; queue[qt++] = j }
                }
            }
        }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (gone[i]) { p[i] = p[i] and 0x00FFFFFF; continue }
            val edge = (x > 0 && gone[i - 1]) || (x < w - 1 && gone[i + 1]) || (y > 0 && gone[i - w]) || (y < h - 1 && gone[i + w])
            if (edge) p[i] = (p[i] and 0x00FFFFFF) or (0x99 shl 24)
        }
        return bmp(p, w, h)
    }
}
