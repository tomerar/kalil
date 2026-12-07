package app.kalil.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalil.R

/**
 * 013 FR-I02: the „איך זה מחושב?“ text button (48 dp, never an icon) — Today, Progress and Settings › „היעד שלי“
 * (013 review PT-4: one button for the three places).
 */
@Composable
fun CalcLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).testTag(CALC_LINK_TAG),
    ) { Text(stringResource(R.string.calc_link)) }
}

const val CALC_LINK_TAG = "calc_link"
