# :core:charts

Charts drawn with Vico (`com.patrykandpatrick.vico:compose`), themed from `KhepriTheme`. The only module that depends
on Vico.

`TrendLineChart(points, rangeLabel, modifier, unit, color)`: a line through `TrendPoint`s (an `Instant` and a value)
spaced by time, so two readings on one day both show, that fills its space, with no axes and no gestures, a monotone
cubic (Fritsch–Carlson, `MonotoneCurve.kt`, iOS `.monotone`: no overshoot, flat stretches stay flat), a y range from
the lowest value to the highest (as iOS's trend charts, `includesZero: false`), a dot for a single point and nothing
for none. Accessibility reads the caller's localised `rangeLabel(low, high)` ("Range 71.4 to 72.9 kg"); a single value
reads alone. Used by My Day's trends; later phases add charts here when they need another shape. See `docs/design.md`.
