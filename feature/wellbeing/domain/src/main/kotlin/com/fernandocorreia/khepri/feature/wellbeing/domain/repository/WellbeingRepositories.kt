package com.fernandocorreia.khepri.feature.wellbeing.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit

/** Water, sleep, habits and reminders, live: nothing is cached or held. */
interface CareRepository {
    suspend fun care(): Outcome<Care>

    /** Makes [change] and answers with the page as it now stands. */
    suspend fun change(change: CareChange): Outcome<Care>
}

/** The private journal, live: nothing is cached or held. */
interface JournalRepository {
    suspend fun journal(): Outcome<Journal>

    suspend fun write(content: String, mood: Int?): Outcome<Unit>
}

/** The library the coach searches, live: nothing is cached or held. */
interface KnowledgeRepository {
    suspend fun library(): Outcome<Library>

    /** The passages that bear on [query], as the coach would find them. */
    suspend fun search(query: String): Outcome<List<SearchHit>>

    suspend fun document(id: String): Outcome<DocumentText>

    suspend fun addNote(title: String, body: String): Outcome<Unit>

    suspend fun upload(file: PickedFile): Outcome<Unit>

    suspend fun delete(id: String): Outcome<Unit>

    /** Has the server read one document again, when it gets to it. */
    suspend fun readAgain(id: String): Outcome<Unit>

    suspend fun readAllAgain(): Outcome<Unit>
}
