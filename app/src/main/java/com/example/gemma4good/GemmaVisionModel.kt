package com.example.gemma4good

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class GemmaViewModel(application: Application) : AndroidViewModel(application) {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    val messages = mutableStateListOf<Pair<String, String>>()

    val isLoading = mutableStateOf(false)
    val isReady = mutableStateOf(false)

    init {
        setupModel()
    }


    private fun setupModel(): Unit {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val modelName = "gemma-4-E2B-it.litertlm"
                val context: Context = getApplication<Application>().applicationContext
                val modelFile = File(context.filesDir, modelName)

                if (!modelFile.exists()) {
                    withContext(Dispatchers.Main) {
                        messages.add("System" to "Extracting model... please wait.")
                    }
                    context.assets.open(modelName).use { inputStream ->
                        FileOutputStream(modelFile).use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                }

                val engineConfig = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.CPU()
                )

                engine = Engine(engineConfig)
                engine?.initialize()

                conversation = engine?.createConversation()

                isReady.value = true

                withContext(Dispatchers.Main) {
                    messages.add("System" to "LiteRT Model Ready on CPU!")
                }


            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    messages.add("System" to "Activation Failed: ${e.message}")
                }
            }
            Unit
        }
    }

    fun sendMessage(userMsg: String): Unit {
        if (!isReady.value || conversation == null) return

        messages.add("You" to userMsg)
        messages.add("Gemma" to "Thinking...")

        isLoading.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val responseMessage = conversation?.sendMessage(userMsg)
                val responseText = responseMessage?.toString() ?: ""

                withContext(Dispatchers.Main) {
                    val lastIndex = messages.size - 1
                    if (lastIndex >= 0 && messages[lastIndex].first == "Gemma") {
                        messages[lastIndex] = "Gemma" to responseText
                    }
                    isLoading.value = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    val lastIndex = messages.size - 1
                    messages[lastIndex] = "Gemma" to "Error: ${e.localizedMessage}"
                    isLoading.value = false
                }
            }

            // FIX: Explicitly end the lambda with Unit
            Unit
        }
    }
}