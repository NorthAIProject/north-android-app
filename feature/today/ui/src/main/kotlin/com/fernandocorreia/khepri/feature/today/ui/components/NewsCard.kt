package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.InlineIcon
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.openOrIgnore
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR

/** iOS `NewsSection`: a few headlines from the feeds chosen on the web, each opening in the browser. */
@Composable
internal fun NewsCard(news: List<Headline>, modifier: Modifier = Modifier) {
    val browser = LocalUriHandler.current
    SurfaceCard(modifier.testTag("news-card"), contentPadding = 16.dp) {
        Column {
            Eyebrow(stringResource(R.string.news), Modifier.padding(bottom = 8.dp))
            news.take(MOST).forEachIndexed { index, headline ->
                if (index > 0) HorizontalDivider(color = KhepriTheme.colors.hairline)
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(role = Role.Button) { browser.openOrIgnore(headline.url) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 8.dp)
                        .testTag("news-headline"),
                    Arrangement.spacedBy(8.dp),
                    Alignment.Top,
                ) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                        Text(
                            headline.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            headline.source,
                            style = MaterialTheme.typography.bodySmall,
                            color = KhepriTheme.colors.mutedForeground,
                        )
                    }
                    InlineIcon(TodayR.drawable.ic_open_in_new)
                }
            }
        }
    }
}

private const val MOST = 4

@Preview
@Composable
private fun NewsCardPreview() {
    KhepriTheme { NewsCard(listOf(Headline("What zone 2 is for", "Guardian", "https://example.com"))) }
}
