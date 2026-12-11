package incident.client.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import incident.client.core.designsystem.theme.BorderColor
import incident.client.core.designsystem.theme.ContainerColor
import incident.client.core.designsystem.theme.ErrorColor
import incident.client.core.designsystem.theme.ErrorContainerColor
import incident.client.core.designsystem.theme.PlaceholderColor
import incident.client.core.designsystem.theme.PrimaryColor
import incident.client.core.designsystem.theme.TextColor

@Composable
fun IncidentsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    isError: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        isError = isError,
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = ContainerColor,
            unfocusedContainerColor = ContainerColor,
            disabledContainerColor = ContainerColor,
            errorContainerColor = ErrorContainerColor,
            focusedIndicatorColor = PrimaryColor,
            unfocusedIndicatorColor = BorderColor,
            errorIndicatorColor = ErrorColor,
            focusedTextColor = TextColor,
            unfocusedTextColor = TextColor,
            cursorColor = PrimaryColor,
            focusedPlaceholderColor = PlaceholderColor,
            unfocusedPlaceholderColor = PlaceholderColor
        )
    )
}