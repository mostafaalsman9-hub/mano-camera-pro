package com.mano.camerapro

import android.graphics.Bitmap

/** One-tap "ready" look: a filter plus optional enhancement steps. */
data class Preset(
    val icon: String, val word: String, val filter: String? = null, val fs: Int = 100,
    val auto: Float = 0f, val sharp: Float = 0f, val skin: Float = 0f, val hdr: Float = 0f,
    val dn: Float = 0f, val shadow: Float = 0f, val face: Float = 0f, val light: Float = 0f
) {
    fun apply(src: Bitmap): Bitmap {
        var b = src
        if (auto > 0f) b = Ops.autoEnhance(b, auto)
        if (light > 0f) b = Ops.lightCorrection(b, light)
        if (hdr > 0f) b = Ops.hdr(b, hdr)
        if (shadow > 0f) b = Ops.shadowRecovery(b, shadow)
        if (dn > 0f) b = Ops.denoise(b, dn)
        if (skin > 0f) b = Ops.skinSmooth(b, skin)
        if (face > 0f) b = Ops.faceEnhance(b, face) ?: b
        if (filter != null) Filters.all.firstOrNull { it.name == filter }?.let { b = Filters.apply(b, it, fs) }
        if (sharp > 0f) b = Ops.sharpen(b, sharp)
        return b
    }

    companion object {
        val all = listOf(
            Preset("✨", "تلقائي", auto = 1f),
            Preset("🤳", "سيلفي", "ناعم", 70, skin = 0.7f, face = 0.5f, light = 0.4f),
            Preset("🌅", "غروب", "غروب", 80, hdr = 0.4f, sharp = 0.3f),
            Preset("🎬", "سينما", "تيل وبرتقالي", 85, sharp = 0.3f),
            Preset("🍔", "أكل", "ألوان غنية", 80, sharp = 0.5f, light = 0.4f),
            Preset("🌿", "طبيعة", "غابة", 90, hdr = 0.5f, sharp = 0.4f),
            Preset("🌃", "ليل", "ليل أزرق", 80, dn = 0.5f, shadow = 0.6f),
            Preset("🏙", "مدينة", "مدينة", 85, hdr = 0.5f),
            Preset("🏖", "صيف", "ربيع", 75, hdr = 0.3f),
            Preset("❄", "شتاء", "جليدي", 85, light = 0.3f),
            Preset("📼", "ريترو", "بولارويد", 90),
            Preset("🖤", "نوار", "نوار مظلم", 90),
            Preset("💎", "فخم", "ستوديو", 80, sharp = 0.4f, skin = 0.3f),
            Preset("🌸", "وردي", "حلم", 80, skin = 0.4f),
            Preset("☀", "مشرق", "إشراقة", 80, shadow = 0.3f),
            Preset("🎞", "فيلم", "فيلم قديم", 85),
            Preset("🌊", "بحر", "محيط", 85, hdr = 0.3f),
            Preset("🏜", "صحراء", "صحراء", 85, sharp = 0.3f),
            Preset("📷", "برو", "مجلات", 80, hdr = 0.4f, sharp = 0.4f, dn = 0.2f),
            Preset("🕶", "درامي", "دراما", 85),
            Preset("🍂", "خريف", "ذهبي", 80, hdr = 0.3f),
            Preset("🔥", "حيوي", "ألوان غنية", 100, sharp = 0.3f),
            Preset("🌙", "هادئ", "دافئ هادئ", 90),
            Preset("🪩", "نيون", "نيون", 80)
        )
    }
}
