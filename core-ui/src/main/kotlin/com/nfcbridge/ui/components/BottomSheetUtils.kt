package com.nfcbridge.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Oculta el teclado IME en cuanto el [ModalBottomSheet] comienza a cerrarse
 * (por toque fuera del panel, gesto de arrastre o botón Atrás), sin esperar a que
 * termine la animación de salida.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DismissKeyboardOnSheetHide(sheetState: SheetState) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(sheetState.targetValue) {
        if (sheetState.targetValue == SheetValue.Hidden) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }
}
