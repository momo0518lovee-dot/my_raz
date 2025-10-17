package com.example.my_raz.viewmodel

import android.util.Log
import com.example.my_raz.data.WordRepository
import com.example.my_raz.model.Word
import com.example.my_raz.network.AiApiHandler
import com.example.my_raz.viewmodel.uistate.AiQuiz
import com.example.my_raz.viewmodel.uistate.AiSentenceList
import com.example.my_raz.viewmodel.uistate.ExamMode
import com.example.my_raz.viewmodel.uistate.ExamQuestion
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import kotlin.random.Random

class QuestionGenerator(
    private val repository: WordRepository,
    private val aiApiHandler: AiApiHandler,
    private val gson: Gson = Gson()
) {

    companion object {
        const val OPTION_COUNT = 4
        const val AI_QUIZ_WORD_COUNT = 5
        const val EXAM_GROUP_SIZE = 10
    }

    suspend fun prepareStandardExam(examMode: ExamMode, wordsForLevel: List<Word>, levelId: String): List<ExamQuestion> {
        val wordsForExamSource = if (levelId.equals(WordRepository.WRONG_WORDS_LEVEL_ID, ignoreCase = true)) {
            repository.getWordsToReviewForExam().distinctBy { it.id }
        } else {
            wordsForLevel
        }
        val shuffledWordsForExam = wordsForExamSource.shuffled().take(EXAM_GROUP_SIZE)
        if (shuffledWordsForExam.isEmpty()) throw Exception("没有可供考试的单词。")

        val allWordsForDistractors = repository.getAllWords()
        if (allWordsForDistractors.size < OPTION_COUNT) {
            throw Exception("单词库总词量不足，无法生成选项。")
        }

        return when (examMode) {
            ExamMode.RECOGNITION -> shuffledWordsForExam.map { ExamQuestion.Recognition(it) }
            ExamMode.LISTENING -> generateListeningQuestions(shuffledWordsForExam, allWordsForDistractors)
            ExamMode.FILL_IN_THE_BLANK -> generateAiFillInTheBlankQuestions(shuffledWordsForExam, allWordsForDistractors)
            else -> throw Exception("不支持的非 AI 考试模式。")
        }
    }

    private fun generateListeningQuestions(examWords: List<Word>, allWords: List<Word>): List<ExamQuestion> {
        return examWords.mapNotNull { correctWord ->
            val distractors = allWords.filter { it.text != correctWord.text }.shuffled().take(OPTION_COUNT - 1)
            if (distractors.size < OPTION_COUNT - 1) return@mapNotNull null
            val options = (distractors + correctWord).shuffled()
            ExamQuestion.Listening(correctWord, options)
        }
    }

    private suspend fun generateAiFillInTheBlankQuestions(examWords: List<Word>, allWords: List<Word>): List<ExamQuestion> {
        val aiSentences = fetchAiSentencesForWords(examWords.filter { it.exampleSentence.isNullOrBlank() })
        return examWords.mapNotNull { correctWord ->
            val sentence = aiSentences[correctWord.text.lowercase()] ?: correctWord.exampleSentence
            if (sentence.isNullOrBlank() || !sentence.contains(correctWord.text, ignoreCase = true)) {
                return@mapNotNull null
            }
            val distractors = allWords.filter { it.text != correctWord.text }.shuffled().take(OPTION_COUNT - 1)
            if (distractors.size < OPTION_COUNT - 1) return@mapNotNull null
            val options = (distractors + correctWord).shuffled()
            val sentenceWithBlank = sentence.replace(correctWord.text, "_____", ignoreCase = true)
            ExamQuestion.FillInTheBlank(correctWord, options, sentenceWithBlank)
        }
    }

    suspend fun generateAiQuiz(wordsForLevel: List<Word>): List<ExamQuestion> {
        val wordsForStory = wordsForLevel.shuffled().take(AI_QUIZ_WORD_COUNT)
        if (wordsForStory.size < AI_QUIZ_WORD_COUNT) {
            throw Exception("当前级别单词数量不足，无法生成AI考题。")
        }
        val wordListString = wordsForStory.joinToString(", ") { it.text }
        val storyPrompt = "请你扮演一位专业的少儿英语出题老师。请用以下这几个单词：'$wordListString'，创作一篇适合8-10岁孩子阅读的、不超过150个单词的英文小故事。故事内容必须健康、积极、有趣。"
        val storyResponse = aiApiHandler.createChatCompletion(storyPrompt) ?: throw Exception("生成故事失败，请检查网络或稍后重试。")

        val questionsPrompt = """请根据以下英文故事：\n\n`${storyResponse}`\n\n为这个故事出3道英文单项选择题，考察孩子对故事内容的理解。请遵循以下要求：\n1. 每道题有4个选项。\n2. 只有一个正确答案。\n3. 题目和选项都必须是英文。\n4. 必须严格按照以下JSON格式返回，不要包含任何额外的解释或标记：\n{\n  "questions": [\n    {\n      "question": "问题1的题干",\n      "options": ["选项A", "选项B", "选项C", "选项D"],\n      "correct_answer_index": 0\n    }\n  ]\n}\n"""
        val questionsResponse = aiApiHandler.createChatCompletion(questionsPrompt) ?: throw Exception("生成题目失败，请检查网络或稍后重试。")

        return try {
            val cleanedJson = extractJson(questionsResponse)
            val quizData = gson.fromJson(cleanedJson, AiQuiz::class.java)
            val container = ExamQuestion.AiQuizContainer(AiQuiz(story = storyResponse, questions = quizData.questions))
            listOf(container)
        } catch (e: JsonSyntaxException) {
            Log.e("QuestionGenerator", "Failed to parse AI questions JSON", e)
            throw Exception("无法解析AI返回的题目格式。", e)
        }
    }

    suspend fun prepareAiReinforcedPractice(): List<ExamQuestion> {
        val reviewWords = repository.getWordsToReviewForExam().distinctBy { it.id }
        if (reviewWords.isEmpty()) {
            throw Exception("错题库是空的，太棒了！")
        }

        val allWords = repository.getAllWords()
        val questions = mutableListOf<ExamQuestion>()
        val aiSentenceMap = fetchAiSentencesForWords(reviewWords.filter { it.exampleSentence.isNullOrBlank() })

        reviewWords.shuffled().forEach { word ->
            val questionTypes = (0..2).shuffled()
            for (type in questionTypes) {
                val q: ExamQuestion? = when (type) {
                    0 -> createFillWordPartQuestion(word) // Replaced Dictation
                    1 -> {
                        val distractors = allWords.filter { it.text != word.text }.shuffled().take(OPTION_COUNT - 1)
                        if (distractors.size == OPTION_COUNT - 1) ExamQuestion.ChineseToEnglishSelection(word, (distractors + word).shuffled()) else null
                    }
                    else -> {
                        val sentence = aiSentenceMap[word.text.lowercase()] ?: word.exampleSentence
                        if (!sentence.isNullOrBlank() && sentence.contains(word.text, ignoreCase = true)) {
                            val distractors = allWords.filter { it.text != word.text }.shuffled().take(OPTION_COUNT - 1)
                            if (distractors.size == OPTION_COUNT - 1) {
                                val sentenceWithBlank = sentence.replace(word.text, "_____", ignoreCase = true)
                                ExamQuestion.FillInTheBlank(word, (distractors + word).shuffled(), sentenceWithBlank)
                            } else null
                        } else null
                    }
                }
                if (q != null) {
                    questions.add(q)
                    break
                }
            }
        }
        if(questions.isEmpty()) throw Exception("无法为错题生成有效的强化练习。")
        return questions.shuffled()
    }
    
    private fun createFillWordPartQuestion(word: Word): ExamQuestion.FillWordPart? {
        val text = word.text
        if (text.length < 3) return null // Too short to make a meaningful blank

        // Determine which part to blank out (e.g., 1/3 of the word)
        val blankLength = (text.length / 3).coerceAtLeast(1)
        val blankStartIndex = Random.nextInt(0, text.length - blankLength)
        val blankedPart = text.substring(blankStartIndex, blankStartIndex + blankLength)

        // Create the word with a blank
        val wordWithBlank = text.replaceRange(blankStartIndex, blankStartIndex + blankLength, "_".repeat(blankLength))

        // Generate distractor options
        val distractors = mutableSetOf<String>()
        val alphabet = ('a'..'z').joinToString("")
        while (distractors.size < OPTION_COUNT - 1) {
            val randomPart = (1..blankLength).map { alphabet.random() }.joinToString("")
            if (randomPart != blankedPart) {
                distractors.add(randomPart)
            }
        }

        val options = (distractors + blankedPart).shuffled()

        return ExamQuestion.FillWordPart(word, wordWithBlank, options, blankedPart)
    }

    private fun extractJson(rawResponse: String): String {
        val startIndex = rawResponse.indexOf('{')
        val endIndex = rawResponse.lastIndexOf('}')
        if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
            return rawResponse.substring(startIndex, endIndex + 1)
        }
        // Fallback for cases where the response might be just the JSON without markers
        if (rawResponse.trim().startsWith("{") && rawResponse.trim().endsWith("}")) {
            return rawResponse.trim()
        }
        throw JsonSyntaxException("No valid JSON object found in the response")
    }

    private suspend fun fetchAiSentencesForWords(words: List<Word>): Map<String, String> {
        if (words.isEmpty()) return emptyMap()
        val wordListJson = gson.toJson(words.map { it.text })
        val prompt = """你是一位专业的少儿英语出题老师。请为以下 JSON 数组中的每一个单词，创作一个适合8-10岁儿童理解的、全新的、地道的英文例句。请确保每个例句都清晰地使用了对应的单词。请严格按照 JSON 格式返回结果，不要添加任何额外的解释或标记。\n\n输入：\n$wordListJson\n\n输出格式示例：\n{\n  "sentences": [\n    {"word": "apple", "sentence": "I ate a red apple for a snack."}\n  ]\n}\n"""
        val aiResponse = aiApiHandler.createChatCompletion(prompt)
        if (aiResponse != null) {
            try {
                val cleanedJson = extractJson(aiResponse)
                val type = object : TypeToken<AiSentenceList>() {}.type
                val aiSentences: AiSentenceList = gson.fromJson(cleanedJson, type)
                return aiSentences.sentences.associateBy({ it.word.lowercase() }, { it.sentence })
            } catch (e: Exception) {
                Log.e("QuestionGenerator", "Failed to parse AI sentences.", e)
            }
        }
        return emptyMap()
    }
}
