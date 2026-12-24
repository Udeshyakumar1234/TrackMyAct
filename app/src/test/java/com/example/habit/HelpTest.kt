package com.example.habit

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HelpTest {
    @Test fun everyGuideHasAUniqueKeyAndAnExample() {
        val text = File("src/main/assets/help.md").readText()
        val topics = text.split(Regex("(?m)^## ")).drop(1)
        val keys = mutableSetOf<String>()
        assertTrue(topics.size >= 9)
        for (topic in topics) {
            val questions = topic.split("### ").drop(1)
            assertTrue(questions.isNotEmpty())
            for (entry in questions) {
                val key = entry.substringBefore('\n')
                assertTrue(key,keys.add(key))
                assertTrue(key,entry.contains("\n> "))
                assertTrue(key,entry.lines().size >= 4)
            }
        }
        assertTrue(keys.size >= 38)
    }
}
