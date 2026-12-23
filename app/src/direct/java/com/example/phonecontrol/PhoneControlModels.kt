package com.example.phonecontrol

enum class PhoneActionType {
    READ_SCREEN,
    TAP,
    TYPE,
    SCROLL,
    GO_BACK,
    OPEN_APP,
    DONE,
    STOP,
}

enum class ScrollDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
}

enum class PhoneControlPhase {
    IDLE,
    CONSENT_REQUIRED,
    RUNNING,
    AWAITING_CONFIRMATION,
    STOPPED,
    BLOCKED_SENSITIVE,
    COMPLETED,
    FAILED,
}

data class ScreenBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val isValid: Boolean get() = right > left && bottom > top
}

data class ScreenNode(
    val id: Int,
    val text: String,
    val contentDescription: String,
    val viewId: String,
    val className: String,
    val bounds: ScreenBounds,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isScrollable: Boolean,
    val isPassword: Boolean,
    val isChecked: Boolean = false,
) {
    val displayLabel: String
        get() = when {
            isPassword -> "[PASSWORD_FIELD]"
            text.isNotBlank() -> text
            contentDescription.isNotBlank() -> contentDescription
            viewId.isNotBlank() -> viewId.substringAfterLast('/')
            else -> className.substringAfterLast('.')
        }
}

data class ScreenSnapshot(
    val packageName: String,
    val className: String,
    val nodes: List<ScreenNode>,
    val hasPasswordField: Boolean,
    val capturedAtMs: Long,
    val isSecureWindow: Boolean = false,
) {
    val fingerprint: String
        get() = buildString {
            append(packageName)
            append('|')
            append(nodes.size)
            append('|')
            nodes.take(40).forEach { n ->
                append(n.id)
                append(':')
                append(if (n.isPassword) "*" else n.text.take(24))
                append(':')
                append(n.contentDescription.take(16))
                append(':')
                append(n.bounds.top)
                append(',')
            }
        }
}

data class SensitiveScreenCheck(
    val blocked: Boolean,
    val category: String = "",
    val reason: String = "",
)

data class PhoneActionDecision(
    val action: PhoneActionType,
    val nodeId: Int? = null,
    val text: String = "",
    val direction: ScrollDirection = ScrollDirection.DOWN,
    val appName: String = "",
    val reason: String = "",
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
    val fallbackReason: String? = null,
    val modelRequestsConfirmation: Boolean = false,
)

data class ConfirmationRequirement(
    val required: Boolean,
    val category: String = "", // SEND, DELETE, BUY
    val reason: String = "",
)

data class PendingConfirmation(
    val stepNumber: Int,
    val decision: PhoneActionDecision,
    val targetLabel: String,
    val category: String,
    val reason: String,
)

data class ExecutionOutcome(
    val executed: Boolean,
    val detail: String,
)

data class VerificationOutcome(
    val verified: Boolean,
    val detail: String,
)

data class StepLogEntry(
    val stepNumber: Int,
    val actionLabel: String,
    val targetLabel: String,
    val reason: String,
    val executed: Boolean,
    val verified: Boolean,
    val detail: String,
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
)

data class PhoneControlUiState(
    val serviceConnected: Boolean = false,
    val consentAccepted: Boolean = false,
    val consentTimestampMs: Long = 0L,
    val phase: PhoneControlPhase = PhoneControlPhase.IDLE,
    val goal: String = "",
    val stepNumber: Int = 0,
    val maxSteps: Int = PhoneControlSafety.MAX_STEPS,
    val activePackage: String = "",
    val statusMessage: String = "Ready when you grant consent and enable Accessibility.",
    val lastError: String? = null,
    val pendingConfirmation: PendingConfirmation? = null,
    val logs: List<StepLogEntry> = emptyList(),
)
