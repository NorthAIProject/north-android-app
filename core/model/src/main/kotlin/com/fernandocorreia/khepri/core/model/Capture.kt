package com.fernandocorreia.khepri.core.model

/**
 * One thing the model read in a sentence. [source] is the words it came from; [kind] is the server's label ("water",
 * "food", ...). [problem] says why it cannot be saved, and such an item is never sent back.
 */
public data class CaptureItem(
    public val kind: String,
    public val source: String,
    public val uncertain: Boolean = false,
    public val problem: String? = null,
)

/** What was read in a sentence; [unparsed] are the parts it could not place. */
public interface CaptureReading {
    public val items: List<CaptureItem>
    public val unparsed: List<String>
}

/** How many of the items asked for were saved. */
public data class CaptureOutcome(public val written: Int, public val failed: Int)
