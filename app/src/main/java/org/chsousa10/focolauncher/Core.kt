package org.chsousa10.focolauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

// ---------- Cores e estilo Foco ----------
object Foco {
    val BG = Color.parseColor("#000000")
    val SURFACE = Color.parseColor("#111111")
    val RED = Color.parseColor("#E10600")
    val TEXT = Color.parseColor("#F2F2F2")
    val GRAY = Color.parseColor("#8A8A8A")
    val BLACK_FONT: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    val CONDENSED: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
}

fun Context.dp(v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

fun Context.label(text: String, sizeSp: Float, color: Int = Foco.TEXT, face: Typeface = Foco.CONDENSED): TextView =
    TextView(this).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        typeface = face
    }

fun Context.redBar(): View = View(this).apply {
    setBackgroundColor(Foco.RED)
    layoutParams = LinearLayout.LayoutParams(dp(48), dp(4)).apply { topMargin = dp(10); bottomMargin = dp(18) }
}

/** Botão no estilo Foco: bloco vermelho com texto em caixa alta. */
fun Context.focoButton(text: String, filled: Boolean = true, onClick: () -> Unit): TextView =
    label(text.uppercase(Locale.ROOT), 15f, if (filled) Color.WHITE else Foco.RED, Foco.BLACK_FONT).apply {
        gravity = Gravity.CENTER
        letterSpacing = 0.08f
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = GradientDrawable().apply {
            setColor(if (filled) Foco.RED else Color.TRANSPARENT)
            if (!filled) setStroke(dp(2), Foco.RED)
        }
        setOnClickListener { onClick() }
    }

// ---------- Apps instalados ----------
data class AppEntry(val label: String, val component: ComponentName, val icon: Drawable) {
    val pkg: String get() = component.packageName
}

object Apps {
    private const val PREFS = "foco_launcher"
    private const val KEY_HIDDEN = "hidden"

    fun all(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map {
                AppEntry(
                    it.loadLabel(pm).toString(),
                    ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                    it.loadIcon(pm)
                )
            }
            .distinctBy { it.component.flattenToString() }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    fun hidden(ctx: Context): Set<String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY_HIDDEN, emptySet())!!.toSet()

    fun setHidden(ctx: Context, pkg: String, hide: Boolean) {
        val set = hidden(ctx).toMutableSet()
        if (hide) set.add(pkg) else set.remove(pkg)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY_HIDDEN, set).apply()
    }

    fun launch(ctx: Context, app: AppEntry) {
        val i = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            ctx.startActivity(i)
        } catch (e: Exception) {
            android.widget.Toast.makeText(ctx, "Não foi possível abrir ${app.label}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

// ---------- PIN ----------
object Pin {
    private const val PREFS = "foco_pin"
    private const val MAX_TRIES = 5
    private const val LOCK_MS = 60_000L

    private fun p(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isSet(ctx: Context) = p(ctx).contains("hash")

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun set(ctx: Context, pin: String) {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = bytes.joinToString("") { "%02x".format(it) }
        p(ctx).edit().putString("salt", salt).putString("hash", hash(salt, pin)).putInt("fails", 0).apply()
    }

    /** Milissegundos restantes de bloqueio por tentativas erradas (0 = liberado). */
    fun lockRemaining(ctx: Context): Long =
        (p(ctx).getLong("lockedUntil", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    fun check(ctx: Context, pin: String): Boolean {
        val prefs = p(ctx)
        val ok = hash(prefs.getString("salt", "")!!, pin) == prefs.getString("hash", null)
        if (ok) {
            prefs.edit().putInt("fails", 0).apply()
        } else {
            val fails = prefs.getInt("fails", 0) + 1
            val e = prefs.edit().putInt("fails", fails)
            if (fails >= MAX_TRIES) {
                e.putInt("fails", 0).putLong("lockedUntil", System.currentTimeMillis() + LOCK_MS)
            }
            e.apply()
        }
        return ok
    }
}

// ---------- Grade de apps ----------
class AppGridAdapter(
    private val ctx: Context,
    var items: List<AppEntry>,
) : BaseAdapter() {
    override fun getCount() = items.size
    override fun getItem(position: Int) = items[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val cell = (convertView as? LinearLayout) ?: LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, ctx.dp(8), 0, ctx.dp(8))
            addView(ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52))
            })
            addView(ctx.label("", 12f, Foco.TEXT).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(ctx.dp(4), ctx.dp(6), ctx.dp(4), 0)
            })
        }
        val app = items[position]
        (cell.getChildAt(0) as ImageView).setImageDrawable(app.icon)
        (cell.getChildAt(1) as TextView).text = app.label
        return cell
    }
}
