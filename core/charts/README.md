# :core:charts

Charts drawn with Vico (`com.patrykandpatrick.vico:compose`), themed from `KhepriTheme`. The only module that depends
on Vico.

`TrendLineChart(points, rangeLabel, modifier, unit, color)`: a line through `TrendPoint`s (an `Instant` and a value)
spaced by time, so two readings on one day both show, that fills its space, with no axes and no gestures, a monotone
cubic (Fritsch–Carlson, `MonotoneCurve.kt`, iOS `.monotone`: no overshoot, flat stretches stay flat), a y range from
the lowest value to the highest (as iOS's trend charts, `includesZero: false`), a dot for a single point and nothing
for none. Accessibility reads the caller's localised `rangeLabel(low, high)` ("Range 71.4 to 72.9 kg"); a single value
reads alone. `keepsLevel` leaves the room `MarkedLineChart` leaves, so a small change stays small (the lines beside a
lift and a girth in Training Stats). Used by My Day's trends; later phases add charts here when they need another shape. See `docs/design.md`.

The training stats shapes are stateless and take plain values. The caller writes every label, number and accessibility
description (so units and language are its job) and each chart is one element for accessibility services, except
`BandBarChart`, which reads a row at a time. Colours come from `KhepriTheme`: the signal colour for the data, the
muted foreground for marks. Grid lines are solid hairlines and never dashed, so they cannot pass for a rule. All of them
mirror in a right-to-left layout.

- `MarkedLineChart(points, description, dateLabel, valueLabel, modifier, rawPoints, rules)`: a straight line on a true
  day axis, a ringed dot on `marked` days, an optional dots-only series under the line (weigh-ins under the weight
  trend) and dashed `DateRule`s with a short label. Vico.
- `LoadBars(weeks, description, valueLabel, modifier)`: a bar a week, the last hatched (the running week), and a line
  through the weeks that carry a `usual` value, which ends where they end. Vico; the week labels are drawn by a
  decoration, because Vico's axis cuts the last label short.
- `WeekColumns(weeks, description, modifier, rules)`: planned against done as stacked blocks, filled done, hollow not
  done, dashed in the running week, a dashed floor where nothing was planned. Canvas: Vico has no hollow or dashed
  stacked blocks.
- `BandBarChart(rows, modifier, scaleMax)` and `PairedBars(first, second, description, modifier)`: horizontal bars with
  their labels as text above them, which wrap at large font sizes. Layout and Canvas: Vico has no horizontal bars.

The Insights shapes take the server's own labels, evenly spaced, and are all Canvas (Vico draws neither a broken line,
a reversed axis nor a donut):

- `SeriesBars(labels, series, description, valueLabel, modifier, band, target, faded)`: bars from zero, side by side
  for more than one series, over an optional shaded band (the usual range) and under an optional dashed target.
- `SeriesLines(labels, series, description, valueLabel, modifier, scale, dots, reversed)`: a monotone line that a null
  value breaks, so a day with nothing logged is a gap and never a zero. `reversed` puts less on top, for a pace.
- `DonutChart(slices, description, modifier)`: parts of a whole. The caller lists the names beside marks of the colours.
- `AreaTrendChart(points, description, modifier, color, fromZero)`: a straight line over a fading area with a dot on
  the last value, on a true day axis, from zero or around its values, and only the dot for one value. Fitness's steps
  and VO2 max.
- `Sparkline(values, modifier, color, scale, dots)`: a small line beside its number, silent to accessibility services.

- `AreaBars(days, description, height, modifier)`: a day's training, food and check-in as stacked blocks, present or not,
  with `AreaLegend`. Colours can be given, for a picture that has its own. Used by the recap, its picture and Today.

`SeriesPlot` is the frame the first two share: five labels at most (three from font scale 1.5), counted from the first,
and a legend for more than one series.

Week charts keep at most four labels (two from font scale 1.5), counted back from the running week, and never spread
fewer than six weeks over the whole width. `ValueScale.kt` picks the axis: steps of 1, 2 or 5 times a power of ten.
Vico keeps measured text by words and style alone, so `StillChartHost` rebuilds the chart when the font scale changes.
