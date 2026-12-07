package com.apkhub.app.domain.model

/** A GitHub Actions workflow run with its high-level status. */
data class WorkflowRunInfo(
    val id: Long,
    val name: String,
    val workflowName: String,
    val headBranch: String,
    val event: String,
    val status: WorkflowStatus,
    val conclusion: WorkflowConclusion,
    val runNumber: Long,
    val htmlUrl: String,
    val createdAt: String,
    val updatedAt: String,
    val headSha: String,
    val commitMessage: String?
) {
    val isRunning: Boolean get() = status == WorkflowStatus.IN_PROGRESS || status == WorkflowStatus.QUEUED
    val shortSha: String get() = headSha.take(7)
}

/** A single job within a run, with its ordered steps for progress display. */
data class WorkflowJobInfo(
    val id: Long,
    val name: String,
    val status: WorkflowStatus,
    val conclusion: WorkflowConclusion,
    val startedAt: String?,
    val completedAt: String?,
    val htmlUrl: String,
    val steps: List<WorkflowStepInfo>
) {
    val completedSteps: Int get() = steps.count { it.status == WorkflowStatus.COMPLETED }
    val totalSteps: Int get() = steps.size
    /** 0f..1f progress based on completed steps; running step counts as half. */
    val progressFraction: Float
        get() {
            if (steps.isEmpty()) return if (status == WorkflowStatus.COMPLETED) 1f else 0f
            val running = steps.count { it.status == WorkflowStatus.IN_PROGRESS } * 0.5f
            return ((completedSteps + running) / totalSteps).coerceIn(0f, 1f)
        }
    val failedStep: WorkflowStepInfo?
        get() = steps.firstOrNull { it.conclusion == WorkflowConclusion.FAILURE }
}

data class WorkflowStepInfo(
    val name: String,
    val status: WorkflowStatus,
    val conclusion: WorkflowConclusion,
    val number: Int
)

enum class WorkflowStatus {
    QUEUED, IN_PROGRESS, COMPLETED, UNKNOWN;

    companion object {
        fun from(value: String?): WorkflowStatus = when (value?.lowercase()) {
            "queued", "waiting", "pending", "requested" -> QUEUED
            "in_progress" -> IN_PROGRESS
            "completed" -> COMPLETED
            else -> UNKNOWN
        }
    }
}

enum class WorkflowConclusion(val label: String) {
    SUCCESS("Успех"),
    FAILURE("Сбой"),
    CANCELLED("Отменено"),
    SKIPPED("Пропущено"),
    TIMED_OUT("Таймаут"),
    ACTION_REQUIRED("Нужно действие"),
    NEUTRAL("Нейтрально"),
    NONE("");

    companion object {
        fun from(value: String?): WorkflowConclusion = when (value?.lowercase()) {
            "success" -> SUCCESS
            "failure" -> FAILURE
            "cancelled", "canceled" -> CANCELLED
            "skipped" -> SKIPPED
            "timed_out" -> TIMED_OUT
            "action_required" -> ACTION_REQUIRED
            "neutral" -> NEUTRAL
            else -> NONE
        }
    }
}
