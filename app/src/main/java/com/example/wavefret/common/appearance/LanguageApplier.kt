package com.example.wavefret.common.appearance

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Applies a language to every screen of the app. AppCompat recreates open
 * screens and remembers the choice; Android 13 and later also show it in
 * the phone's own settings.
 *
 * @param language Language to use. Type: AppLanguage
 * @return Unit
 */
fun applyLanguage(language: AppLanguage) =
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))

/** @return The language chosen for the app, here or in the phone's settings. Type: AppLanguage */
fun chosenLanguage(): AppLanguage = AppLanguage.fromTag(AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(','))
