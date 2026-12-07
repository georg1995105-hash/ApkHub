package com.apkhub.app.domain

import com.apkhub.app.domain.model.WorkflowConclusion
import com.apkhub.app.domain.model.WorkflowJobInfo
import com.apkhub.app.domain.model.WorkflowStatus
import com.apkhub.app.domain.model.WorkflowStepInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WorkflowProgressTest {

    private fun step(name: String, status: WorkflowStatus, concl: WorkflowConclusion, n: Int) =
        WorkflowStepInfo(name, status, concl, n)

    private fun job(steps: List<WorkflowStepInfo>, status: WorkflowStatus = WorkflowStatus.IN_PROGRESS) =
        WorkflowJobInfo(1, "build", status, WorkflowConclusion.NONE, null, null, "https://x", steps)

    @Test
    fun progressCountsRunningStepAsHalf() {
        val j = job(
            listOf(
                step("checkout", WorkflowStatus.COMPLETED, WorkflowConclusion.SUCCESS, 1),
                step("test", WorkflowStatus.COMPLETED, WorkflowConclusion.SUCCESS, 2),
                step("assemble", WorkflowStatus.IN_PROGRESS, WorkflowConclusion.NONE, 3),
                step("sign", WorkflowStatus.QUEUED, WorkflowConclusion.NONE, 4)
            )
        )
        assertEquals(2, j.completedSteps)
        assertEquals(4, j.totalSteps)
        assertEquals(0.625f, j.progressFraction, 0.001f)
    }

    @Test
    fun detectsFailedStep() {
        val j = job(
            listOf(
                step("checkout", WorkflowStatus.COMPLETED, WorkflowConclusion.SUCCESS, 1),
                step("lint", WorkflowStatus.COMPLETED, WorkflowConclusion.FAILURE, 2)
            ),
            status = WorkflowStatus.COMPLETED
        )
        assertNotNull(j.failedStep)
        assertEquals("lint", j.failedStep!!.name)
    }

    @Test
    fun noStepsCompletedJobIsFullProgress() {
        val j = job(emptyList(), status = WorkflowStatus.COMPLETED)
        assertEquals(1f, j.progressFraction, 0.001f)
        assertNull(j.failedStep)
    }

    @Test
    fun statusAndConclusionMappingIsRobust() {
        assertEquals(WorkflowStatus.IN_PROGRESS, WorkflowStatus.from("in_progress"))
        assertEquals(WorkflowStatus.QUEUED, WorkflowStatus.from("waiting"))
        assertEquals(WorkflowStatus.COMPLETED, WorkflowStatus.from("completed"))
        assertEquals(WorkflowStatus.UNKNOWN, WorkflowStatus.from(null))
        assertEquals(WorkflowConclusion.SUCCESS, WorkflowConclusion.from("success"))
        assertEquals(WorkflowConclusion.CANCELLED, WorkflowConclusion.from("canceled"))
        assertEquals(WorkflowConclusion.NONE, WorkflowConclusion.from(null))
    }
}
