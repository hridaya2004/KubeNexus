package dev.hridaya.kubenexus.data.resources

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JobOfCronJobTest {

    @Test
    fun `the job runs the template, marked as started by hand and owned by the cron job`() {
        val job = jobOfCronJob(
            """
            {"apiVersion":"batch/v1","kind":"CronJob",
             "metadata":{"name":"report","namespace":"shop","uid":"u1","labels":{"not":"this"}},
             "spec":{"schedule":"0 3 * * *","jobTemplate":{
               "metadata":{"labels":{"app":"report"},"annotations":{"a":"1"}},
               "spec":{"backoffLimit":2}}},
             "status":{}}
            """.trimIndent(),
            jobName = "report-1",
        )

        assertEquals(
            Json.parseToJsonElement(
                """
                {"apiVersion":"batch/v1","kind":"Job",
                 "metadata":{"name":"report-1","namespace":"shop","labels":{"app":"report"},
                   "annotations":{"a":"1","cronjob.kubernetes.io/instantiate":"manual"},
                   "ownerReferences":[{"apiVersion":"batch/v1","kind":"CronJob","name":"report","uid":"u1"}]},
                 "spec":{"backoffLimit":2}}
                """.trimIndent(),
            ),
            Json.parseToJsonElement(checkNotNull(job)),
        )
    }

    @Test
    fun `an object that is no cron job makes no job`() {
        assertNull(jobOfCronJob("""{"metadata":{"name":"web"},"spec":{}}""", "web-1"))
        assertNull(jobOfCronJob("{", "web-1"))
    }
}
