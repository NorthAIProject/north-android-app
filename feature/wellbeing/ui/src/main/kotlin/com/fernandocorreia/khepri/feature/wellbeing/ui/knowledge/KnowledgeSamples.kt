package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HitRun
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryCounts
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import java.time.Instant

internal val previewNow: Instant = Instant.parse("2026-10-14T12:00:00Z")

internal val previewLibrary =
    Library(
        listOf(
            LibraryDocument(
                "plan",
                "Knee plan from the physio",
                DocumentKind.Pdf,
                bytes = 184_000,
                DocumentStatus.Ready,
                createdAt = Instant.parse("2026-10-11T09:00:00Z"),
                readAt = Instant.parse("2026-10-11T09:01:00Z"),
            ),
            LibraryDocument(
                "note",
                "What hurts, and when",
                DocumentKind.Note,
                bytes = 620,
                DocumentStatus.Pending,
                createdAt = Instant.parse("2026-10-14T11:59:30Z"),
            ),
            LibraryDocument(
                "scan",
                "Race guide",
                DocumentKind.Pdf,
                bytes = 2_400_000,
                DocumentStatus.Failed,
                createdAt = Instant.parse("2026-10-13T12:00:00Z"),
                problem = "this document has no readable text in it",
            ),
        ),
        LibraryCounts(ready = 1, pending = 1, failed = 1),
    )

internal val previewHits =
    listOf(
        SearchHit(
            "plan",
            "Knee plan from the physio",
            listOf("Weeks 1–4", "Strength"),
            listOf(
                HitRun("Keep the ", matched = false),
                HitRun("knee", matched = true),
                HitRun(" over the toe, and stop at the first pain. Three sets of eight, slow on the way down.", false),
            ),
        ),
        SearchHit(
            "note",
            "What hurts, and when",
            emptyList(),
            listOf(HitRun("The left ", matched = false), HitRun("knee", matched = true), HitRun(", on stairs.", false)),
        ),
    )
