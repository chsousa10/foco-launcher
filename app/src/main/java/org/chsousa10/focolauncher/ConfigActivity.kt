package org.chsousa10.focolauncher

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** Lista de todos os apps: marque os que devem ficar ocultos. Só abre a partir da tela já desbloqueada. */
class ConfigActivity : Activity() {

    private var openingChild = false
    private lateinit var counter: TextView
    private var apps: List<AppEntry> = emptyList()
    private var hidden: MutableSet<String> = mutableSetOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        apps = Apps.all(this)
        hidden = Apps.hidden(this).toMutableSet()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Foco.BG)
            setPadding(dp(24), dp(48), dp(24), dp(20))
        }
        col.addView(label("CONFIGURAR", 30f, Foco.TEXT, Foco.BLACK_FONT))
        col.addView(label("APPS OCULTOS", 30f, Foco.RED, Foco.BLACK_FONT))
        col.addView(redBar())
        counter = label("", 14f, Foco.GRAY)
        col.addView(counter)

        val list = ListView(this).apply {
            divider = null
            selector = android.graphics.drawable.ColorDrawable(0)
            adapter = RowAdapter()
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(12)
            }
        }
        col.addView(list)

        col.addView(focoButton("Alterar PIN", filled = false) {
            openingChild = true
            startActivity(Intent(this, HiddenActivity::class.java).putExtra(HiddenActivity.EXTRA_CHANGE_PIN, true))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        })
        col.addView(focoButton("Pronto") { finish() }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        })

        setContentView(col)
        updateCounter()
    }

    override fun onResume() {
        super.onResume()
        openingChild = false
    }

    override fun onStop() {
        super.onStop()
        if (!openingChild) finish()
    }

    private fun updateCounter() {
        val n = apps.count { it.pkg in hidden }
        counter.text = if (n == 1) "1 app oculto" else "$n apps ocultos"
    }

    private fun toggle(app: AppEntry, hide: Boolean) {
        if (hide) hidden.add(app.pkg) else hidden.remove(app.pkg)
        Apps.setHidden(this, app.pkg, hide)
        updateCounter()
    }

    private inner class RowAdapter : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(position: Int) = apps[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val ctx = this@ConfigActivity
            val row = (convertView as? LinearLayout) ?: LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(8))
                addView(ImageView(ctx).apply { layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)) })
                addView(label("", 16f, Foco.TEXT).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(14)
                    }
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                })
                addView(CheckBox(ctx).apply {
                    buttonTintList = ColorStateList(
                        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                        intArrayOf(Foco.RED, Foco.GRAY)
                    )
                    isClickable = false
                    isFocusable = false
                })
            }
            val app = apps[position]
            (row.getChildAt(0) as ImageView).setImageDrawable(app.icon)
            (row.getChildAt(1) as TextView).text = app.label
            val box = row.getChildAt(2) as CheckBox
            box.isChecked = app.pkg in hidden
            row.setOnClickListener {
                val newState = app.pkg !in hidden
                box.isChecked = newState
                toggle(app, newState)
            }
            return row
        }
    }
}
