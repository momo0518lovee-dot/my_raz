package com.example.my_raz.model

// Data class that mirrors the structure of the JSON file.
// 'id' is removed as it doesn't exist in the JSON source.
data class WordJson(
    val text: String,
    val chineseMeaning: String,
    val exampleSentence: String? = null
)

// The final, robust data class for use in the app.
// The repository will now be responsible for generating a unique ID.
data class Word(
    val id: Int,
    val text: String,
    val chineseMeaning: String,
    val level: String,
    val exampleSentence: String? = null
)
