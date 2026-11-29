package com.netpulse.app.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/**
 * Production implementation of [UsageRepository] backed by [DailyUsageDao].
 *
 * Date strings are formatted with [DATE_FORMATTER] ("yyyy-MM-dd") which
 * matches the lexicographic ordering used by Room's BETWEEN queries.
 */
class UsageRepositoryImpl @Inject constructor(
    private val dao: DailyUsageDao,
) : UsageRepository {

    override fun observeDay(date: LocalDate): Flow<DailyUsageEntity?> =
        dao.observeDay(date.format(DATE_FORMATTER))

    override fun observeMonth(year: Int, month: Int): Flow<List<DailyUsageEntity>> {
        // java.time.LocalDate.of is available on minSdk 26 without desugaring.
        val start = LocalDate.of(year, month, 1)
        // lengthOfMonth() accounts for leap years correctly.
        val end   = start.withDayOfMonth(start.lengthOfMonth())
        return dao.observeMonth(
            startDate = start.format(DATE_FORMATTER),
            endDate   = end.format(DATE_FORMATTER),
        )
    }

    override suspend fun getDay(date: LocalDate): DailyUsageEntity? =
        dao.getDay(date.format(DATE_FORMATTER))

    override suspend fun addBytes(
        date: LocalDate,
        mobileRxDelta: Long,
        mobileTxDelta: Long,
        wifiRxDelta: Long,
        wifiTxDelta: Long,
    ) = dao.addBytes(
        date          = date.format(DATE_FORMATTER),
        mobileRxDelta = mobileRxDelta,
        mobileTxDelta = mobileTxDelta,
        wifiRxDelta   = wifiRxDelta,
        wifiTxDelta   = wifiTxDelta,
    )

    companion object {
        /** Shared formatter. DateTimeFormatter is thread-safe. */
        val DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd")
    }
}
