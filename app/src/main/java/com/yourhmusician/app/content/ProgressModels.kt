package com.yourhmusician.app.content

enum class SkillLevel { Strong, Steady, NeedsWork, NoData }

data class SkillMetric(
    val id: String,
    val name: String,
    val value: Int?,
    val level: SkillLevel,
    val tip: String,
    val summary: String,
    val possibleIssues: List<String>,
    val advice: List<String>,
    val sampleCount: Int,
    val sampleLabel: String,
)
