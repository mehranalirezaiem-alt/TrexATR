package com.trex.atr

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * پیاده‌سازی دقیق اندیکاتور TrexATR.mq4 (با ATRIndex = 0، یعنی کندل در حال تشکیل).
 *
 * لیست کندل‌ها باید از جدیدترین به قدیمی‌ترین مرتب باشد (candles[0] = کندل فعلی)،
 * دقیقاً مثل اندیس‌گذاری سری‌های زمانی در MT4.
 */
object TrexAtr {
    private const val MONTHLY_PERIOD = 55
    private const val LONGEST_PERIOD = 264

    /** حداقل تعداد کندل لازم: دوره + ۱ (چون Close کندل قبلی هم لازم است). */
    fun requiredCandles(monthly: Boolean): Int =
        (if (monthly) MONTHLY_PERIOD else LONGEST_PERIOD) + 1

    /** معادل NormalizeDouble در MQL4. */
    fun normalize(v: Double, digits: Int): Double =
        if (v.isNaN() || v.isInfinite()) v
        else BigDecimal(v).setScale(digits, RoundingMode.HALF_UP).toDouble()

    /** معادل CalculateATR(period, index = 0, timeframe) در اندیکاتور. */
    fun calculateAtr(candles: List<Candle>, period: Int, digits: Int): Double {
        var trSum = 0.0
        for (i in 0 until period) {
            val c = candles[i]
            // در اندیکاتور: برای i == 0 از Close خود کندل، و برای بقیه از Close کندل قبلی (i + 1)
            val closePrev = if (i == 0) c.close else candles[i + 1].close
            val tr = max(
                c.high - c.low,
                max(abs(c.high - closePrev), abs(c.low - closePrev))
            )
            trSum += tr
        }
        return normalize(trSum / period, digits)
    }

    /** معادل TrexATR(period, index). */
    fun trexAtr(candles: List<Candle>, monthly: Boolean, digits: Int): Double {
        if (monthly) {
            return calculateAtr(candles, MONTHLY_PERIOD, digits)
        }
        val atr264 = calculateAtr(candles, 264, digits) * 8
        val atr132 = calculateAtr(candles, 132, digits) * 5
        val atr66 = calculateAtr(candles, 66, digits) * 3
        val atr21 = calculateAtr(candles, 21, digits) * 2
        val atr10 = calculateAtr(candles, 10, digits)
        val atr5 = calculateAtr(candles, 5, digits)

        return normalize((atr5 + atr10 + atr21 + atr66 + atr132 + atr264) / 20.0, digits)
    }

    /** عددی که روی چارت نمایش داده می‌شود: ×۱۰ و گرد به بالا. */
    fun displayValue(candles: List<Candle>, monthly: Boolean, digits: Int): Long =
        ceil(trexAtr(candles, monthly, digits) * 10.0).toLong()
}
