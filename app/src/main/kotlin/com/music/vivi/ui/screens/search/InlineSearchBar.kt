package com.music.vivi.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.music.vivi.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InlineSearchBar(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    pureBlack: Boolean,
    focusRequester: FocusRequester,
    placeholder: @Composable () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    val searchLabel = stringResource(R.string.search)
    val height = SearchBarDefaults.InputFieldHeight
    val hasText = query.text.isNotEmpty()

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier =
            Modifier.fillMaxWidth()
                .windowInsetsPadding(
                    SearchBarDefaults.windowInsets.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Surface(
            modifier = Modifier.weight(1f).height(height),
            shape =
                RoundedCornerShape(
                    topStart = 28.dp,
                    bottomStart = 28.dp,
                    topEnd = 6.dp,
                    bottomEnd = 6.dp,
                ),
            color = if (pureBlack) colors.surfaceContainer else colors.surfaceContainerHigh,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        focusRequester.requestFocus()
                        keyboard?.show()
                    },
                ) {
                    Icon(painterResource(R.drawable.search), contentDescription = searchLabel)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query.text) }),
                    modifier =
                        Modifier.weight(1f)
                            .padding(end = 16.dp)
                            .focusRequester(focusRequester)
                            .semantics { contentDescription = searchLabel },
                    decorationBox = { field ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.fillMaxWidth().height(height),
                        ) {
                            if (!hasText) placeholder()
                            field()
                        }
                    },
                )
            }
        }
        Surface(
            onClick = {
                if (hasText) {
                    onQueryChange(TextFieldValue())
                    focusRequester.requestFocus()
                    keyboard?.show()
                } else {
                    onVoiceSearch()
                }
            },
            modifier = Modifier.size(height),
            shape =
                RoundedCornerShape(
                    topStart = 6.dp,
                    bottomStart = 6.dp,
                    topEnd = 28.dp,
                    bottomEnd = 28.dp,
                ),
            color = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(if (hasText) R.drawable.close else R.drawable.mic),
                    contentDescription =
                        stringResource(if (hasText) R.string.clear else R.string.voice_search),
                )
            }
        }
    }
}
