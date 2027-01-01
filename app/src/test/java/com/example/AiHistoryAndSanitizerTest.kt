package com.example

import com.example.ai.EliteAiRepository
import com.google.firebase.ai.type.content
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiHistoryAndSanitizerTest {

    @Test
    fun `sanitizeHistoryForGemini strips leading model messages`() {
        val raw = listOf(
            content(role = "model") { text("Startup briefing") },
            content(role = "user") { text("Hello") },
            content(role = "model") { text("Hi there") }
        )

        val cleaned = EliteAiRepository.sanitizeHistoryForGemini(raw)
        assertEquals(2, cleaned.size)
        assertEquals("user", cleaned[0].role)
        assertEquals("model", cleaned[1].role)
    }

    @Test
    fun `sanitizeHistoryForGemini enforces strict user-model alternation`() {
        val raw = listOf(
            content(role = "user") { text("Q1") },
            content(role = "user") { text("Q1 duplicate") },
            content(role = "model") { text("A1") },
            content(role = "model") { text("A1 duplicate") },
            content(role = "user") { text("Q2") },
            content(role = "model") { text("A2") }
        )

        val cleaned = EliteAiRepository.sanitizeHistoryForGemini(raw)
        assertEquals(listOf("user", "model", "user", "model"), cleaned.map { it.role })
    }

    @Test
    fun `sanitizeHistoryForGemini removes trailing unanswered user message`() {
        val raw = listOf(
            content(role = "user") { text("Q1") },
            content(role = "model") { text("A1") },
            content(role = "user") { text("Unanswered Q2") }
        )

        val cleaned = EliteAiRepository.sanitizeHistoryForGemini(raw)
        assertEquals(listOf("user", "model"), cleaned.map { it.role })
    }

    @Test
    fun `sanitizeHistoryForGemini returns empty when only model messages exist`() {
        val raw = listOf(
            content(role = "model") { text("Startup briefing only") }
        )

        val cleaned = EliteAiRepository.sanitizeHistoryForGemini(raw)
        assertTrue(cleaned.isEmpty())
    }

    @Test
    fun `seedBriefingToHistory does not throw or corrupt state`() {
        val repo = EliteAiRepository(context = null)
        repo.seedBriefingToHistory("Top Range for Source 1: Ivory Coast (+225)")
        repo.seedBriefingToHistory("   ")
        repo.clearHistory()
    }
}
