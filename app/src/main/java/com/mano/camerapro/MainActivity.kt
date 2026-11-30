package com.mano.camerapro

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) startActivity(Intent(this, EnhanceActivity::class.java).setData(uri))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = grad(Color.parseColor("#0E0A24"), C.BG, 0, false)
            setPadding(dp(22), dp(48), dp(22), dp(24))
        }
        root.addView(label("MANO", 15f, C.CYAN, true).apply { letterSpacing = 0.4f })
        root.addView(label("CAMERA PRO", 34f, C.TEXT, true).apply { letterSpacing = 0.06f })
        root.addView(label("كاميرا احترافية ومحسّن صور، شغالين بدون إنترنت وبدون إعلانات", 14f, C.MUTED).apply {
            setPadding(0, dp(6), 0, dp(26))
        })
        root.addView(card("📷", "PRO CAMERA", "تحكم يدوي: ISO، سرعة الغالق، فوكس، توازن أبيض، تعريض، مؤقت وشبكة", C.PURPLE, C.BLUE) {
            startActivity(Intent(this, CameraActivity::class.java))
        })
        root.addView(card("✨", "PHOTO ENHANCER", "46 فلتر بقوة 0-100%، تحسين وحدة وتقليل تشويش، HDR، قص وتعديل", C.BLUE, C.CYAN) {
            picker.launch("image/*")
        })
        root.addView(View(this), lp(MATCH, 0, 1f))
        root.addView(label("كل المعالجة على الجهاز نفسه. الصور بتتحفظ في Pictures/ManoCamera.", 12f, C.MUTED).apply { gravity = Gravity.CENTER })
        setContentView(root)
    }

    private fun card(icon: String, title: String, desc: String, c1: Int, c2: Int, onClick: () -> Unit): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = grad(c1, c2, 26)
            elevation = dp(8).toFloat()
            setOnClickListener { onClick() }
        }
        box.addView(label(icon, 38f))
        box.addView(label(title, 22f, Color.WHITE, true).apply { setPadding(0, dp(8), 0, dp(4)); letterSpacing = 0.05f })
        box.addView(label(desc, 13f, Color.parseColor("#E8E4FF")))
        return box.also { it.layoutParams = lp(MATCH, WRAP).apply { bottomMargin = dp(16) } }
    }
}
