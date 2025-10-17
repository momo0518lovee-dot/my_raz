package com.example.my_raz.network

import android.util.Log
import ai.z.openapi.ZhipuAiClient
import ai.z.openapi.core.Constants
import ai.z.openapi.service.image.CreateImageRequest
import ai.z.openapi.service.model.ChatCompletionCreateParams
import ai.z.openapi.service.model.ChatMessage
import ai.z.openapi.service.model.ChatMessageRole
import com.example.my_raz.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AiApiHandler {

    private val zhipuAiClient: ZhipuAiClient by lazy {
        ZhipuAiClient.builder().apiKey(BuildConfig.BIG_MODEL_API_KEY).build()
    }

    suspend fun createChatCompletion(prompt: String): String? = withContext(Dispatchers.IO) {
        try {
            val request = ChatCompletionCreateParams.builder()
                .model("glm-4") // Use the appropriate model
                .messages(listOf(ChatMessage.builder().role(ChatMessageRole.USER.value()).content(prompt).build()))
                .build()
            val response = zhipuAiClient.chat().createChatCompletion(request)
            if (response.isSuccess()) {
                response.data?.choices?.firstOrNull()?.message?.content?.toString()
            } else {
                Log.e("AiApiHandler", "ZhipuAI Chat API Error: ${response.error?.message} (Code: ${response.error?.code})")
                null
            }
        } catch (e: Exception) {
            Log.e("AiApiHandler", "ZhipuAI SDK call failed for Chat", e)
            null
        }
    }

    suspend fun createImage(prompt: String): String? = withContext(Dispatchers.IO) {
        try {
            Log.d("AiApiHandler", "Generating image with prompt: $prompt")
            val request = CreateImageRequest.builder()
                .model(Constants.ModelCogView3)
                .prompt(prompt)
                .build()

            val response = zhipuAiClient.images().createImage(request)

            if (response.isSuccess()) {
                val innerData = response.data?.data
                val imageUrl = if (innerData != null && innerData.size > 0) {
                    innerData[0].url
                } else {
                    null
                }
                Log.d("AiApiHandler", "Image generated successfully: $imageUrl")
                imageUrl
            } else {
                Log.e("AiApiHandler", "ZhipuAI Image API Error: ${response.error?.message} (Code: ${response.error?.code})")
                null
            }
        } catch (e: Exception) {
            Log.e("AiApiHandler", "ZhipuAI SDK call failed during image generation", e)
            null
        }
    }
}
