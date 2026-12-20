package org.chsousa10.focolauncher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.GridView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Tela de apps ocultos. Sempre pede o PIN; ao sair dela, tranca de novo.
 * Também é usada para criar o PIN (primeira vez) e para trocar o PIN.
 */
class HiddenActivity : Activity() {

    companion object {
        const val EXTRA_CHANGE_PIN = "change_pin"
        private const val PIN_LEN = 4
    }

    private enum class Mode { CREATE, CONFIRM, ENTER, UNLOCKED }

    private var mode = Mode.ENTER
    private var typed = ""
    private var firstPin = ""
    private var changingPin = false
    private var goingToConfig = false

    private lateinit var container: FrameLayout
    private var title: TextView? = null
    private var subtitle: TextView? = null
    private var dots: TextView? = null
    private var hiddenAdapter: AppGridAdapter? = null

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = FrameLayout(this).apply { setBackgroundColor(Foco.BG) }
        setContentView(container)

        changingPin = intent.getBooleanExtra(EXTRA_CHANGE_PIN, false)
        mode = if (changingPin || !Pin.isSet(this)) Mode.CREATE else Mode.ENTER
        showPinScreen()
    }

    override fun onResume() {
        super.onResume()
        goingToConfig = false
        if (mode == Mode.UNLOCKED) reloadHidden()
    }

    override fun onStop() {
        super.onStop()
        // Saiu da tela (abriu um app, apertou início, apagou a tela): tranca de novo.
        if (!goingToConfig) finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------------- Tela do PIN ----------------

    private fun showPinScreen() {
        container.removeAllViews()
        typed = ""

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(32), dp(72), dp(32), dp(32))
        }

        title = label("", 30f, Foco.TEXT, Foco.BLACK_FONT).apply { gravity = Gravity.CENTER }
        col.addView(title)
        col.addView(redBar().apply {
            (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER_HORIZONTAL
        })
        subtitle = label("", 15f, Foco.GRAY).apply { gravity = Gravity.CENTER }
        col.addView(subtitle)

        dots = label("", 34f, Foco.RED, Foco.BLACK_FONT).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.4f
            setPadding(0, dp(28), 0, dp(28))
        }
        col.addView(dots)
        col.addView(keypad())

        container.addView(col)
        updatePinTexts()
    }

    private fun updatePinTexts() {
        when (mode) {
            Mode.CREATE -> {
                title?.text = if (changingPin) "NOVO PIN" else "CRIE SEU PIN"
                subtitle?.text = "4 números para abrir os apps ocultos."
            }
            Mode.CONFIRM -> {
                title?.text = "CONFIRME O PIN"
                subtitle?.text = "Digite os mesmos 4 números de novo."
            }
            else -> {
                title?.text = "APPS OCULTOS"
                val lock = Pin.lockRemaining(this)
                subtitle?.text = if (lock > 0) "Muitas tentativas. Espere ${lock / 1000 + 1}s."
                else "Digite seu PIN."
            }
        }
        dots?.text = "●".repeat(typed.length) + "○".repeat(PIN_LEN - typed.length)
    }

    private fun keypad(): View {
        val grid = GridLayout(this).apply { columnCount = 3 }
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "←", "0", "OK")
        for (k in keys) {
            val key = label(k, 26f, if (k == "OK") Foco.RED else Foco.TEXT, Foco.BLACK_FONT).apply {
                gravity = Gravity.CENTER
                setBackgroundColor(Foco.SURFACE)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(84); height = dp(70)
                    setMargins(dp(5), dp(5), dp(5), dp(5))
                }
                setOnClickListener { onKey(k) }
            }
            grid.addView(key)
        }
        return grid
    }

    private fun onKey(k: String) {
        if (mode == Mode.ENTER && Pin.lockRemaining(this) > 0) {
            updatePinTexts(); return
        }
        when (k) {
            "←" -> typed = typed.dropLast(1)
            "OK" -> { submit(); return }
            else -> if (typed.length < PIN_LEN) typed += k
        }
        updatePinTexts()
        if (typed.length == PIN_LEN) submit()
    }

    private fun submit() {
        if (typed.length < PIN_LEN) return
        when (mode) {
            Mode.CREATE -> {
                firstPin = typed; typed = ""; mode = Mode.CONFIRM
                updatePinTexts()
            }
            Mode.CONFIRM -> {
                if (typed == firstPin) {
                    Pin.set(this, typed)
                    if (changingPin) {
                        android.widget.Toast.makeText(this, "PIN alterado", android.widget.Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        unlock()
                    }
                } else {
                    typed = ""; firstPin = ""; mode = Mode.CREATE
                    updatePinTexts()
                    subtitle?.text = "Os PINs não batem. Comece de novo."
                }
            }
            Mode.ENTER -> {
                if (Pin.check(this, typed)) {
                    unlock()
                } else {
                    typed = ""
                    updatePinTexts()
                    if (Pin.lockRemaining(this) == 0L) subtitle?.text = "PIN errado."
                    else tickLock()
                }
            }
            Mode.UNLOCKED -> {}
        }
    }

    private fun tickLock() {
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (mode != Mode.ENTER) return
                updatePinTexts()
                if (Pin.lockRemaining(this@HiddenActivity) > 0) handler.postDelayed(this, 1000)
            }
        }, 1000)
    }

    // ---------------- Apps ocultos ----------------

    private fun unlock() {
        mode = Mode.UNLOCKED
        container.removeAllViews()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(48), dp(24), dp(20))
        }
        col.addView(label("APPS OCULTOS", 30f, Foco.TEXT, Foco.BLACK_FONT))
        col.addView(redBar())

        val empty = label("Nenhum app oculto ainda. Toque em configurar para escolher.", 15f, Foco.GRAY)
        col.addView(empty)

        val adapter = AppGridAdapter(this, emptyList())
        hiddenAdapter = adapter
        val grid = GridView(this).apply {
            numColumns = 4
            verticalSpacing = dp(10)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            selector = android.graphics.drawable.ColorDrawable(0)
            this.adapter = adapter
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setOnItemClickListener { _, _, pos, _ -> Apps.launch(this@HiddenActivity, adapter.items[pos]) }
            setOnItemLongClickListener { _, _, pos, _ ->
                val app = adapter.items[pos]
                Apps.setHidden(this@HiddenActivity, app.pkg, false)
                android.widget.Toast.makeText(this@HiddenActivity, "${app.label} voltou para a tela inicial", android.widget.Toast.LENGTH_SHORT).show()
                reloadHidden(); true
            }
        }
        col.addView(grid)

        col.addView(focoButton("Configurar apps ocultos") {
            goingToConfig = true
            startActivity(Intent(this, ConfigActivity::class.java))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        })

        container.addView(col)
        empty.tag = "empty"
        reloadHidden()
    }

    private fun reloadHidden() {
        val adapter = hiddenAdapter ?: return
        val hidden = Apps.hidden(this)
        adapter.items = Apps.all(this).filter { it.pkg in hidden }
        adapter.notifyDataSetChanged()
        container.findViewWithTag<View>("empty")?.visibility =
            if (adapter.items.isEmpty()) View.VISIBLE else View.GONE
    }
}
