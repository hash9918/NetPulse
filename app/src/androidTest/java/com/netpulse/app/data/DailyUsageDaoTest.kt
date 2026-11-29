package com.netpulse.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented tests for [DailyUsageDao.addBytes].
 *
 * **Test type: in-memory Room database** (not a fake DAO).
 * Rationale: `addBytes` is a @Transaction method that calls `getDay` and
 * `upsert` internally. Using a real (in-memory) Room database exercises the
 * actual SQLite transaction boundary and the KSP-generated DAO implementation,
 * catching bugs that a hand-written fake would miss (e.g. a missing @Transaction
 * allowing a concurrent write between the read and write).
 *
 * `allowMainThreadQueries()` is set only for test simplicity; production code
 * always calls the DAO from a coroutine dispatcher (IO).
 */
@RunWith(AndroidJUnit4::class)
class DailyUsageDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: DailyUsageDao

    private val testDate = LocalDate.of(2024, 3, 15).format(UsageRepositoryImpl.DATE_FORMATTER)

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        dao = database.dailyUsageDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    // ── addBytes: insert path ─────────────────────────────────────────────────

    @Test
    fun addBytes_insertsNewRow_whenDateAbsent() = runBlocking {
        dao.addBytes(testDate, 1_000L, 500L, 2_000L, 100L)

        val entity = dao.getDay(testDate)
        assertNotNull("Row should be created for a new date", entity)
        assertEquals("mobileRx", 1_000L, entity!!.mobileRx)
        assertEquals("mobileTx",   500L, entity.mobileTx)
        assertEquals("wifiRx",   2_000L, entity.wifiRx)
        assertEquals("wifiTx",     100L, entity.wifiTx)
    }

    // ── addBytes: accumulate path ─────────────────────────────────────────────

    @Test
    fun addBytes_accumulatesDeltas_whenRowAlreadyExists() = runBlocking {
        dao.addBytes(testDate, 1_000L, 500L, 2_000L, 100L)
        dao.addBytes(testDate,   500L, 250L, 1_000L,  50L)

        val entity = dao.getDay(testDate)
        assertNotNull(entity)
        assertEquals("mobileRx after 2 deltas", 1_500L, entity!!.mobileRx)
        assertEquals("mobileTx after 2 deltas",   750L, entity.mobileTx)
        assertEquals("wifiRx after 2 deltas",   3_000L, entity.wifiRx)
        assertEquals("wifiTx after 2 deltas",     150L, entity.wifiTx)
    }

    @Test
    fun addBytes_accumulatesCorrectly_afterManyDeltas() = runBlocking {
        repeat(10) {
            dao.addBytes(testDate, 100L, 50L, 200L, 10L)
        }

        val entity = dao.getDay(testDate)
        assertNotNull(entity)
        assertEquals("mobileRx × 10", 1_000L, entity!!.mobileRx)
        assertEquals("mobileTx × 10",   500L, entity.mobileTx)
        assertEquals("wifiRx × 10",   2_000L, entity.wifiRx)
        assertEquals("wifiTx × 10",     100L, entity.wifiTx)
    }

    // ── addBytes: negative-delta safety ──────────────────────────────────────

    @Test
    fun addBytes_clampsNegativeDeltas_toZero() = runBlocking {
        dao.addBytes(testDate, 1_000L, 500L, 0L, 0L)
        // Simulate a bad caller passing a negative delta (e.g. counter reset)
        dao.addBytes(testDate, -999L, -499L, -1L, -1L)

        val entity = dao.getDay(testDate)
        assertNotNull(entity)
        // Totals must not decrease; negatives are clamped to 0.
        assertEquals("mobileRx must not decrease", 1_000L, entity!!.mobileRx)
        assertEquals("mobileTx must not decrease",   500L, entity.mobileTx)
    }

    // ── addBytes: date isolation ──────────────────────────────────────────────

    @Test
    fun addBytes_doesNotAffectOtherDates() = runBlocking {
        val otherDate = LocalDate.of(2024, 3, 16).format(UsageRepositoryImpl.DATE_FORMATTER)

        dao.addBytes(testDate,  1_000L, 500L, 0L, 0L)
        dao.addBytes(otherDate,   200L, 100L, 0L, 0L)

        val day15 = dao.getDay(testDate)
        val day16 = dao.getDay(otherDate)
        assertEquals("day 15 mobileRx unaffected", 1_000L, day15!!.mobileRx)
        assertEquals("day 16 mobileRx unaffected",   200L, day16!!.mobileRx)
    }

    // ── observeDay ────────────────────────────────────────────────────────────

    @Test
    fun observeDay_emitsNull_beforeAnyWrite() = runBlocking {
        val value = dao.observeDay("2024-01-01").first()
        assertNull("Flow should emit null for absent date", value)
    }

    @Test
    fun observeDay_emitsRow_afterWrite() = runBlocking {
        dao.addBytes(testDate, 500L, 0L, 0L, 0L)
        val value = dao.observeDay(testDate).first()
        assertNotNull(value)
        assertEquals(500L, value!!.mobileRx)
    }

    // ── observeMonth ─────────────────────────────────────────────────────────

    @Test
    fun observeMonth_returnsOnlyRowsInRange() = runBlocking {
        val march14 = "2024-03-14"
        val march15 = "2024-03-15"
        val march31 = "2024-03-31"
        val april01 = "2024-04-01"   // outside March

        dao.addBytes(march14, 100L, 0L, 0L, 0L)
        dao.addBytes(march15, 200L, 0L, 0L, 0L)
        dao.addBytes(march31, 300L, 0L, 0L, 0L)
        dao.addBytes(april01, 400L, 0L, 0L, 0L)   // should NOT appear

        val rows = dao.observeMonth("2024-03-01", "2024-03-31").first()
        assertEquals("Only 3 March rows", 3, rows.size)
        assertEquals("First row is march14", march14, rows[0].date)
        assertEquals("Last row is march31",  march31, rows[2].date)
    }
}
