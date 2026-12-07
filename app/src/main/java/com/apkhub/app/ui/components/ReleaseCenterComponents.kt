package com.apkhub.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apkhub.app.domain.model.DiscrepancySeverity
import com.apkhub.app.domain.model.VersionDiscrepancy
import com.apkhub.app.domain.model.VersionOrigin
import com.apkhub.app.domain.model.VersionReading
import com.apkhub.app.domain.model.VersionSourceSnapshot
import com.apkhub.app.domain.model.WorkflowConclusion
import com.apkhub.app.domain.model.WorkflowJobInfo
import com.apkhub.app.domain.model.WorkflowRunInfo
import com.apkhub.app.domain.model.WorkflowStatus
import com.apkhub.app.ui.theme.StatusSuccess
import com.apkhub.app.ui.theme.StatusWarning

/** Four independent version readings laid out as compact tiles. */
@Composable
fun VersionSourceGrid(snapshot: VersionSourceSnapshot, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val rows = snapshot.all.chunked(2)
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { reading ->
                    VersionTile(reading, modifier = Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        snapshot.diagnostics.forEach { DiagnosticRow(it) }
    }
}

@Composable
private fun VersionTile(reading: VersionReading, modifier: Modifier = Modifier) {
    val dotColor = when (reading.origin) {
        VersionOrigin.DEVICE -> MaterialTheme.colorScheme.onSurfaceVariant
        VersionOrigin.STABLE_TAG -> StatusSuccess
        VersionOrigin.OTA -> MaterialTheme.colorScheme.primary
        VersionOrigin.RUSTORE -> StatusWarning
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (reading.present) dotColor else MaterialTheme.colorScheme.outline)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = reading.origin.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = reading.displayVersion,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = reading.sourceNote
            if (!sub.isNullOrBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiagnosticRow(d: VersionDiscrepancy) {
    val (tint, icon) = when (d.severity) {
        DiscrepancySeverity.ERROR -> MaterialTheme.colorScheme.error to Icons.Rounded.ErrorOutline
        DiscrepancySeverity.WARNING -> StatusWarning to Icons.Rounded.WarningAmber
        DiscrepancySeverity.INFO -> MaterialTheme.colorScheme.primary to Icons.Rounded.Info
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(d.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(d.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Compact compatibility diagnostic lines for APK vs installed app. */
@Composable
fun CompatibilityDiagnostics(lines: List<Pair<Boolean?, String>>, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lines.forEach { (ok, text) ->
                val tint = when (ok) {
                    true -> StatusSuccess
                    false -> MaterialTheme.colorScheme.error
                    null -> StatusWarning
                }
                val icon = when (ok) {
                    true -> Icons.Rounded.CheckCircle
                    false -> Icons.Rounded.ErrorOutline
                    null -> Icons.Rounded.Info
                }
                Row(verticalAlignment = Alignment.Top) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** A single GitHub Actions run card with step progress. */
@Composable
fun WorkflowRunCard(
    run: WorkflowRunInfo,
    jobs: List<WorkflowJobInfo>,
    onExpand: () -> Unit,
    onOpenLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when {
        run.isRunning -> MaterialTheme.colorScheme.primary
        run.conclusion == WorkflowConclusion.SUCCESS -> StatusSuccess
        run.conclusion == WorkflowConclusion.FAILURE || run.conclusion == WorkflowConclusion.TIMED_OUT ->
            MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when {
        run.isRunning -> "Выполняется"
        else -> run.conclusion.label.ifBlank { "—" }
    }

    HubCard(modifier = modifier, onClick = onExpand) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = run.name.ifBlank { run.workflowName },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${run.workflowName} • ${run.headBranch} • #${run.runNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                text = statusLabel,
                containerColor = statusColor.copy(alpha = 0.16f),
                contentColor = statusColor
            )
        }

        // A completed build job must not hide a running publication job or a failure.
        val job = jobs.firstOrNull { it.status == WorkflowStatus.IN_PROGRESS }
            ?: jobs.firstOrNull {
                it.failedStep != null || it.conclusion == WorkflowConclusion.FAILURE ||
                    it.conclusion == WorkflowConclusion.TIMED_OUT ||
                    it.conclusion == WorkflowConclusion.ACTION_REQUIRED
            }
            ?: jobs.firstOrNull { it.status == WorkflowStatus.QUEUED }
            ?: jobs.lastOrNull()
        if (job != null) {
            Spacer(Modifier.height(10.dp))
            if (job.totalSteps > 0) {
                LinearProgressIndicator(
                    progress = { job.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${job.name}: этап ${job.completedSteps}/${job.totalSteps}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                job.steps.forEach { step ->
                    WorkflowStepRow(step.name, step.status, step.conclusion)
                }
            }
            job.failedStep?.let { failed ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Ошибка на этапе: ${failed.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        } else if (run.commitMessage != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${run.shortSha} • ${run.commitMessage}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = Formatters.formatIsoDate(run.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clip(RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = "Журнал",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun WorkflowStepRow(name: String, status: WorkflowStatus, conclusion: WorkflowConclusion) {
    val (tint, glyph) = when {
        conclusion == WorkflowConclusion.FAILURE -> MaterialTheme.colorScheme.error to "✗"
        conclusion == WorkflowConclusion.SUCCESS -> StatusSuccess to "✓"
        status == WorkflowStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary to "●"
        status == WorkflowStatus.COMPLETED -> MaterialTheme.colorScheme.onSurfaceVariant to "•"
        else -> MaterialTheme.colorScheme.outline to "·"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = glyph, color = tint, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.width(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
