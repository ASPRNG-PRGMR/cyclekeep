package dev.noobiegg.cyclekeep

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class CareRecordsTest {
    private val start = LocalDate.of(2024, 2, 28)
    private val plan = PillPlan(id = "test", name = "Test prescription", start = start, end = start.plusDays(60), takingDays = 21, breakDays = 7)

    @Test fun prescribedRepeatsRespectInclusiveBoundsAndLeapDays() {
        assertFalse(plan.due(start.minusDays(1)))
        assertTrue(plan.due(start))
        assertTrue(plan.due(LocalDate.of(2024, 2, 29)))
        assertTrue(plan.due(start.plusDays(20)))
        assertFalse(plan.due(start.plusDays(21)))
        assertFalse(plan.due(start.plusDays(27)))
        assertTrue(plan.due(start.plusDays(28)))
        assertTrue(plan.due(plan.end))
        assertFalse(plan.due(plan.end.plusDays(1)))
        val daily = plan.copy(breakDays = 0)
        (0..60).forEach { assertTrue(daily.due(start.plusDays(it.toLong()))) }
    }

    @Test fun completeSnapshotSurvivesPortableEncryptionAndLegacyImport() {
        val entries = listOf(DayEntry(start, Flow.LIGHT, pain = 8, painDuration = PainDuration.ONGOING))
        val care = CareData(listOf(plan), listOf(PillLog(plan.id, start, DoseStatus.TAKEN)), listOf(Appointment("visit", "Test clinic", start.plusYears(5), LocalTime.of(10, 30), "Questions")))
        val bytes = Records.encode(entries, care = care)
        val portable = BackupCrypto.encrypt(bytes, "x".toCharArray())
        assertEquals(HistorySnapshot(entries, care), Records.decodeSnapshot(BackupCrypto.decrypt(portable, "x".toCharArray())))
        val old = JSONObject(bytes.toString(Charsets.UTF_8)).put("version", 2)
        old.remove("care")
        old.getJSONArray("records").getJSONObject(0).apply { remove("pain"); remove("pain_duration") }
        val legacy = Records.decodeSnapshot(old.toString().toByteArray())
        assertEquals(CareData(), legacy.care)
        assertNull(legacy.entries.single().pain)
        assertNull(legacy.entries.single().painDuration)
        assertTrue(Records.csv(entries).toString(Charsets.UTF_8).contains("More than a day"))
    }

    @Test fun invalidPlansDuplicateLogsAndOrphansAreRejected() {
        listOf(plan.copy(name = " "), plan.copy(end = start.minusDays(1)), plan.copy(takingDays = 0), plan.copy(breakDays = -1), plan.copy(time = LocalTime.of(9, 0, 1))).forEach {
            assertThrows(IllegalArgumentException::class.java) { it.validate() }
        }
        val log = PillLog(plan.id, start, DoseStatus.SKIPPED)
        listOf(CareData(plans = listOf(plan, plan)), CareData(listOf(plan), listOf(log, log)), CareData(doses = listOf(log))).forEach {
            assertThrows(IllegalArgumentException::class.java) { Records.encode(emptyList(), care = it) }
        }
        val broken = JSONObject(Records.encode(emptyList(), care = CareData(listOf(plan))).toString(Charsets.UTF_8))
        broken.getJSONObject("care").getJSONArray("plans").getJSONObject(0).put("end", "bad date")
        assertThrows(IllegalArgumentException::class.java) { Records.decodeSnapshot(broken.toString().toByteArray()) }
    }

    @Test fun malformedNumbersAreRejectedRatherThanChangingTheSchedule() {
        val encoded = Records.encode(listOf(DayEntry(start, Flow.NONE, pain = 4)), care = CareData(listOf(plan)))
        listOf(1.5, "21", 4294967297L).forEach { invalid ->
            val root = JSONObject(encoded.toString(Charsets.UTF_8))
            root.getJSONObject("care").getJSONArray("plans").getJSONObject(0).put("taking_days", invalid)
            assertThrows(IllegalArgumentException::class.java) { Records.decodeSnapshot(root.toString().toByteArray()) }
        }
        val root = JSONObject(encoded.toString(Charsets.UTF_8))
        root.getJSONArray("records").getJSONObject(0).put("pain", 5.9)
        assertThrows(IllegalArgumentException::class.java) { Records.decodeSnapshot(root.toString().toByteArray()) }
    }

    @Test fun futurePlansAreAllowedButFutureObservationsRequireSandbox() {
        val future = LocalDate.now().plusDays(2)
        val care = CareData(plans = listOf(plan.copy(start = future, end = future.plusDays(30))))
        assertEquals(care, Records.decodeSnapshot(Records.encode(emptyList(), care = care)).care)
        val logged = care.copy(doses = listOf(PillLog(plan.id, future, DoseStatus.TAKEN)))
        assertThrows(IllegalArgumentException::class.java) { Records.encode(emptyList(), care = logged) }
        val bytes = Records.encode(emptyList(), true, logged)
        assertEquals(logged, Records.decodeSnapshot(bytes, true).care)
        assertThrows(IllegalArgumentException::class.java) { Records.decodeSnapshot(bytes) }
    }

    @Test fun painDistinguishesMissingZeroAndDurationAndRejectsInvalidScores() {
        val base = DayEntry(start, Flow.NONE)
        listOf(base, base.copy(pain = 0), base.copy(pain = 10, painDuration = PainDuration.HOURS)).forEach {
            assertEquals(it, Records.decode(Records.encode(listOf(it))).single())
        }
        listOf(base.copy(pain = -1), base.copy(pain = 11), base.copy(painDuration = PainDuration.SHORT), base.copy(pain = 0, painDuration = PainDuration.HOURS)).forEach {
            assertThrows(IllegalArgumentException::class.java) { it.validate() }
        }
    }
}
