package com.example.habit.core.progress

import java.time.LocalDate
import java.time.format.DateTimeFormatter

val moodLabels = listOf("Awful","Low","Okay","Good","Great")
private val readableDate = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy")
private val whitespace = Regex("\\s+")

class JournalIndex(val date: LocalDate,habit: String,note: String?,private val mood: Int?) {
    private val content = "$date ${date.format(readableDate)} $habit ${note.orEmpty()} ${mood ?: ""} ${moodLabels.getOrNull((mood ?: 0)-1).orEmpty()}"
    fun matches(query: String,level: Int,selected: LocalDate?,onlySaved: Boolean,stars: Set<String>) =
        (selected == null || date == selected) && (!onlySaved || date.toString() in stars) &&
            (level == 0 || mood == level) && query.trim().split(whitespace).all { content.contains(it,true) }
}
