package com.wristcomic.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    MiuixTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        backgroundColor = MiuixTheme.colorScheme.surface,
        cornerRadius = 20.dp,
        label = placeholder,
        singleLine = true,
        textStyle = WristType.Body.copy(color = WristColors.Text),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            keyboard?.hide()
            onSubmit()
        }),
        leadingIcon = {
            AppIcon(
                image = Icons.Default.Search,
                tint = WristColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                MiuixIconButton(
                    onClick = { onValueChange("") },
                    backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                    cornerRadius = 11.dp,
                    minHeight = 22.dp,
                    minWidth = 22.dp
                ) {
                    AppIcon(
                        image = Icons.Default.Close,
                        tint = WristColors.TextSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        } else {
            null
        }
    )
}
