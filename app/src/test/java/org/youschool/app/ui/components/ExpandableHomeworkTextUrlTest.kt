package org.youschool.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpandableHomeworkTextUrlTest {

    @Test
    fun findHomeworkUrlsExtractsHttpsAndWwwLinksWithoutTrailingPunctuation() {
        val text = "https://forms.gle/2w7yhZPXQv51TGjz8 - пройти тест, и ещё (https://example.com/a_(b)), а также www.yaklass.ru/test."
        val matches = findHomeworkUrls(text)

        assertEquals(3, matches.size)
        assertEquals("https://forms.gle/2w7yhZPXQv51TGjz8", matches[0].url)
        assertEquals("https://example.com/a_(b)", matches[1].url)
        assertEquals("https://www.yaklass.ru/test", matches[2].url)
    }
}
