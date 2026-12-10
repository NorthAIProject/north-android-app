package com.fernandocorreia.khepri.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression

/**
 * Feature code reads the time, zone and language through the app: the injected `Clock` (or its `zone`) and the Compose
 * configuration's locale (`appLocale()`). The device defaults make a screen differ between a phone, a test and CI, and
 * ignore the clock tests move. Reports `ZoneId.systemDefault()`, `TimeZone.getDefault()`, `Clock.systemDefaultZone()`,
 * `Locale.getDefault()`, and `now()` with no clock on the java.time types. Matched by name: the `detekt` task runs
 * without type resolution.
 */
class UseAppClock(config: Config) :
    Rule(config, "Use the injected Clock and the app's locale, never the device's zone, time or language.") {
    override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
        super.visitDotQualifiedExpression(expression)
        val call = expression.selectorExpression as? KtCallExpression ?: return
        val message = deviceRead(expression.receiverExpression.text.substringAfterLast('.'), call) ?: return
        report(Finding(Entity.from(expression), "`${expression.text}` reads the device: $message"))
    }

    private fun deviceRead(receiver: String, call: KtCallExpression): String? {
        val name = call.calleeExpression?.text
        return when {
            receiver == "ZoneId" && name == "systemDefault" -> "Use the injected Clock's zone."
            receiver == "TimeZone" && name == "getDefault" -> "Use the injected Clock's zone."
            receiver == "Clock" && name == "systemDefaultZone" -> "Use the injected Clock."
            receiver == "Locale" && name == "getDefault" -> "Use appLocale(), the app's language."
            receiver in CLOCKED && name == "now" && call.valueArguments.isEmpty() -> "Pass the injected Clock."
            else -> null
        }
    }

    private companion object {
        val CLOCKED =
            setOf(
                "Instant",
                "LocalDate",
                "LocalDateTime",
                "LocalTime",
                "ZonedDateTime",
                "OffsetDateTime",
                "YearMonth",
                "Year",
            )
    }
}
