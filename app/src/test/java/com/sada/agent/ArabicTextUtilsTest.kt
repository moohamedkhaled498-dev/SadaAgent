package com.sada.agent

import com.sada.agent.core.ArabicTextUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicTextUtilsTest {
    @Test
    fun normalizesHamzaDiacriticsAndTaaMarbuta() {
        val raw = "إِضَاءَةٌ آليّةٌ على الأَعْلَى"
        val norm = ArabicTextUtils.normalize(raw)
        assertEquals("اضاءه اليه علي الاعلي", norm)
    }

    @Test
    fun convertsEasternArabicDigits() {
        assertEquals(75, ArabicTextUtils.extractFirstInt("اضبط السطوع على ٧٥%"))
        assertEquals(25, ArabicTextUtils.extractFirstInt("مؤقت ٢٥ دقيقة"))
    }

    @Test
    fun containsAnyIgnoresDiacritics() {
        val norm = ArabicTextUtils.normalize("افتحلي الكشّاف")
        assertTrue(ArabicTextUtils.containsAny(norm, "كشاف", "فلاش"))
    }
}
