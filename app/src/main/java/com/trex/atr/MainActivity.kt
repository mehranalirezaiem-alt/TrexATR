package com.trex.atr

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

private val Gold = Color(0xFFE0B040)
private val Bg = Color(0xFF0E1116)
private val Panel = Color(0xFF2A3340)
private val Muted = Color(0xFF8B95A5)
private val ErrColor = Color(0xFFFF6B6B)

private const val REFRESH_MS = 5_000L

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold,
                    background = Bg,
                    surface = Color(0xFF1A2029)
                )
            ) {
                // رابط فارسی = راست‌به‌چپ
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TrexApp()
                }
            }
        }
    }
}

@Composable
private fun TrexApp() {
    val ctx: Context = LocalContext.current
    var settings by remember { mutableStateOf(SettingsStore.load(ctx)) }
    var symbol by remember { mutableStateOf(SettingsStore.lastSymbol(ctx)) }
    var tf by remember { mutableStateOf(SettingsStore.lastTf(ctx)) }
    var value by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var updated by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // هر بار نماد، تایم‌فریم یا تنظیمات عوض شود، حلقه از اول شروع می‌شود.
    // وقتی اپ در پس‌زمینه است، حلقه متوقف می‌شود.
    LaunchedEffect(symbol, tf, settings) {
        value = null
        error = null
        updated = null
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    val v = withContext(Dispatchers.IO) { Repository.compute(symbol, tf, settings) }
                    value = v
                    error = null
                    updated = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: DataException) {
                    error = e.message
                } catch (e: IOException) {
                    error = "اتصال به سرور برقرار نشد. اینترنت (یا VPN) را بررسی کنید."
                } catch (e: Exception) {
                    error = "خطا: ${e.message}"
                }
                delay(REFRESH_MS)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // نوار بالا
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Trex ATR", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { showSettings = true }) {
                Text("⚙ تنظیمات", color = Muted)
            }
        }

        Spacer(Modifier.height(8.dp))

        // انتخاب نماد
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Symbol.values().forEach { s ->
                ChoiceButton(
                    text = "${s.label}  ${s.code}",
                    selected = s == symbol,
                    modifier = Modifier.weight(1f)
                ) {
                    symbol = s
                    SettingsStore.saveSelection(ctx, symbol, tf)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // انتخاب تایم‌فریم (سه ردیف سه‌تایی)
        Tf.values().toList().chunked(3).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                row.forEach { t ->
                    ChoiceButton(
                        text = t.label,
                        selected = t == tf,
                        modifier = Modifier.weight(1f)
                    ) {
                        tf = t
                        SettingsStore.saveSelection(ctx, symbol, tf)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // عدد اصلی
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${symbol.code} · ${tf.label}",
                    color = Muted,
                    fontSize = 16.sp
                )
                Spacer(Modifier.height(8.dp))
                val v = value
                if (v != null) {
                    Text(
                        v.toString(),
                        color = Gold,
                        fontSize = 104.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                } else if (error == null) {
                    CircularProgressIndicator(color = Gold)
                } else {
                    Text("—", color = Muted, fontSize = 80.sp)
                }
            }
        }

        // پایین صفحه: وضعیت
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val err = error
            if (err != null) {
                Text(err, color = ErrColor, fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
            }
            val u = updated
            Text(
                text = if (u != null) "آخرین به‌روزرسانی: $u" else "در حال دریافت…",
                color = Muted,
                fontSize = 12.sp
            )
            Text(
                text = "منبع: ${settings.source.label} · هر ۵ ثانیه",
                color = Muted,
                fontSize = 12.sp
            )
        }
    }

    if (showSettings) {
        SettingsDialog(
            initial = settings,
            onDismiss = { showSettings = false },
            onSave = { s ->
                SettingsStore.save(ctx, s)
                settings = s
                showSettings = false
            }
        )
    }
}

@Composable
private fun ChoiceButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)
        ) {
            Text(text, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            border = BorderStroke(1.dp, Panel),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Text(text, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsDialog(
    initial: Settings,
    onDismiss: () -> Unit,
    onSave: (Settings) -> Unit
) {
    var source by remember { mutableStateOf(initial.source) }
    var token by remember { mutableStateOf(initial.oandaToken) }
    var practice by remember { mutableStateOf(initial.oandaPractice) }
    var gold by remember { mutableStateOf(initial.goldDigits.toString()) }
    var dow by remember { mutableStateOf(initial.dowDigits.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تنظیمات") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("منبع داده", fontWeight = FontWeight.Bold)
                Source.values().forEach { s ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { source = s }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = source == s, onClick = { source = s })
                        Text(s.label)
                    }
                }

                if (source == Source.OANDA) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("توکن API اوندا") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("حساب دمو (Practice)")
                        Switch(checked = practice, onCheckedChange = { practice = it })
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("تعداد رقم اعشار قیمت در بروکر شما", fontWeight = FontWeight.Bold)
                Text(
                    "روی گرد شدن نهایی اثر دارد. در متاتریدر مقدار Digits همان نماد را ببینید.",
                    color = Muted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gold,
                        onValueChange = { gold = it.filter { c -> c.isDigit() }.take(1) },
                        label = { Text("طلا") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dow,
                        onValueChange = { dow = it.filter { c -> c.isDigit() }.take(1) },
                        label = { Text("داوجونز") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    Settings(
                        source = source,
                        oandaToken = token.trim(),
                        oandaPractice = practice,
                        goldDigits = gold.toIntOrNull()?.coerceIn(0, 5) ?: 2,
                        dowDigits = dow.toIntOrNull()?.coerceIn(0, 5) ?: 1
                    )
                )
            }) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
