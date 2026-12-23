package com.example.core

/**
 * Explicit Master Specification Section 17 interface modes.
 * Transitions contextually so everyday use remains focused instead of showing all modes at once.
 */
enum class InterfaceMode(val label: String, val summary: String) {
    AMBIENT("Ambient", "Minimal core indicator & calm resting state"),
    CONVERSATION("Conversation", "Voice/text turn-taking & live replies"),
    KNOWLEDGE("Knowledge", "Facts, specs, portraits & explanations"),
    EXECUTION("Execution", "Action launcher, workflows & verification"),
    MISSION("Mission", "Greeting, priorities, Risk Radar & deadlines"),
    FOCUS("Focus", "Active work block & Discipline policy shield"),
    RESEARCH("Research", "Video concepts, evidence & opportunities"),
    CONTROL_CENTER("Control", "Permissions, connectors, telemetry & safety"),
}

val ALL_ADAPTIVE_CARD_TYPES = listOf(
    "NONE",
    "FACT",
    "TIMELINE",
    "SPONSOR",
    "COMPARISON",
    "RISK_ALERT",
    "CHECKLIST",
    "PORTRAIT",
    "PRODUCT",
    "CODE",
    "MAP_ROUTE",
    "METRICS",
    "PROGRESS",
    "MEDIA",
)
