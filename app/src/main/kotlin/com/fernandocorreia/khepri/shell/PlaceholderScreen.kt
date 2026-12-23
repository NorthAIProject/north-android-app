package com.fernandocorreia.khepri.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.R

/** Any route not ported yet. */
@Composable
internal fun PlaceholderScreen(
    route: Route,
    modifier: Modifier = Modifier,
    viewModel: PlaceholderViewModel =
        hiltViewModel<PlaceholderViewModel, PlaceholderViewModel.Factory>(creationCallback = { it.create(route) }),
) {
    val taps by viewModel.taps.collectAsStateWithLifecycle()
    PlaceholderContent(
        route = route,
        taps = taps,
        onTap = viewModel::tap,
        modifier = modifier,
    )
}

@Composable
internal fun PlaceholderContent(
    route: Route,
    taps: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tab = (route as? Route.TabRoot)?.tab
    Column(
        modifier = modifier.fillMaxSize().padding(KhepriTheme.spacing.xxl).testTag("placeholder"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (tab != null) {
            Text(
                text = stringResource(tab.label()),
                style = MaterialTheme.typography.headlineSmall,
                color = KhepriTheme.colors.foreground,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(
            text = stringResource(R.string.placeholder_body),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(onClick = onTap, modifier = Modifier.testTag("placeholder-taps")) { Text(taps.toString()) }
    }
}
