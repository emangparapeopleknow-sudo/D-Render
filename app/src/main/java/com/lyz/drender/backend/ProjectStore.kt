package com.lyz.drender.backend

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ProjectStore(context: Context) {
    private val rootDir = File(context.filesDir, "projects").apply { mkdirs() }

    fun saveProject(
        slug: String,
        title: String,
        genre: String,
        story: String,
        styleTier: String,
        html: String
    ): File {
        val safeSlug = slug.lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(40).ifBlank { "game_burik" }
        val projDir = File(rootDir, safeSlug).apply { mkdirs() }
        File(projDir, "assets/sound").apply { mkdirs() }
            .let { File(it, "README.txt").writeText("Taruh file SFX (.wav/.mp3/.ogg) di folder ini.") }
        File(projDir, "assets/textures").apply { mkdirs() }
            .let { File(it, "README.txt").writeText("Taruh foto tekstur NPC/dinding (128x128 / 512x512) di folder ini.") }
        File(projDir, "naskah.txt").writeText(story)
        File(projDir, "index.html").writeText(html)
        val meta = JSONObject()
            .put("slug", safeSlug)
            .put("title", title)
            .put("genre", genre)
            .put("styleTier", styleTier)
            .put("story", story)
            .put("updatedAt", System.currentTimeMillis())
        File(projDir, "meta.json").writeText(meta.toString(2))
        return projDir
    }

    fun readProjectHtml(slug: String): String {
        val file = File(File(rootDir, slug), "index.html")
        return if (file.exists()) file.readText() else ""
    }

    fun listProjectsJson(): String {
        val arr = JSONArray()
        rootDir.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.lastModified() }?.forEach { dir ->
            val metaFile = File(dir, "meta.json")
            val meta = if (metaFile.exists()) {
                try { JSONObject(metaFile.readText()) } catch (_: Exception) { JSONObject() }
            } else JSONObject()
            val files = JSONArray()
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                files.put(f.relativeTo(dir).path)
            }
            arr.put(
                JSONObject()
                    .put("slug", dir.name)
                    .put("title", meta.optString("title", dir.name))
                    .put("genre", meta.optString("genre", "Custom"))
                    .put("styleTier", meta.optString("styleTier", "ps1_photobash"))
                    .put("files", files)
            )
        }
        return arr.toString()
    }
}
