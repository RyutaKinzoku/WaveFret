package com.example.wavefret.settings

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.content.pm.PackageInfoCompat
import com.example.wavefret.R
import com.example.wavefret.backup.ProgressPanel
import com.example.wavefret.common.appearance.AppLanguage
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.appearance.ThemeMode
import com.example.wavefret.common.appearance.applyLanguage
import com.example.wavefret.common.appearance.applyThemeMode
import com.example.wavefret.common.appearance.chosenLanguage
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.player.ExperiencePreference
import com.example.wavefret.common.player.PlayerExperience
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.openWebPage
import com.example.wavefret.practice.reminder.HabitActivity
import com.example.wavefret.practice.neck.DailyNeckRound
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.materialswitch.MaterialSwitch

/**
 * Lets the player choose the language, the theme (follow the phone, light or dark) and
 * the text size used inside WaveFret and whether to tune before playing, saves and restores progress, and shows
 * the installed version so a tester knows which build they have. Changes apply at once.
 *
 * Android framework glue; the choices are the tested [ThemeMode] and
 * [TextSize].
 */
class SettingsActivity : WaveFretActivity() {

    private val tuningCheck by lazy { DailyTuningCheck(this) }
    private val progressPanel = ProgressPanel(this)
    private val appearancePreferencesStore by lazy { AppearancePreferencesStore(this) }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_settings)
        LatinNoteNames.showIn(findViewById(R.id.settingsPreviewTextView))
        findViewById<View>(R.id.settingsRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBar)
        topAppBar.setTitle(R.string.settings_title)
        topAppBar.setNavigationOnClickListener { finish() }

        bindExperienceChoices(findViewById(R.id.settingsExperienceRadioGroup))
        bindLanguageChoices(findViewById(R.id.settingsLanguageRadioGroup))
        bindThemeChoices(findViewById(R.id.settingsThemeRadioGroup))
        bindTextSizeChoices(findViewById(R.id.settingsTextSizeRadioGroup))
        findViewById<MaterialSwitch>(R.id.settingsTuningSwitch).apply {
            isChecked = tuningCheck.isOn
            setOnCheckedChangeListener { _, isChecked -> tuningCheck.isOn = isChecked }
        }
        val neckRound = DailyNeckRound(this)
        findViewById<MaterialSwitch>(R.id.settingsNeckSwitch).apply {
            isChecked = neckRound.isOn
            setOnCheckedChangeListener { _, isChecked -> neckRound.isOn = isChecked }
        }
        findViewById<View>(R.id.settingsReminderButton).setOnClickListener { startActivity(Intent(this, HabitActivity::class.java)) }
        findViewById<TextView>(R.id.settingsSoreHandsTextView).text = getString(R.string.sore_hands_settings, getString(R.string.sore_hands))
        progressPanel.bind(findViewById(R.id.settingsSaveProgressButton), findViewById(R.id.settingsRestoreProgressButton))
        showInstalledVersion(findViewById(R.id.settingsVersionTextView))
        findViewById<View>(R.id.settingsPrivacyButton).setOnClickListener { button -> openWebPage(PRIVACY_POLICY, button) }
    }

    /**
     * @param versionTextView Shows the version name and build number. Type: TextView
     * @return Unit
     */
    private fun showInstalledVersion(versionTextView: TextView) {
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        versionTextView.text = getString(R.string.settings_version, packageInfo.versionName, PackageInfoCompat.getLongVersionCode(packageInfo))
    }

    /**
     * @param experienceRadioGroup How long the player has played. Type: RadioGroup
     * @return Unit
     */
    private fun bindExperienceChoices(experienceRadioGroup: RadioGroup) {
        val preference = ExperiencePreference(this)
        val buttonIds = mapOf(
            PlayerExperience.NEW to R.id.settingsExperienceNewRadioButton,
            PlayerExperience.KNOWS_SONGS to R.id.settingsExperienceSongsRadioButton,
            PlayerExperience.PLAYED_FOR_YEARS to R.id.settingsExperienceYearsRadioButton
        )
        experienceRadioGroup.check(buttonIds.getValue(preference.experience))
        experienceRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            preference.experience = buttonIds.entries.first { it.value == checkedId }.key
        }
    }

    /**
     * @param languageRadioGroup Language choices. Type: RadioGroup
     * @return Unit
     */
    private fun bindLanguageChoices(languageRadioGroup: RadioGroup) {
        val buttonIdsByLanguage = mapOf(
            AppLanguage.SYSTEM to R.id.settingsLanguageSystemRadioButton,
            AppLanguage.ENGLISH to R.id.settingsLanguageEnglishRadioButton,
            AppLanguage.SPANISH to R.id.settingsLanguageSpanishRadioButton
        )
        // The language can also change in the phone's settings: restoring the old button would undo it.
        languageRadioGroup.isSaveFromParentEnabled = false
        languageRadioGroup.check(buttonIdsByLanguage.getValue(chosenLanguage()))
        languageRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            val language = buttonIdsByLanguage.entries.first { it.value == checkedId }.key
            if (language != chosenLanguage()) applyLanguage(language)
        }
    }

    /**
     * @param themeRadioGroup Radio buttons for the theme. Type: RadioGroup
     * @return Unit
     */
    private fun bindThemeChoices(themeRadioGroup: RadioGroup) {
        val buttonIdsByThemeMode = mapOf(
            ThemeMode.SYSTEM to R.id.settingsThemeSystemRadioButton,
            ThemeMode.LIGHT to R.id.settingsThemeLightRadioButton,
            ThemeMode.DARK to R.id.settingsThemeDarkRadioButton
        )
        themeRadioGroup.check(buttonIdsByThemeMode.getValue(appearancePreferencesStore.themeMode))
        themeRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            val chosenThemeMode = buttonIdsByThemeMode.entries.first { it.value == checkedId }.key
            if (chosenThemeMode != appearancePreferencesStore.themeMode) {
                appearancePreferencesStore.themeMode = chosenThemeMode
                applyThemeMode(chosenThemeMode)
            }
        }
    }

    /**
     * @param textSizeRadioGroup Radio buttons for the text size. Type: RadioGroup
     * @return Unit
     */
    private fun bindTextSizeChoices(textSizeRadioGroup: RadioGroup) {
        val buttonIdsByTextSize = mapOf(
            TextSize.SMALL to R.id.settingsTextSizeSmallRadioButton,
            TextSize.DEFAULT to R.id.settingsTextSizeDefaultRadioButton,
            TextSize.LARGE to R.id.settingsTextSizeLargeRadioButton,
            TextSize.EXTRA_LARGE to R.id.settingsTextSizeExtraLargeRadioButton
        )
        textSizeRadioGroup.check(buttonIdsByTextSize.getValue(appearancePreferencesStore.textSize))
        textSizeRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            val chosenTextSize = buttonIdsByTextSize.entries.first { it.value == checkedId }.key
            if (chosenTextSize != appearancePreferencesStore.textSize) {
                appearancePreferencesStore.textSize = chosenTextSize
                recreate()
            }
        }
    }

    private companion object {
        /** The page in docs/privacy, which GitHub Pages shows. Type: String */
        const val PRIVACY_POLICY = "https://ryutakinzoku.github.io/WaveFret/privacy/"
    }
}
