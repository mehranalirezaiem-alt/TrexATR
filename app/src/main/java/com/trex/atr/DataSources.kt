package com.trex.atr

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** درخواست HTTP ساده بدون کتابخانه اضافه. */
object Http {
    fun get(url: String, headers: Map<String, String> = emptyMap()): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.requestMethod = "GET"
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            if (code in 200..299) {
                return conn.inputStream.bufferedReader().use { it.readText() }
            }
            when (code) {
                401, 403 -> throw DataException("دسترسی رد شد (کد $code). توکن یا محدودیت منطقه‌ای را بررسی کنید.")
                404 -> throw DataException("نماد یا آدرس پیدا نشد (کد 404).")
                429 -> throw DataException("تعداد درخواست‌ها زیاد است (کد 429). کمی صبر کنید.")
                else -> throw DataException("خطای سرور (کد $code).")
            }
        } finally {
            conn.disconnect()
        }
    }
}

/** خروجی همه منابع: لیست کندل‌ها از جدیدترین به قدیمی‌ترین. */
object Oanda {
    fun candles(symbol: Symbol, tf: Tf, s: Settings): List<Candle> {
        if (s.oandaToken.isBlank()) {
            throw DataException("توکن OANDA وارد نشده. از ⚙ تنظیمات وارد کنید یا منبع را Yahoo بگذارید.")
        }
        val host = if (s.oandaPractice) "api-fxpractice.oanda.com" else "api-fxtrade.oanda.com"
        val count = if (tf.isMonthly) 70 else 300
        // price=B یعنی کندل‌های Bid، مثل چارت پیش‌فرض متاتریدر
        val url = "https://$host/v3/instruments/${symbol.oanda}/candles" +
            "?price=B&granularity=${tf.oanda}&count=$count"
        val body = Http.get(
            url,
            mapOf(
                "Authorization" to "Bearer ${s.oandaToken.trim()}",
                "Accept-Datetime-Format" to "RFC3339"
            )
        )
        val arr = JSONObject(body).getJSONArray("candles")
        val out = ArrayList<Candle>(arr.length())
        // پاسخ OANDA از قدیمی به جدید است؛ برعکس می‌کنیم. کندل ناقص (فعلی) هم شامل است.
        for (i in arr.length() - 1 downTo 0) {
            val bid = arr.getJSONObject(i).getJSONObject("bid")
            out.add(
                Candle(
                    high = bid.getString("h").toDouble(),
                    low = bid.getString("l").toDouble(),
                    close = bid.getString("c").toDouble()
                )
            )
        }
        return out
    }
}

object Yahoo {
    private class Bar(val ts: Long, val high: Double, val low: Double, val close: Double)

    fun candles(symbol: Symbol, tf: Tf): List<Candle> {
        val sym = URLEncoder.encode(symbol.yahoo, "UTF-8")
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$sym" +
            "?interval=${tf.yahooInterval}&range=${tf.yahooRange}&includePrePost=false"
        val body = Http.get(url, mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 14) TrexATR/1.0"))

        val result = JSONObject(body).getJSONObject("chart").optJSONArray("result")
        if (result == null || result.length() == 0) {
            throw DataException("Yahoo داده‌ای برای این نماد برنگرداند.")
        }
        val r = result.getJSONObject(0)
        val ts = r.optJSONArray("timestamp") ?: throw DataException("Yahoo داده‌ای برای این بازه ندارد.")
        val q = r.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
        val highs = q.getJSONArray("high")
        val lows = q.getJSONArray("low")
        val closes = q.getJSONArray("close")

        // ترتیب صعودی (قدیمی → جدید)؛ ردیف‌های null حذف می‌شوند
        val bars = ArrayList<Bar>(ts.length())
        for (i in 0 until ts.length()) {
            if (highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
            bars.add(Bar(ts.getLong(i), highs.getDouble(i), lows.getDouble(i), closes.getDouble(i)))
        }

        val merged = if (tf.aggregateH4) aggregateH4(bars) else bars
        val out = ArrayList<Candle>(merged.size)
        for (i in merged.size - 1 downTo 0) {
            val b = merged[i]
            out.add(Candle(b.high, b.low, b.close))
        }
        return out
    }

    /** ساخت H4 از کندل‌های H1؛ مرز کندل‌ها نسبت به ساعت ۱۷:۰۰ نیویورک (مثل OANDA و اکثر بروکرها). */
    private fun aggregateH4(bars: List<Bar>): List<Bar> {
        val ny = ZoneId.of("America/New_York")
        val out = ArrayList<Bar>()
        var curKey = Long.MIN_VALUE
        var hi = 0.0
        var lo = 0.0
        var cl = 0.0
        var t0 = 0L
        for (b in bars) {
            val offset = ny.rules.getOffset(Instant.ofEpochSecond(b.ts)).totalSeconds
            val shifted = b.ts + offset - 17 * 3600
            val key = Math.floorDiv(shifted, 4 * 3600L)
            if (key != curKey) {
                if (curKey != Long.MIN_VALUE) out.add(Bar(t0, hi, lo, cl))
                curKey = key
                t0 = b.ts
                hi = b.high
                lo = b.low
            } else {
                if (b.high > hi) hi = b.high
                if (b.low < lo) lo = b.low
            }
            cl = b.close
        }
        if (curKey != Long.MIN_VALUE) out.add(Bar(t0, hi, lo, cl))
        return out
    }
}

object Repository {
    /** عدد نهایی اندیکاتور را برای نماد و تایم‌فریم انتخاب‌شده حساب می‌کند. */
    fun compute(symbol: Symbol, tf: Tf, s: Settings): Long {
        val candles = when (s.source) {
            Source.OANDA -> Oanda.candles(symbol, tf, s)
            Source.YAHOO -> Yahoo.candles(symbol, tf)
        }
        val need = TrexAtr.requiredCandles(tf.isMonthly)
        if (candles.size < need) {
            throw DataException(
                String.format(Locale.US, "تاریخچه کافی نیست (%d کندل از %d).", candles.size, need)
            )
        }
        val digits = if (symbol == Symbol.GOLD) s.goldDigits else s.dowDigits
        return TrexAtr.displayValue(candles, tf.isMonthly, digits)
    }
}
