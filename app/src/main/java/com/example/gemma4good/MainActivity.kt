package com.example.gemma4good

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
// CORRECT IMPORTS for local inference
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private var llmInference: LlmInference? = null
    val messages = mutableStateListOf<Pair<String, String>>()
    var isLoading by mutableStateOf(false)
    var isReady by mutableStateOf(false)

    init {
        setupModel()
    }

    private fun setupModel() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val options = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath("gemma4_e2b.task") // Path relative to assets
                    .setMaxTokens(1024)
                    .build()

                // This line is where the 'Activation Exception' usually happens
                llmInference = LlmInference.createFromOptions(getApplication(), options)
                isReady = true
            } catch (e: Exception) {
                e.printStackTrace() // Look at Logcat for the specific native error
                withContext(Dispatchers.Main) {
                    messages.add("System" to "Activation Failed: ${e.message}")
                }
            }
        }
    }

    fun sendMessage(userMsg: String) {
        if (!isReady) return
        messages.add("You" to userMsg)
        messages.add("Gemma" to "")
        val lastIndex = messages.size - 1
        isLoading = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // FIXED: LlmInference uses a listener-based callback or generateResponse.
                // To simulate a stream with the Task API, we use generateResponseAsync
                // or the standard generateResponse for now.
                val response = llmInference?.generateResponse(userMsg)

                withContext(Dispatchers.Main) {
                    messages[lastIndex] = "Gemma" to (response ?: "No response")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    messages[lastIndex] = "Gemma" to "Error: ${e.localizedMessage}"
                }
            } finally {
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
    }
}