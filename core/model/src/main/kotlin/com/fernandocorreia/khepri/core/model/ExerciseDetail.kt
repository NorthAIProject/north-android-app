package com.fernandocorreia.khepri.core.model

/** One movement of the exercise catalog. [equipment] is "none" for bodyweight; [videoUrl] and [art] may be missing. */
public data class ExerciseDetail(
    val slug: String,
    val name: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val category: String = "",
    val equipment: String = "none",
    val difficulty: String = "",
    val instructions: String = "",
    val videoUrl: String? = null,
    val art: ExerciseArtwork? = null,
)

/** The movement drawn as poses: each frame is SVG path data in a square [size] units wide. [credit] goes under it. */
public data class ExerciseArtwork(val size: Int, val frames: List<String>, val credit: String)
