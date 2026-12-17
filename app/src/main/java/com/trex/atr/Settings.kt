package com.trex.atr

import android.content.Context

data class Settings(
    val source: Source = Source.YAHOO,
    val oandaToken: String = "",
    val oandaPractice: Boolean = true,   // true = حساب دمو، false = حساب واقعی
    val goldDigits: Int = 2,             // تعداد رقم اعشار XAUUSD در بروکر شما
    val dowDigits: Int = 1               // تعداد رقم اعشار داوجونز در بروکر شما
)

object SettingsStore {
    private const val PREFS = "trex_atr"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): Settings {
        val p = prefs(ctx)
        return Settings(
            source = runCatching { Source.valueOf(p.getString("source", Source.YAHOO.name)!!) }
                .getOrDefault(Source.YAHOO),
            oandaToken = p.getString("token", "") ?: "",
            oandaPractice = p.getBoolean("practice", true),
            goldDigits = p.getInt("goldDigits", 2),
            dowDigits = p.getInt("dowDigits", 1)
        )
    }

    fun save(ctx: Context, s: Settings) {
        prefs(ctx).edit()
            .putString("source", s.source.name)
            .putString("token", s.oandaToken)
            .putBoolean("practice", s.oandaPractice)
            .putInt("goldDigits", s.goldDigits)
            .putInt("dowDigits", s.dowDigits)
            .apply()
    }

    fun lastSymbol(ctx: Context): Symbol =
        runCatching { Symbol.valueOf(prefs(ctx).getString("symbol", Symbol.GOLD.name)!!) }
            .getOrDefault(Symbol.GOLD)

    fun lastTf(ctx: Context): Tf =
        runCatching { Tf.valueOf(prefs(ctx).getString("tf", Tf.M5.name)!!) }
            .getOrDefault(Tf.M5)

    fun saveSelection(ctx: Context, symbol: Symbol, tf: Tf) {
        prefs(ctx).edit()
            .putString("symbol", symbol.name)
            .putString("tf", tf.name)
            .apply()
    }
}
