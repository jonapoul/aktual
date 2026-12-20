package aktual.apilog.ui

import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiClient
import aktual.core.l10n.Strings
import androidx.compose.runtime.Composable
import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format.char

@Composable
internal fun ApiClient.label(): String =
  when (this) {
    Actual -> Strings.apiCallsClientActual
    Theme -> Strings.apiCallsClientTheme
    GitHub -> Strings.apiCallsClientGithub
    OpenStreetMap -> Strings.apiCallsClientOpenstreetmap
  }

@Composable
internal fun ApiCallOutcome.label(): String =
  when (this) {
    Success -> Strings.apiCallsOutcomeSuccess
    HttpError -> Strings.apiCallsOutcomeHttpError
    Failure -> Strings.apiCallsOutcomeFailure
  }

@Composable
internal fun Duration.label(): String {
  val millis = inWholeMilliseconds
  return if (millis < MILLIS_PER_SECOND) {
    Strings.apiCallsDurationMs(millis.toInt())
  } else {
    // One decimal place, e.g. 1.2 s
    val tenths = millis / MILLIS_PER_TENTH
    Strings.apiCallsDurationS("${tenths / TENTHS}.${tenths % TENTHS}")
  }
}

internal fun LocalDateTime.label(): String = TimeFormat.format(this)

private const val MILLIS_PER_SECOND = 1000L
private const val TENTHS = 10L
private const val MILLIS_PER_TENTH = MILLIS_PER_SECOND / TENTHS

private val TimeFormat = LocalDateTime.Format {
  year()
  char('-')
  monthNumber()
  char('-')
  day()
  char(' ')
  hour()
  char(':')
  minute()
  char(':')
  second()
}
