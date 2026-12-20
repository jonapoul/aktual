package aktual.apilog.db

import aktual.apilog.ApiCallId
import app.cash.sqldelight.ColumnAdapter
import app.cash.sqldelight.EnumColumnAdapter
import app.cash.sqldelight.db.SqlDriver
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import okio.ByteString
import okio.ByteString.Companion.toByteString

internal fun buildApiLogDatabase(driver: SqlDriver): ApiLogDatabase =
  ApiLogDatabase(
    driver = driver,
    api_callsAdapter =
      Api_calls.Adapter(
        idAdapter = ApiCallIdAdapter,
        clientAdapter = EnumColumnAdapter(),
        started_atAdapter = InstantAdapter,
        durationAdapter = DurationAdapter,
        outcomeAdapter = EnumColumnAdapter(),
        status_codeAdapter = IntAdapter,
        request_bodyAdapter = ByteStringAdapter,
        response_bodyAdapter = ByteStringAdapter,
      ),
  )

private object ApiCallIdAdapter : ColumnAdapter<ApiCallId, Long> {
  override fun decode(databaseValue: Long) = ApiCallId(databaseValue)

  override fun encode(value: ApiCallId) = value.value
}

private object IntAdapter : ColumnAdapter<Int, Long> {
  override fun decode(databaseValue: Long) = databaseValue.toInt()

  override fun encode(value: Int) = value.toLong()
}

private object InstantAdapter : ColumnAdapter<Instant, Long> {
  override fun decode(databaseValue: Long) = Instant.fromEpochMilliseconds(databaseValue)

  override fun encode(value: Instant) = value.toEpochMilliseconds()
}

private object DurationAdapter : ColumnAdapter<Duration, Long> {
  override fun decode(databaseValue: Long) = databaseValue.milliseconds

  override fun encode(value: Duration) = value.inWholeMilliseconds
}

private object ByteStringAdapter : ColumnAdapter<ByteString, ByteArray> {
  override fun decode(databaseValue: ByteArray) = databaseValue.toByteString()

  override fun encode(value: ByteString) = value.toByteArray()
}
