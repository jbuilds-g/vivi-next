/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.constants.LyricsRomanizeAllKey
import com.music.vivi.constants.LyricsRomanizeArabicKey
import com.music.vivi.constants.LyricsRomanizeAsMainKey
import com.music.vivi.constants.LyricsRomanizeBelarusianKey
import com.music.vivi.constants.LyricsRomanizeBulgarianKey
import com.music.vivi.constants.LyricsRomanizeChineseKey
import com.music.vivi.constants.LyricsRomanizeCyrillicByLineKey
import com.music.vivi.constants.LyricsRomanizeHindiKey
import com.music.vivi.constants.LyricsRomanizeJapaneseKey
import com.music.vivi.constants.LyricsRomanizeKoreanKey
import com.music.vivi.constants.LyricsRomanizeKyrgyzKey
import com.music.vivi.constants.LyricsRomanizeMacedonianKey
import com.music.vivi.constants.LyricsRomanizeMalayalamKey
import com.music.vivi.constants.LyricsRomanizePunjabiKey
import com.music.vivi.constants.LyricsRomanizeRussianKey
import com.music.vivi.constants.LyricsRomanizeSerbianKey
import com.music.vivi.constants.LyricsRomanizeUkrainianKey
import com.music.vivi.constants.LyricsRomanizeUrduKey
import com.music.vivi.ui.component.ActionPromptDialog
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.component.Material3SettingsGroup
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.component.ModernSwitch
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RomanizationSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current

    val (lyricsRomanizeAll, onLyricsRomanizeAllChange) =
        rememberPreference(LyricsRomanizeAllKey, defaultValue = false)
    val (lyricsRomanizeAsMain, onLyricsRomanizeAsMainChange) =
        rememberPreference(LyricsRomanizeAsMainKey, defaultValue = false)
    val (lyricsRomanizeJapanese, onLyricsRomanizeJapaneseChange) =
        rememberPreference(LyricsRomanizeJapaneseKey, defaultValue = true)
    val (lyricsRomanizeKorean, onLyricsRomanizeKoreanChange) =
        rememberPreference(LyricsRomanizeKoreanKey, defaultValue = true)
    val (lyricsRomanizeChinese, onLyricsRomanizeChineseChange) =
        rememberPreference(LyricsRomanizeChineseKey, defaultValue = true)
    val (lyricsRomanizeHindi, onLyricsRomanizeHindiChange) =
        rememberPreference(LyricsRomanizeHindiKey, defaultValue = true)
    val (lyricsRomanizePunjabi, onLyricsRomanizePunjabiChange) =
        rememberPreference(LyricsRomanizePunjabiKey, defaultValue = true)
    val (lyricsRomanizeMalayalam, onLyricsRomanizeMalayalamChange) =
        rememberPreference(LyricsRomanizeMalayalamKey, defaultValue = true)
    val (lyricsRomanizeArabic, onLyricsRomanizeArabicChange) =
        rememberPreference(LyricsRomanizeArabicKey, defaultValue = true)
    val (lyricsRomanizeUrdu, onLyricsRomanizeUrduChange) =
        rememberPreference(LyricsRomanizeUrduKey, defaultValue = true)
    val (lyricsRomanizeRussian, onLyricsRomanizeRussianChange) =
        rememberPreference(LyricsRomanizeRussianKey, defaultValue = true)
    val (lyricsRomanizeUkrainian, onLyricsRomanizeUkrainianChange) =
        rememberPreference(LyricsRomanizeUkrainianKey, defaultValue = true)
    val (lyricsRomanizeSerbian, onLyricsRomanizeSerbianChange) =
        rememberPreference(LyricsRomanizeSerbianKey, defaultValue = true)
    val (lyricsRomanizeBulgarian, onLyricsRomanizeBulgarianChange) =
        rememberPreference(LyricsRomanizeBulgarianKey, defaultValue = true)
    val (lyricsRomanizeBelarusian, onLyricsRomanizeBelarusianChange) =
        rememberPreference(LyricsRomanizeBelarusianKey, defaultValue = true)
    val (lyricsRomanizeKyrgyz, onLyricsRomanizeKyrgyzChange) =
        rememberPreference(LyricsRomanizeKyrgyzKey, defaultValue = true)
    val (lyricsRomanizeMacedonian, onLyricsRomanizeMacedonianChange) =
        rememberPreference(LyricsRomanizeMacedonianKey, defaultValue = true)
    val (lyricsRomanizeCyrillicByLine, onLyricsRomanizeCyrillicByLineChange) =
        rememberPreference(LyricsRomanizeCyrillicByLineKey, defaultValue = false)
    val (showDialog, setShowDialog) = remember { mutableStateOf(false) }

    Column(
        Modifier.verticalScroll(rememberScrollState())
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
            .padding(horizontal = 16.dp),
    ) {
        Material3SettingsGroup(
            title = stringResource(R.string.general),
            items =
                listOf(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.romanize_all),
                        title = { Text(stringResource(R.string.lyrics_romanize_all)) },
                        description = { Text(stringResource(R.string.lyrics_romanize_all_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeAll,
                                onCheckedChange = onLyricsRomanizeAllChange,
                            )
                        },
                        onClick = { onLyricsRomanizeAllChange(!lyricsRomanizeAll) },
                        isExpressive = true,
                        descriptionBelow = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.romanized_text),
                        title = { Text(stringResource(R.string.lyrics_romanize_as_main)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeAsMain,
                                onCheckedChange = onLyricsRomanizeAsMainChange,
                            )
                        },
                        onClick = { onLyricsRomanizeAsMainChange(!lyricsRomanizeAsMain) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language_japanese_latin),
                        title = { Text(stringResource(R.string.lyrics_romanize_japanese)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeJapanese,
                                onCheckedChange = onLyricsRomanizeJapaneseChange,
                            )
                        },
                        onClick = { onLyricsRomanizeJapaneseChange(!lyricsRomanizeJapanese) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language_korean_latin),
                        title = { Text(stringResource(R.string.lyrics_romanize_korean)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeKorean,
                                onCheckedChange = onLyricsRomanizeKoreanChange,
                            )
                        },
                        onClick = { onLyricsRomanizeKoreanChange(!lyricsRomanizeKorean) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language),
                        title = { Text(stringResource(R.string.lyrics_romanize_chinese)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeChinese,
                                onCheckedChange = onLyricsRomanizeChineseChange,
                            )
                        },
                        onClick = { onLyricsRomanizeChineseChange(!lyricsRomanizeChinese) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language),
                        title = { Text(stringResource(R.string.lyrics_romanize_hindi)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeHindi,
                                onCheckedChange = onLyricsRomanizeHindiChange,
                            )
                        },
                        onClick = { onLyricsRomanizeHindiChange(!lyricsRomanizeHindi) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language),
                        title = { Text(stringResource(R.string.lyrics_romanize_punjabi)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizePunjabi,
                                onCheckedChange = onLyricsRomanizePunjabiChange,
                            )
                        },
                        onClick = { onLyricsRomanizePunjabiChange(!lyricsRomanizePunjabi) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language),
                        title = { Text(stringResource(R.string.lyrics_romanize_malayalam)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeMalayalam,
                                onCheckedChange = onLyricsRomanizeMalayalamChange,
                            )
                        },
                        onClick = { onLyricsRomanizeMalayalamChange(!lyricsRomanizeMalayalam) },
                        isExpressive = true,
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(27.dp))

        Material3SettingsGroup(
            title = stringResource(R.string.lyrics_romanization_arabic_urdu),
            items =
                listOf(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language),
                        title = { Text(stringResource(R.string.lyrics_romanize_arabic)) },
                        description = {
                            Text(stringResource(R.string.lyrics_romanize_arabic_desc))
                        },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeArabic,
                                onCheckedChange = onLyricsRomanizeArabicChange,
                            )
                        },
                        onClick = { onLyricsRomanizeArabicChange(!lyricsRomanizeArabic) },
                        isExpressive = true,
                        descriptionBelow = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language),
                        title = { Text(stringResource(R.string.lyrics_romanize_urdu)) },
                        description = { Text(stringResource(R.string.lyrics_romanize_urdu_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeUrdu,
                                onCheckedChange = onLyricsRomanizeUrduChange,
                            )
                        },
                        onClick = { onLyricsRomanizeUrduChange(!lyricsRomanizeUrdu) },
                        isExpressive = true,
                        descriptionBelow = true,
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(27.dp))

        Material3SettingsGroup(
            title = stringResource(R.string.lyrics_romanization_cyrillic),
            items =
                listOf(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.alphabet_cyrillic),
                        title = { Text(stringResource(R.string.lyrics_romanize_russian)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeRussian,
                                onCheckedChange = onLyricsRomanizeRussianChange,
                            )
                        },
                        onClick = { onLyricsRomanizeRussianChange(!lyricsRomanizeRussian) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.alphabet_cyrillic),
                        title = { Text(stringResource(R.string.lyrics_romanize_ukrainian)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeUkrainian,
                                onCheckedChange = onLyricsRomanizeUkrainianChange,
                            )
                        },
                        onClick = { onLyricsRomanizeUkrainianChange(!lyricsRomanizeUkrainian) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.alphabet_cyrillic),
                        title = { Text(stringResource(R.string.lyrics_romanize_serbian)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeSerbian,
                                onCheckedChange = onLyricsRomanizeSerbianChange,
                            )
                        },
                        onClick = { onLyricsRomanizeSerbianChange(!lyricsRomanizeSerbian) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.alphabet_cyrillic),
                        title = { Text(stringResource(R.string.lyrics_romanize_bulgarian)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeBulgarian,
                                onCheckedChange = onLyricsRomanizeBulgarianChange,
                            )
                        },
                        onClick = { onLyricsRomanizeBulgarianChange(!lyricsRomanizeBulgarian) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.alphabet_cyrillic),
                        title = { Text(stringResource(R.string.lyrics_romanize_belarusian)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeBelarusian,
                                onCheckedChange = onLyricsRomanizeBelarusianChange,
                            )
                        },
                        onClick = { onLyricsRomanizeBelarusianChange(!lyricsRomanizeBelarusian) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.alphabet_cyrillic),
                        title = { Text(stringResource(R.string.lyrics_romanize_kyrgyz)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeKyrgyz,
                                onCheckedChange = onLyricsRomanizeKyrgyzChange,
                            )
                        },
                        onClick = { onLyricsRomanizeKyrgyzChange(!lyricsRomanizeKyrgyz) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.alphabet_cyrillic),
                        title = { Text(stringResource(R.string.lyrics_romanize_macedonian)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeMacedonian,
                                onCheckedChange = onLyricsRomanizeMacedonianChange,
                            )
                        },
                        onClick = { onLyricsRomanizeMacedonianChange(!lyricsRomanizeMacedonian) },
                        isExpressive = true,
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.warning),
                        title = { Text(stringResource(R.string.line_by_line_option_title)) },
                        description = { Text(stringResource(R.string.line_by_line_option_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = lyricsRomanizeCyrillicByLine,
                                onCheckedChange = {
                                    if (it) {
                                        setShowDialog(true)
                                    } else {
                                        onLyricsRomanizeCyrillicByLineChange(false)
                                    }
                                },
                            )
                        },
                        onClick = {
                            if (!lyricsRomanizeCyrillicByLine) {
                                setShowDialog(true)
                            } else {
                                onLyricsRomanizeCyrillicByLineChange(false)
                            }
                        },
                        isExpressive = true,
                        descriptionBelow = true,
                    ),
                ),
        )
        if (showDialog) {
            ActionPromptDialog(
                title = stringResource(R.string.line_by_line_dialog_title),
                onDismiss = { setShowDialog(false) },
                onConfirm = {
                    onLyricsRomanizeCyrillicByLineChange(true)
                    setShowDialog(false)
                },
                onCancel = { setShowDialog(false) },
                content = {
                    Text(stringResource(R.string.line_by_line_dialog_desc))
                },
            )
        }
    }

    TopAppBar(
        title = { Text(stringResource(R.string.lyrics_romanize_title)) },
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                )
            }
        },
    )
}
