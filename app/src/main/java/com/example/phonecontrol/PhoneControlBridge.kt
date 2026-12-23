package com.example.phonecontrol

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Flavor-neutral UI contract so the Play flavor compiles with zero AccessibilityService
 * classes, manifest declarations, XML configs, or phone-control logic.
 */
interface PhoneControlUiBridge {
    val isSupported: Boolean
    val buildPostureSummary: String

    @Composable
    fun PhoneControlCard(modifier: Modifier)
}
