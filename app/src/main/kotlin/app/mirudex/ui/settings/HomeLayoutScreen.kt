package app.mirudex.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.HomeLayout
import app.mirudex.model.HomeSection
import app.mirudex.ui.components.MiruCard
import app.mirudex.ui.components.RowDivider
import app.mirudex.ui.components.SectionLabel
import app.mirudex.ui.theme.LocalMiruColors

/** Reorder and hide the Home rails; every change applies to Home immediately. */
@Composable
fun HomeLayoutScreen(
    viewModel: HomeLayoutViewModel,
    onBack: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val layout by viewModel.layout.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(colors.page)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                )
            }
            Text(
                text = "Home layout",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = "Move a section with the arrows, or switch it off to keep it off Home. " +
                        "Tap a section title on Home to fold it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
            }
            item { SectionLabel("Sections") }
            item {
                MiruCard {
                    layout.order.forEachIndexed { index, section ->
                        SectionRow(
                            section = section,
                            position = index,
                            lastPosition = layout.order.lastIndex,
                            visible = !layout.isHidden(section),
                            onMove = { delta -> viewModel.move(section, delta) },
                            onVisible = { visible -> viewModel.setVisible(section, visible) },
                        )
                        if (index < layout.order.lastIndex) RowDivider()
                    }
                }
            }
            item {
                TextButton(
                    onClick = viewModel::reset,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text("Reset to default", color = colors.accent)
                }
            }
        }
    }
}

@Composable
private fun SectionRow(
    section: HomeSection,
    position: Int,
    lastPosition: Int,
    visible: Boolean,
    onMove: (Int) -> Unit,
    onVisible: (Boolean) -> Unit,
) {
    val colors = LocalMiruColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = section.label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = if (visible) colors.text else colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onMove(-1) },
            enabled = position > 0,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Move ${section.label} up",
                tint = if (position > 0) colors.textSecondary else Color.Transparent,
            )
        }
        IconButton(
            onClick = { onMove(1) },
            enabled = position < lastPosition,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Move ${section.label} down",
                tint = if (position < lastPosition) colors.textSecondary else Color.Transparent,
            )
        }
        Spacer(Modifier.width(4.dp))
        Switch(
            checked = visible,
            onCheckedChange = onVisible,
        )
    }
}
