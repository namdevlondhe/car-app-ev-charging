package dev.namdev.charging.car.screens

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Header
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.PaneTemplate
import androidx.car.app.versioning.CarAppApiLevels

/*
 * setHeader(Header) is marked as car API 7; older hosts read the title, header action and action strip that Header
 * replaced (now deprecated). These pick whichever the connected host is documented to understand.
 */

internal class HeaderSpec(val title: CharSequence, val start: Action? = Action.BACK, val actions: List<Action> = emptyList())

private fun CarContext.usesHeader() = carAppApiLevel >= CarAppApiLevels.LEVEL_7

private fun HeaderSpec.toHeader(): Header = Header.Builder().setTitle(title).also { builder ->
    start?.let(builder::setStartHeaderAction)
    actions.forEach(builder::addEndHeaderAction)
}.build()

private fun HeaderSpec.toActionStrip(): ActionStrip? =
    actions.takeIf { it.isNotEmpty() }?.let { ActionStrip.Builder().apply { it.forEach(::addAction) }.build() }

@Suppress("DEPRECATION")
internal fun ListTemplate.Builder.header(context: CarContext, spec: HeaderSpec): ListTemplate.Builder = apply {
    if (context.usesHeader()) {
        setHeader(spec.toHeader())
    } else {
        setTitle(spec.title)
        spec.start?.let(::setHeaderAction)
        spec.toActionStrip()?.let(::setActionStrip)
    }
}

@Suppress("DEPRECATION")
internal fun PaneTemplate.Builder.header(context: CarContext, spec: HeaderSpec): PaneTemplate.Builder = apply {
    if (context.usesHeader()) {
        setHeader(spec.toHeader())
    } else {
        setTitle(spec.title)
        spec.start?.let(::setHeaderAction)
        spec.toActionStrip()?.let(::setActionStrip)
    }
}

@Suppress("DEPRECATION")
internal fun MessageTemplate.Builder.header(context: CarContext, spec: HeaderSpec): MessageTemplate.Builder = apply {
    if (context.usesHeader()) {
        setHeader(spec.toHeader())
    } else {
        setTitle(spec.title)
        spec.start?.let(::setHeaderAction)
    }
}
