package com.fernandocorreia.khepri.feature.widgets.ui.content

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import com.fernandocorreia.khepri.feature.widgets.ui.R

/** A button that is off while a tap is being saved looks it, and takes none. */
@Composable
internal fun WidgetButton(
    @DrawableRes icon: Int,
    label: String?,
    onTap: Action,
    modifier: GlanceModifier = GlanceModifier,
    isOn: Boolean = true,
    spoken: String? = null,
) {
    val ink = if (isOn) WidgetColors.action else WidgetColors.quiet
    Row(
        modifier.height(48.dp).buttonLook(onTap, isOn, spoken),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol(icon, ink)
        if (label != null) {
            Spacer(GlanceModifier.width(4.dp))
            Line(label, 14.sp, color = ink, weight = FontWeight.Medium)
        }
    }
}

/** One of three, its picture over its word; without room for the word, TalkBack still says it. */
@Composable
internal fun ChoiceButton(
    @DrawableRes icon: Int,
    label: String,
    onTap: Action,
    isOn: Boolean,
    labelSize: TextUnit?,
    modifier: GlanceModifier = GlanceModifier,
) {
    val ink = if (isOn) WidgetColors.action else WidgetColors.quiet
    Column(
        modifier.height(if (isLow) 48.dp else 56.dp).buttonLook(onTap, isOn, label),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol(icon, ink)
        if (labelSize != null) Line(label, labelSize, color = ink, weight = FontWeight.Medium)
    }
}

private fun GlanceModifier.buttonLook(onTap: Action, isOn: Boolean, spoken: String?): GlanceModifier {
    val look =
        background(
            ImageProvider(R.drawable.widget_button),
            ContentScale.FillBounds,
            ColorFilter.tint(WidgetColors.button),
        )
    val said = if (spoken == null) look else look.semantics { contentDescription = spoken }
    return if (isOn) said.clickable(onTap) else said
}
