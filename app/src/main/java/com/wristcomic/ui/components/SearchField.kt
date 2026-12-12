package com.wristcomic.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The Wear IME is full-screen, so it has to be dismissed explicitly or the results stay hidden.
    val keyboard = LocalSoftwareKeyboardController.current
    TextField(
        value = value, onValueChange = onValueChange, singleLine = true,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        textStyle = WristType.Body,
        shape = RoundedCornerShape(28.dp),
        placeholder = { Text(placeholder, style = WristType.Caption, maxLines = 1) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            keyboard?.hide()
            onSubmit()
        }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = WristColors.SurfaceHigh,
            unfocusedContainerColor = WristColors.Surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}
