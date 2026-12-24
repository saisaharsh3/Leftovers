package com.leftovers.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leftovers.app.data.bagName
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors

/**
 * A new name for a group (#102). A name another group already has joins the two, and the button says so; the
 * same name, or none, leaves it as it is.
 */
@Composable
fun RenameGroupSheet(group: String, others: List<String>, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    val c = LocalAppColors.current
    var name by rememberSaveable { mutableStateOf(group) }
    val chosen = bagName(name, others.filter { it != group })
    val same = chosen == null || chosen == group
    val joins = !same && others.any { it != group && it == chosen }
    GlassSheet(onDismiss) {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Rename $group", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            GlassTextField(name, { name = it.take(40) }, placeholder = "e.g. Goa trip", label = "Name")
            if (joins) {
                Text(
                    "You already have a group called $chosen. Its entries and these will be one group.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            }
            PrimaryButton(
                when {
                    same -> "Rename"
                    joins -> "Join with $chosen"
                    else -> "Rename to $chosen"
                },
                { chosen?.takeUnless { same }?.let(onRename) },
                Modifier.fillMaxWidth(),
                icon = if (joins) Lucide.Layers else Lucide.Check,
                enabled = !same,
            )
        }
    }
}
