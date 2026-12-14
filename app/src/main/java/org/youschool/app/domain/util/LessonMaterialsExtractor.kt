package org.youschool.app.domain.util

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.youschool.app.core.network.dto.FileDto
import org.youschool.app.core.network.dto.PartDto
import org.youschool.app.domain.model.LessonLink

object LessonMaterialsExtractor {

    fun extractClassroom(classroomName: String?, classroomShortName: String?): String? {
        val full = classroomName?.trim()?.takeIf { it.isNotEmpty() }
        val short = classroomShortName?.trim()?.takeIf { it.isNotEmpty() }
        return full ?: short
    }

    fun extractClassworkFiles(parts: List<PartDto>): List<FileDto> {
        val result = mutableListOf<FileDto>()
        val seenIds = mutableSetOf<Long>()
        for (part in parts) {
            if (part.cat?.trim()?.equals("DZ", ignoreCase = true) == true) continue
            for (variant in part.variant) {
                for (file in variant.file) {
                    val fileId = file.id ?: continue
                    val fileName = file.fileName?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    if (seenIds.add(fileId)) {
                        result.add(file.copy(fileName = fileName, variantId = variant.id))
                    }
                }
            }
        }
        return result
    }

    fun extractLinks(linkElement: JsonElement?, meetElement: JsonElement?): List<LessonLink> {
        val links = mutableListOf<LessonLink>()
        val seenUrls = mutableSetOf<String>()

        fun addIfValid(rawUrl: String?, rawTitle: String?, isMeeting: Boolean) {
            val url = rawUrl?.trim().orEmpty()
            if (!isHttpUrl(url)) return
            if (!seenUrls.add(url)) return
            val defaultTitle = if (isMeeting) "Онлайн-урок" else extractHostLabel(url)
            val title = rawTitle?.trim()?.takeIf { it.isNotEmpty() } ?: defaultTitle
            links.add(LessonLink(title = title, url = url, isMeeting = isMeeting))
        }

        fun parseLinkObject(obj: JsonObject, isMeeting: Boolean) {
            val url = firstStringField(obj, "url", "link", "href", "joinUrl", "join_url", "meetingUrl", "value")
            val title = firstStringField(obj, "name", "title", "description", "label", "text")
            addIfValid(url, title, isMeeting)
        }

        if (meetElement != null) {
            when (meetElement) {
                is JsonPrimitive -> addIfValid(meetElement.contentOrNull, null, isMeeting = true)
                is JsonObject -> parseLinkObject(meetElement, isMeeting = true)
                is JsonArray -> {
                    for (item in meetElement) {
                        when (item) {
                            is JsonPrimitive -> addIfValid(item.contentOrNull, null, isMeeting = true)
                            is JsonObject -> parseLinkObject(item, isMeeting = true)
                            else -> Unit
                        }
                    }
                }
            }
        }

        if (linkElement != null) {
            when (linkElement) {
                is JsonPrimitive -> addIfValid(linkElement.contentOrNull, null, isMeeting = false)
                is JsonObject -> parseLinkObject(linkElement, isMeeting = false)
                is JsonArray -> {
                    for (item in linkElement) {
                        when (item) {
                            is JsonPrimitive -> addIfValid(item.contentOrNull, null, isMeeting = false)
                            is JsonObject -> parseLinkObject(item, isMeeting = false)
                            else -> Unit
                        }
                    }
                }
            }
        }

        return links
    }

    fun normalizeRating(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "-" || trimmed == "0" || trimmed == "0/0") {
            return null
        }
        return trimmed
    }

    private fun firstStringField(obj: JsonObject, vararg keys: String): String? {
        for (key in keys) {
            val value = (obj[key] as? JsonPrimitive)?.contentOrNull?.trim()
            if (!value.isNullOrEmpty()) return value
        }
        return null
    }

    private fun isHttpUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    private fun extractHostLabel(url: String): String {
        val withoutScheme = url.substringAfter("://", url)
        val host = withoutScheme.substringBefore('/').substringBefore('?').removePrefix("www.")
        return host.ifBlank { "Ссылка" }
    }
}
