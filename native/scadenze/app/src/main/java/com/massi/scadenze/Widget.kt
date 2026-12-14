package com.massi.scadenze

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/* Riquadro sulla schermata Home: prossime 4 scadenze e quanto pagare nei prossimi 30 giorni. */
class Widget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        Store.init(c)
        aggiorna(c)
    }

    companion object {
        fun aggiorna(c: Context) {
            try {
                val m = AppWidgetManager.getInstance(c)
                val ids = m.getAppWidgetIds(ComponentName(c, Widget::class.java))
                if (ids.isEmpty()) return
                val rv = RemoteViews(c.packageName, R.layout.widget)
                val l = Store.ordinate().take(4)
                val righe = listOf(R.id.w_r1, R.id.w_r2, R.id.w_r3, R.id.w_r4)
                righe.forEachIndexed { i, r ->
                    val v = l.getOrNull(i)
                    if (v == null) rv.setTextViewText(r, if (i == 0 && l.isEmpty()) "Nessuna scadenza" else "")
                    else {
                        val (col, t) = stato(v)
                        rv.setTextViewText(r, "${CAT[v.cat]?.first ?: "📌"} ${v.nome} · $t${if (v.imp > 0) " · " + euro(v.imp) else ""}")
                        rv.setTextColor(r, when (col) { 'r' -> 0xFFFF7A66.toInt(); 'g' -> 0xFFF2BD4B.toInt(); else -> 0xFFEEF0F3.toInt() })
                    }
                }
                rv.setTextViewText(R.id.w_tot, "30 gg: " + euro(Store.totali().second))
                val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                rv.setOnClickPendingIntent(R.id.w_root, pi)
                m.updateAppWidget(ids, rv)
            } catch (_: Exception) {}
        }
    }
}
