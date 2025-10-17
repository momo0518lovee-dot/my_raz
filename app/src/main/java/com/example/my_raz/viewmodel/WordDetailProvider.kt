package com.example.my_raz.viewmodel

import android.util.Log
import com.example.my_raz.model.Word
import com.example.my_raz.network.AiApiHandler
import com.example.my_raz.viewmodel.uistate.WordDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WordDetailProvider(
    private val aiApiHandler: AiApiHandler,
    private val coroutineScope: CoroutineScope
) {

    private val _wordDetails = MutableStateFlow<WordDetails?>(null)
    val wordDetails = _wordDetails.asStateFlow()

    private val _isWordDetailLoading = MutableStateFlow(false)
    val isWordDetailLoading = _isWordDetailLoading.asStateFlow()

    private val _wordDetailError = MutableStateFlow<String?>(null)
    val wordDetailError = _wordDetailError.asStateFlow()

    fun fetch(word: Word) {
        coroutineScope.launch {
            _isWordDetailLoading.value = true
            _wordDetails.value = null
            _wordDetailError.value = null
            try {
                val ipaPrompt = "请给出单词 '${word.text}' 的美式英语国际音标 (IPA)，并只返回音标，例如 /wɜːrd/ 或 [wɜːrd]。不要包含任何额外的解释。"
                val sentencesPrompt = "请为单词 '${word.text}' 创作3个适合6-8岁孩子阅读的、全新的英文例句。请只返回例句，每个例句占一行，不要带序号。"
                val etymologyPrompt = "请用通俗易懂的中文，解释单词 '${word.text}' 的词根、前缀和后缀，并举1-2个包含相同词根的单词作为例子。如果这个单词过于简单，没有可分析的词根，请直接返回'这个单词很简单，没有可分析的词根词缀。'"
                val imagePrompt = "A cute and simple cartoon of a ${word.text}, suitable for a 6-year-old child, clean background."

                val ipaDeferred = async(Dispatchers.IO) { aiApiHandler.createChatCompletion(ipaPrompt) }
                val sentencesDeferred = async(Dispatchers.IO) { aiApiHandler.createChatCompletion(sentencesPrompt) }
                val etymologyDeferred = async(Dispatchers.IO) { aiApiHandler.createChatCompletion(etymologyPrompt) }
                val imageDeferred = async(Dispatchers.IO) { aiApiHandler.createImage(imagePrompt) }

                val ipaResult = ipaDeferred.await()
                val sentencesResult = sentencesDeferred.await()
                val etymologyResult = etymologyDeferred.await()
                val imageUrlResult = imageDeferred.await()

                val sentences = sentencesResult?.lines()?.filter { it.isNotBlank() } ?: emptyList()
                _wordDetails.value = WordDetails(
                    ipa = ipaResult?.trim(),
                    newSentences = sentences,
                    etymology = etymologyResult?.trim(),
                    imageUrl = imageUrlResult
                )

            } catch (e: Exception) {
                Log.e("WordDetailProvider", "Failed to fetch word details", e)
                _wordDetailError.value = "加载详情时发生未知错误: ${e.message}"
            } finally {
                _isWordDetailLoading.value = false
            }
        }
    }

    fun clear() {
        _wordDetails.value = null
        _wordDetailError.value = null
    }
}
