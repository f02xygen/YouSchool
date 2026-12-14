package org.youschool.app.domain.util

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.youschool.app.core.network.dto.FileDto
import org.youschool.app.core.network.dto.PartDto
import org.youschool.app.core.network.dto.VariantDto

class LessonMaterialsExtractorTest {

    @Test
    fun extractClassroomPrefersFullNameAndFallsBackToShort() {
        assertEquals("1.214", LessonMaterialsExtractor.extractClassroom("1.214", "214"))
        assertEquals("214", LessonMaterialsExtractor.extractClassroom("  ", " 214 "))
        assertNull(LessonMaterialsExtractor.extractClassroom(null, ""))
    }

    @Test
    fun extractClassworkFilesIgnoresHomeworkAndKeepsVariantIds() {
        val parts = listOf(
            PartDto(
                id = 1,
                cat = "DZ",
                name = "Дом. задание",
                variant = listOf(
                    VariantDto(id = 100, file = listOf(FileDto(id = 10, fileName = "hw.doc")))
                )
            ),
            PartDto(
                id = 2,
                cat = "GR",
                name = "Реш. задач в кл",
                variant = listOf(
                    VariantDto(
                        id = 200,
                        file = listOf(
                            FileDto(id = 20, fileName = "набор2 Конус - усл.doc"),
                            FileDto(id = 20, fileName = "набор2 Конус - усл.doc")
                        )
                    )
                )
            )
        )

        val files = LessonMaterialsExtractor.extractClassworkFiles(parts)
        assertEquals(1, files.size)
        assertEquals(20L, files[0].id)
        assertEquals(200L, files[0].variantId)
        assertEquals("набор2 Конус - усл.doc", files[0].fileName)
    }

    @Test
    fun extractLinksParsesMeetingAndLinksAndFiltersInvalidUrls() {
        val meetJson = Json.parseToJsonElement("""{"url":"https://meet.example.com/room1","title":"Урок Zoom"}""")
        val linksJson = Json.parseToJsonElement(
            """[
                {"url":"https://docs.example.com/sheet","name":"Таблица"},
                "https://wiki.example.org/topic",
                {"url":"javascript:alert(1)","name":"bad"},
                {"url":"https://docs.example.com/sheet","name":"duplicate"}
            ]"""
        )

        val links = LessonMaterialsExtractor.extractLinks(linksJson, meetJson)
        assertEquals(3, links.size)
        assertTrue(links[0].isMeeting)
        assertEquals("Урок Zoom", links[0].title)
        assertEquals("https://meet.example.com/room1", links[0].url)
        assertEquals("Таблица", links[1].title)
        assertEquals("wiki.example.org", links[2].title)
    }

    @Test
    fun normalizeRatingFiltersEmptyAndZeroValues() {
        assertEquals("3/28", LessonMaterialsExtractor.normalizeRating(" 3/28 "))
        assertNull(LessonMaterialsExtractor.normalizeRating(""))
        assertNull(LessonMaterialsExtractor.normalizeRating("0/0"))
        assertNull(LessonMaterialsExtractor.normalizeRating("-"))
        assertNull(LessonMaterialsExtractor.normalizeRating(null))
    }
}
