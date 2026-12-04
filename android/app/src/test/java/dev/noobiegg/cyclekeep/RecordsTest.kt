package dev.noobiegg.cyclekeep

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RecordsTest {
    private val entry = DayEntry(LocalDate.of(2024, 2, 29), Flow.LIGHT, true, listOf("Cramps"), "A note, with \"quotes\"\nand a newline")

    @Test fun futureSandboxRecordsRoundTripWithoutRelaxingPersonalValidation() {
        val future = entry.copy(date = LocalDate.now().plusYears(2))
        assertThrows(IllegalArgumentException::class.java) { Records.encode(listOf(future)) }
        val encoded = Records.encode(listOf(future), allowFutureDates = true)
        assertEquals(listOf(future), Records.decode(encoded, allowFutureDates = true))
        assertThrows(IllegalArgumentException::class.java) { Records.decode(encoded) }
    }
    @Test fun phasesRoundTripAndLegacyRecordsRemainReadable() {
        CyclePhase.entries.forEach { phase ->
            val record = entry.copy(phase = phase)
            assertEquals(listOf(record), Records.decode(Records.encode(listOf(record))))
            assertTrue(Records.csv(listOf(record)).toString(Charsets.UTF_8).contains(phase.name))
        }
        val legacy = org.json.JSONObject(Records.encode(listOf(entry)).toString(Charsets.UTF_8))
        legacy.put("version", 1)
        legacy.getJSONArray("records").getJSONObject(0).remove("phase")
        assertEquals(listOf(entry), Records.decode(legacy.toString().toByteArray()))
    }
    @Test fun fullHistoryRoundTrips() {
        assertEquals(listOf(entry), Records.decode(Records.encode(listOf(entry))))
        assertTrue(Records.decode(Records.encode(emptyList())).isEmpty())
    }
    @Test fun datesAndPeriodStartsAreValidated() {
        assertThrows(IllegalArgumentException::class.java) { entry.copy(date = LocalDate.now().plusDays(1)).validate() }
        assertThrows(IllegalArgumentException::class.java) { entry.copy(flow = Flow.SPOTTING).validate() }
        assertEquals(entry.copy(flow = Flow.UNKNOWN), entry.copy(flow = Flow.UNKNOWN).validate())
        assertThrows(IllegalArgumentException::class.java) { entry.copy(symptoms = listOf("Unknown")).validate() }
        assertThrows(IllegalArgumentException::class.java) { Records.encode(listOf(entry, entry)) }
        assertThrows(IllegalArgumentException::class.java) { Records.decode("{}".toByteArray()) }
    }
    @Test fun phaseOnlyAndPeriodStartWithoutFlowRoundTrip() {
        val start = entry.copy(flow = Flow.UNKNOWN, symptoms = emptyList(), note = "")
        val nextPhase = DayEntry(start.date.plusDays(4), Flow.UNKNOWN, phase = CyclePhase.FOLLICULAR)
        assertEquals(listOf(start, nextPhase), Records.decode(Records.encode(listOf(start, nextPhase))))
        assertTrue(Records.csv(listOf(start)).toString(Charsets.UTF_8).contains("UNKNOWN"))
    }
    @Test fun cycleDayUsesOnlyExplicitStartsAndCalendarDates() {
        assertNull(Records.cycleDay(listOf(entry.copy(periodStart = false))))
        assertEquals(2L, Records.cycleDay(listOf(entry), LocalDate.of(2024, 3, 1)))
        assertEquals(1L, Records.cycleDay(listOf(entry), entry.date))
    }
    @Test fun csvEscapesTextAndNeutralisesFormulaPrefixes() {
        val csv = Records.csv(listOf(entry.copy(note = " =SUM(1,2)\n\"quoted\""))).toString(Charsets.UTF_8)
        assertTrue(csv.contains("\"' =SUM(1,2)\n\"\"quoted\"\"\""))
    }
    @Test fun backupsAcceptEmptyAndSingleCharacterPassphrases() {
        val plain = Records.encode(listOf(entry))
        listOf("", "x").forEach { passphrase ->
            val backup = BackupCrypto.encrypt(plain, passphrase.toCharArray())
            assertArrayEquals(plain, BackupCrypto.decrypt(backup, passphrase.toCharArray()))
            assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(backup, "incorrect".toCharArray()) }
        }
    }
    @Test fun passwordlessBackupMatchesStandardEmptyPasswordDerivation() {
        val plain = Records.encode(listOf(entry))
        val backup = BackupCrypto.encrypt(plain, charArrayOf())
        val spec = javax.crypto.spec.PBEKeySpec(charArrayOf(), backup.copyOfRange(4, 20), 600_000, 256)
        val key = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), javax.crypto.spec.GCMParameterSpec(128, backup.copyOfRange(20, 32)))
        cipher.updateAAD(backup.copyOfRange(0, 4))
        assertArrayEquals(plain, cipher.doFinal(backup.copyOfRange(32, backup.size)))
    }
    @Test fun encryptedBackupIsPortableAuthenticatedAndRandomised() {
        val plain = Records.encode(listOf(entry))
        val pass = "test-only-long-passphrase".toCharArray()
        val first = BackupCrypto.encrypt(plain, pass)
        val second = BackupCrypto.encrypt(plain, pass)
        assertFalse(first.contentEquals(second))
        assertArrayEquals(plain, BackupCrypto.decrypt(first, pass))
        assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(first, "wrong passphrase".toCharArray()) }
        first[first.lastIndex] = (first.last().toInt() xor 1).toByte()
        assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(first, pass) }
        assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(byteArrayOf(1, 2), pass) }
    }
}
