package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.util.AppLanguage

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.AR }

@Composable
fun isEnglish(): Boolean = LocalAppLanguage.current == AppLanguage.EN

@Composable
fun tr(ar: String, en: String): String =
    if (LocalAppLanguage.current == AppLanguage.EN) en else ar
