package com.amir.netscout.ui

import com.amir.netscout.*
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln

val accents = listOf(
    Color(0xFF1565C0), Color(0xFF00796B), Color(0xFF6A1B9A),
    Color(0xFFE65100), Color(0xFFC62828), Color(0xFF2E7D32)
)

@Composable
fun NetTheme(content: @Composable () -> Unit) {
    val dark = when (Store.mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val c = accents[Store.accent.coerceIn(0, accents.size - 1)]
    val scheme = if (dark) darkColorScheme(
        primary = lerp(c, Color.White, 0.64f), onPrimary = Color(0xFF102032),
        primaryContainer = lerp(c, Color(0xFF142033), 0.70f), onPrimaryContainer = Color(0xFFF3F7FF),
        secondaryContainer = Color(0xFF273D4E), onSecondaryContainer = Color(0xFFDEF4FF),
        tertiary = Color(0xFFFFC091), background = Color(0xFF101722), onBackground = Color(0xFFF0F5FC),
        surface = Color(0xFF101722), onSurface = Color(0xFFF0F5FC), surfaceContainer = Color(0xFF1B2636),
        surfaceContainerHigh = Color(0xFF26374A), onSurfaceVariant = Color(0xFFBFCEE1), outline = Color(0xFF8398AD)
    ) else lightColorScheme(
        primary = lerp(c, Color.Black, 0.20f), onPrimary = Color.White,
        primaryContainer = lerp(c, Color.White, 0.85f), onPrimaryContainer = Color(0xFF102843),
        secondaryContainer = Color(0xFFDDEDF3), onSecondaryContainer = Color(0xFF143847),
        tertiary = Color(0xFF8E4724), background = Color(0xFFF4F7FC), onBackground = Color(0xFF15233A),
        surface = Color(0xFFF4F7FC), onSurface = Color(0xFF15233A), surfaceContainer = Color(0xFFEAF0F8),
        surfaceContainerHigh = Color(0xFFE6EEF8), onSurfaceVariant = Color(0xFF435670), outline = Color(0xFF627894)
    )
    val corners = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp))
    MaterialTheme(colorScheme = scheme, shapes = corners, content = content)
}

@Composable
fun KV(k: String, v: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(k, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(v, Modifier.weight(1.25f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
fun Out(text: String) {
    if (text.isNotEmpty()) SelectionContainer {
        Text(text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
    }
}
