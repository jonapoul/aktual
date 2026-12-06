package aktual.test

import kotlin.time.Clock
import kotlin.time.Instant

fun TestClock(time: Instant): Clock =
  object : Clock {
    override fun now(): Instant = time
  }

fun TestClock(time: () -> Instant): Clock =
  object : Clock {
    override fun now(): Instant = time()
  }

fun TestClock(vararg times: Instant): Clock = TestClock(times.toList())

fun TestClock(times: List<Instant>): Clock {
  var index = 0
  return TestClock { times[index++] }
}
