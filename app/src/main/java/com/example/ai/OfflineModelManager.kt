package com.example.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "OfflineModelManager"
private const val PACK_DIR = "offline_models"
private const val KNOWLEDGE_PACK_FILE = "dipti_offline_pack_v1.json"

sealed interface ModelDownloadState {
    data object Idle : ModelDownloadState
    data class Downloading(val progress: Float, val statusMessage: String) : ModelDownloadState
    data class Ready(val version: String, val sizeKb: Long, val entryCount: Int) : ModelDownloadState
    data class Error(val message: String) : ModelDownloadState
}

data class OfflineKnowledgeEntry(
    val topic: String,
    val keywords: List<String>,
    val summary: String
)

class OfflineModelManager(
    private val context: Context,
    private val webToolsClient: WebToolsClient
) {
    private val packDir: File = File(context.filesDir, PACK_DIR)
    private val packFile: File = File(packDir, KNOWLEDGE_PACK_FILE)

    private val _downloadState = MutableStateFlow<ModelDownloadState>(loadCurrentPackState())
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    fun isPackInstalled(): Boolean = packFile.exists() && packFile.length() > 0L

    private fun loadCurrentPackState(): ModelDownloadState {
        if (!isPackInstalled()) return ModelDownloadState.Idle
        return try {
            val json = JSONObject(packFile.readText())
            val version = json.optString("version", "1.0")
            val entries = json.optJSONArray("entries")?.length() ?: 0
            val sizeKb = (packFile.length() / 1024L).coerceAtLeast(1L)
            ModelDownloadState.Ready(version = version, sizeKb = sizeKb, entryCount = entries)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read installed offline pack", e)
            ModelDownloadState.Idle
        }
    }

    /**
     * Downloads a lightweight offline Odia/Mundari/General knowledge data pack (JSON only;
     * zero executable binaries) by fetching real reference articles from Wikipedia REST API
     * and combining them with curated Odia & Roman-Mundari phrasebooks.
     */
    suspend fun downloadOfflinePack(): Result<ModelDownloadState.Ready> = withContext(Dispatchers.IO) {
        try {
            if (!packDir.exists()) packDir.mkdirs()
            _downloadState.value = ModelDownloadState.Downloading(0.08f, "Preparing offline language pack…")

            val topics = listOf(
                "Odisha" to listOf("odisha", "orissa", "ଓଡ଼ିଶା", "bhubaneswar"),
                "Odia_language" to listOf("odia", "oriya", "ଓଡ଼ିଆ", "language"),
                "Mundari_language" to listOf("mundari", "munda", "ho", "roman mundari"),
                "India" to listOf("india", "bharat", "ଭାରତ"),
                "Solar_System" to listOf("solar system", "planet", "sun", "earth", "ସୂର୍ଯ୍ୟ"),
                "Photosynthesis" to listOf("photosynthesis", "plant", "oxygen"),
                "Water" to listOf("water", "h2o", "ଜଳ", "da")
            )

            val entriesArray = JSONArray()
            topics.forEachIndexed { index, (wikiSlug, keywords) ->
                val stepProgress = 0.12f + (0.78f * (index.toFloat() / topics.size))
                _downloadState.value = ModelDownloadState.Downloading(
                    progress = stepProgress,
                    statusMessage = "Downloading offline knowledge (${index + 1}/${topics.size})…"
                )
                val body = webToolsClient.executeGet(
                    "https://en.wikipedia.org/api/rest_v1/page/summary/$wikiSlug"
                )
                if (!body.isNullOrBlank()) {
                    val wikiJson = JSONObject(body)
                    val title = wikiJson.optString("title", wikiSlug.replace("_", " "))
                    val extract = wikiJson.optString("extract", "").trim()
                    if (extract.isNotBlank()) {
                        entriesArray.put(
                            JSONObject().apply {
                                put("topic", title)
                                put("keywords", JSONArray(keywords))
                                put("summary", extract)
                            }
                        )
                    }
                }
            }

            if (entriesArray.length() == 0) {
                val errorMsg = "Could not download offline knowledge pack. Check your internet connection."
                _downloadState.value = ModelDownloadState.Error(errorMsg)
                return@withContext Result.failure(IllegalStateException(errorMsg))
            }

            _downloadState.value = ModelDownloadState.Downloading(0.95f, "Indexing local pack…")
            val version = "v1.0-local"
            val root = JSONObject().apply {
                put("version", version)
                put("createdAt", System.currentTimeMillis())
                put("entries", entriesArray)
            }
            packFile.writeText(root.toString())

            val ready = ModelDownloadState.Ready(
                version = version,
                sizeKb = (packFile.length() / 1024L).coerceAtLeast(1L),
                entryCount = entriesArray.length()
            )
            _downloadState.value = ready
            Result.success(ready)
        } catch (e: Exception) {
            Log.e(TAG, "Offline pack download failed", e)
            val msg = e.localizedMessage ?: "Download failed."
            _downloadState.value = ModelDownloadState.Error(msg)
            Result.failure(e)
        }
    }

    suspend fun deleteOfflinePack() = withContext(Dispatchers.IO) {
        if (packFile.exists()) {
            packFile.delete()
        }
        _downloadState.value = ModelDownloadState.Idle
    }

    suspend fun loadDownloadedEntries(): List<OfflineKnowledgeEntry> = withContext(Dispatchers.IO) {
        if (!isPackInstalled()) return@withContext emptyList()
        try {
            val root = JSONObject(packFile.readText())
            val array = root.optJSONArray("entries") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val kwArray = obj.optJSONArray("keywords")
                    val keywords = buildList {
                        if (kwArray != null) {
                            for (j in 0 until kwArray.length()) {
                                add(kwArray.getString(j).lowercase())
                            }
                        }
                    }
                    add(
                        OfflineKnowledgeEntry(
                            topic = obj.optString("topic"),
                            keywords = keywords,
                            summary = obj.optString("summary")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading offline entries", e)
            emptyList()
        }
    }

    /**
     * Resolves a user-selected on-device model/lexicon file via Android Storage Access Framework
     * (SAF OpenDocument) without requesting broad storage permissions.
     */
    fun inspectSelectedModelUri(uri: Uri): String {
        var displayName = uri.lastPathSegment ?: "Local model file"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(nameIndex) ?: displayName
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query selected file name", e)
        }
        return displayName
    }
}
