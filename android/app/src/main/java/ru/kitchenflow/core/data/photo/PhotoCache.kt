package ru.kitchenflow.core.data.photo

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotoCache @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dir = File(context.cacheDir, "recipe_photos").apply { mkdirs() }

    fun get(recipeId: String, version: Long): ByteArray? {
        val file = file(recipeId, version)
        if (!file.exists()) return null
        return runCatching { file.readBytes() }.getOrNull()
    }

    fun put(recipeId: String, version: Long, bytes: ByteArray) {
        runCatching {
            dir.mkdirs()
            val safe = recipeId.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith("${safe}_") && file.name != "${safe}_$version.jpg") {
                    file.delete()
                }
            }
            file(recipeId, version).writeBytes(bytes)
        }
    }

    fun clearFor(recipeId: String) {
        runCatching {
            val safe = recipeId.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith("${safe}_")) file.delete()
            }
        }
    }

    fun clearAll() {
        runCatching {
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun file(recipeId: String, version: Long): File {
        val safe = recipeId.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
        return File(dir, "${safe}_$version.jpg")
    }
}
