package com.trex.atr

/** نمادهای پشتیبانی‌شده. */
enum class Symbol(
    val label: String,   // نام فارسی
    val code: String,    // نام نمایشی
    val oanda: String,   // نماد در OANDA
    val yahoo: String    // نماد در Yahoo Finance
) {
    GOLD("طلا", "XAUUSD", "XAU_USD", "XAUUSD=X"),
    DOW("داوجونز", "DJIUSD", "US30_USD", "^DJI")
}

/** تایم‌فریم‌ها. */
enum class Tf(
    val label: String,
    val oanda: String,          // granularity در OANDA
    val yahooInterval: String,  // interval در Yahoo
    val yahooRange: String,     // range در Yahoo (کافی برای حداقل ۲۶۵ کندل)
    val isMonthly: Boolean = false,
    val aggregateH4: Boolean = false
) {
    M1("M1", "M1", "1m", "2d"),
    M5("M5", "M5", "5m", "5d"),
    M15("M15", "M15", "15m", "1mo"),
    M30("M30", "M30", "30m", "3mo"),
    H1("H1", "H1", "60m", "6mo"),
    H4("H4", "H4", "60m", "1y", aggregateH4 = true),
    D1("D1", "D", "1d", "2y"),
    W1("W1", "W", "1wk", "10y"),
    MN("MN", "M", "1mo", "10y", isMonthly = true)
}

enum class Source(val label: String) {
    YAHOO("Yahoo Finance (بدون ثبت‌نام)"),
    OANDA("OANDA (نیاز به توکن)")
}

/** یک کندل. فقط مقادیر لازم برای ATR. */
data class Candle(val high: Double, val low: Double, val close: Double)

class DataException(message: String) : Exception(message)
