package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** The bar over a screen pushed on a tab, a More section above all: Back, the title, and [actions] at the end. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun SectionTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { ShrinkingText(title, style = LocalTextStyle.current, fontWeight = null) },
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("section-back")) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
            }
        },
        actions = actions,
        colors = sectionTopBarColors(),
    )
}

/** The app's colours for a top bar: on the background, as iOS's inline navigation bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun sectionTopBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(
        containerColor = KhepriTheme.colors.background,
        titleContentColor = KhepriTheme.colors.foreground,
        navigationIconContentColor = KhepriTheme.colors.foreground,
        actionIconContentColor = KhepriTheme.colors.foreground,
    )
