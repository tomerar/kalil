package app.kalil.ui.components

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/** Every component/screen preview: light, dark, Hebrew RTL, 200% font (kalil-screen §7). */
@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Hebrew RTL", showBackground = true, locale = "iw")
@Preview(name = "200% font", showBackground = true, fontScale = 2f)
annotation class KalilPreviews
