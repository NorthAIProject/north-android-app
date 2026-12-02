# :core:charts

Charts drawn with Vico (`com.patrykandpatrick.vico:compose`), themed from `KhepriTheme`. The only module that depends
on Vico.

`TrendLineChart(points, modifier, unit, color)`: a line through `TrendPoint`s by day that fills its space, with no axes
and no gestures, a y range from the lowest value to the highest (as iOS's trend charts, `includesZero: false`), a dot
for a single day and nothing for none. Accessibility reads the range with the unit. Used by My Day's trends; later
phases add charts here when they need another shape. See `docs/design.md`.
