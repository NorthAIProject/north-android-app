package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption

/**
 * iOS's "About a goal" picker: None, then each goal. Tagged `check-in-goal`; each choice `check-in-goal-<id>`, None
 * `check-in-goal-none`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalLink(goals: List<GoalOption>, selectedId: String?, onPick: (String?) -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val none = stringResource(R.string.none)
    val choose = { id: String? ->
        expanded = false
        onPick(id)
    }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = goals.firstOrNull { it.id == selectedId }?.title ?: none,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.about_a_goal)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(KhepriTheme.radii.control),
            modifier =
                Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("check-in-goal"),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.exposedDropdownSize(),
        ) {
            DropdownMenuItem(
                text = { Text(none) },
                onClick = { choose(null) },
                modifier = Modifier.testTag("check-in-goal-none"),
            )
            goals.forEach { goal ->
                DropdownMenuItem(
                    text = { Text(goal.title) },
                    onClick = { choose(goal.id) },
                    modifier = Modifier.testTag("check-in-goal-${goal.id}"),
                )
            }
        }
    }
}

@Preview
@Composable
private fun GoalLinkPreview() {
    KhepriTheme { GoalLink(listOf(GoalOption("g1", "Run a half marathon")), selectedId = "g1", onPick = {}) }
}
