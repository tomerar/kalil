package app.kalil.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.kalil.ui.theme.SheetShape

/** 014 FR-V30: the scrim behind every sheet (and Add's sheet-styled route), 45 %. */
const val SHEET_SCRIM_ALPHA = 0.45f

/**
 * 014 T679 (FR-V30, ux §11, design-system §R): every Kalil bottom sheet — the 32 corner at the top ([SheetShape]), the
 * grab handle and a 45 % scrim. It enters with the theme's expressive spatial spec (T662, A-23) and leaves with
 * predictive back, as Material's sheet does. Content and behaviour are the caller's, unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KalilSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) = ModalBottomSheet(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    sheetState = sheetState,
    shape = SheetShape,
    dragHandle = { BottomSheetDefaults.DragHandle() },
    scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = SHEET_SCRIM_ALPHA),
) {
    // 014 FR-V12 (BUG-164): a bubble in a sheet is the sheet's — the screen's steps aside while it shows.
    androidx.compose.runtime.CompositionLocalProvider(LocalInSheet provides true) { content() }
}
