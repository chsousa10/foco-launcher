package org.chsousa10.focolauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.GridView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

/**
 * Tela inicial: mostra só os apps que não estão ocultos.
 * Movimento de pinça (abrindo os dedos) abre a tela de apps ocultos, protegida por PIN.
 */
class MainActivity : Activity() {

    private lateinit var grid: GridView
    private lateinit var adapter: AppGridAdapter
    private lateinit var defaultBanner: TextView
    private lateinit var scaleDetector: ScaleGestureDetector

    private var pinchScale = 1f
    private var pinchTriggered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Foco.BG)
            setPadding(dp(24), dp(48), dp(24), dp(12))
        }

        // Relógio e data, no estilo Foco
        root.addView(TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            setTextColor(Foco.TEXT)
            textSize = 64f
            typeface = Foco.BLACK_FONT
            includeFontPadding = false
        })
        root.addView(TextClock(this).apply {
            format24Hour = "EEEE, d 'de' MMMM"
            format12Hour = "EEEE, d 'de' MMMM"
            setTextColor(Foco.GRAY)
            textSize = 16f
            typeface = Foco.CONDENSED
        })
        root.addView(redBar())

        defaultBanner = label("TOQUE AQUI PARA DEFINIR COMO TELA INICIAL", 13f, Foco.RED, Foco.BLACK_FONT).apply {
            setPadding(0, dp(4), 0, dp(14))
            setOnClickListener { openHomeSettings() }
        }
        root.addView(defaultBanner)

        adapter = AppGridAdapter(this, emptyList())
        grid = GridView(this).apply {
            numColumns = 4
            verticalSpacing = dp(10)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            isVerticalScrollBarEnabled = false
            selector = android.graphics.drawable.ColorDrawable(0)
            this.adapter = this@MainActivity.adapter
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setOnItemClickListener { _, _, pos, _ -> Apps.launch(this@MainActivity, this@MainActivity.adapter.items[pos]) }
            setOnItemLongClickListener { _, _, pos, _ ->
                showAppMenu(this@MainActivity.adapter.items[pos]); true
            }
        }
        root.addView(grid)

        setContentView(root)

        scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                pinchScale = 1f
                pinchTriggered = false
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                pinchScale *= detector.scaleFactor
                if (!pinchTriggered && pinchScale > 1.6f) {
                    pinchTriggered = true
                    openHidden()
                }
                return true
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(ev)
        // Com dois dedos na tela, o gesto é da pinça: não rola a grade nem abre app.
        if (ev.pointerCount > 1 || scaleDetector.isInProgress) {
            if (ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
            }
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        reload()
        defaultBanner.visibility = if (isDefaultLauncher()) View.GONE else View.VISIBLE
    }

    @Deprecated("Tela inicial: o botão voltar não faz nada")
    override fun onBackPressed() {
        // Tela inicial não fecha.
    }

    private fun reload() {
        val hidden = Apps.hidden(this)
        adapter.items = Apps.all(this).filter { it.pkg !in hidden }
        adapter.notifyDataSetChanged()
    }

    private fun openHidden() {
        startActivity(Intent(this, HiddenActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun showAppMenu(app: AppEntry) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(app.label)
            .setItems(arrayOf("Ocultar app", "Informações do app")) { _, which ->
                when (which) {
                    0 -> {
                        Apps.setHidden(this, app.pkg, true)
                        reload()
                        val msg = if (Pin.isSet(this)) "${app.label} foi para os apps ocultos"
                        else "${app.label} oculto. Faça a pinça para criar seu PIN."
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                    1 -> startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                    )
                }
            }
            .show()
    }

    private fun isDefaultLauncher(): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == packageName
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
