package app.lawnchair.ui.preferences.components.search

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup

@Composable
fun SearchPillPreferences() {
    PreferenceGroup(heading = "Search pill") {
        PillSwitch("Show", "show", true)
        PillSwitch("Accent colour", "accent", false)
        PillSwitch("Search with App search", "app_search", false)
    }
}

@Composable
private fun PillSwitch(label: String, key: String, default: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lc_search_pill", Context.MODE_PRIVATE) }
    var checked by remember { mutableStateOf(prefs.getBoolean(key, default)) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label)
        Switch(
            checked = checked,
            onCheckedChange = {
                checked = it
                prefs.edit().putBoolean(key, it).apply()
            },
        )
    }
}
