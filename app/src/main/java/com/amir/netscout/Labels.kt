package com.amir.netscout

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun t(en: String, ar: String, fr: String): String = when (AppStrings.context.resources.configuration.locales[0].language) {
    "ar" -> ar
    "fr" -> fr
    else -> en
}

fun fmtTime(v: Long): String =
    if (v == 0L) "—" else SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(v))

fun kindLabel(k: String): String = when (k) {
    "router" -> localized(com.amir.netscout.R.string.ns_006)
    "phone" -> localized(com.amir.netscout.R.string.ns_046)
    "tv" -> localized(com.amir.netscout.R.string.ns_047)
    "media" -> localized(com.amir.netscout.R.string.ns_048)
    "printer" -> localized(com.amir.netscout.R.string.ns_049)
    "pc" -> localized(com.amir.netscout.R.string.ns_050)
    "iot" -> localized(com.amir.netscout.R.string.ns_051)
    "camera" -> localized(com.amir.netscout.R.string.ns_052)
    else -> localized(com.amir.netscout.R.string.ns_053)
}

internal object AppStrings {
    @Volatile lateinit var context: android.app.Application
}

fun localized(@androidx.annotation.StringRes key: Int): String = AppStrings.context.getString(key)

class NetScoutApp : android.app.Application() {
    override fun onCreate() {
        AppStrings.context = this
        super.onCreate()
    }
}
