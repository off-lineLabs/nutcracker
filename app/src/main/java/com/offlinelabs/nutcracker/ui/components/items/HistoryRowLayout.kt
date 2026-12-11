package com.offlinelabs.nutcracker.ui.components.items

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.offlinelabs.nutcracker.ui.theme.appContainerBackgroundColor
import com.offlinelabs.nutcracker.ui.theme.appTextPrimaryColor
import com.offlinelabs.nutcracker.ui.theme.appTextSecondaryColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Start inset of a history row's text column (16 dp padding + 40 dp icon + 16 dp gap). */
val HistoryRowTextInset: Dp = 72.dp

/**
 * The Home history row: the icon with the time under it, then the name and one detail line.
 * The card reads as a single TalkBack item (name, detail, time) and edits on click.
 */
@Composable
internal fun HistoryRowCard(
    icon: @Composable () -> Unit,
    time: String,
    name: String,
    detail: AnnotatedString,
    onEdit: (() -> Unit)?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable { onEdit?.invoke() },
        colors = CardDefaults.cardColors(containerColor = appContainerBackgroundColor()),
        shape = MaterialTheme.shapes.small,
        // White on ivory in light: a hairline edge keeps the row distinguishable
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clearAndSetSemantics {
                    contentDescription = listOf(name, detail.text, time).filter { it.isNotBlank() }.joinToString(", ")
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                icon()
                if (time.isNotEmpty()) {
                    Text(
                        text = time,
                        style = MaterialTheme.typography.bodySmall,
                        color = appTextSecondaryColor(),
                        maxLines = 1
                    )
                }
            }

            Spacer16()

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = appTextPrimaryColor(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = appTextSecondaryColor()
                )
            }
        }
    }
}

@Composable
private fun Spacer16() = androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))

/** "HH:mm" in the device locale from a stored "yyyy-MM-dd HH:mm:ss"; empty when it can't be parsed. */
internal fun formatHistoryTime(dateTimeString: String): String = try {
    val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).parse(dateTimeString)
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(date ?: Date())
} catch (e: Exception) {
    ""
}
