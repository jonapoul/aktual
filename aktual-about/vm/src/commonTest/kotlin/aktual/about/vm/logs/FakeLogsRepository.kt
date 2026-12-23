package aktual.about.vm.logs

import aktual.about.data.LogsRepository
import aktual.about.model.LogFile
import aktual.logging.LogLine
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

internal class FakeLogsRepository(private val today: LocalDate) : LogsRepository {
  val lines = mutableMapOf<LocalDate, Flow<List<LogLine>>>()

  override fun today(): LocalDate = today

  override fun watch(date: LocalDate): Flow<List<LogLine>> = lines.getValue(date)

  override suspend fun dates(): List<LocalDate> = emptyList()

  override suspend fun files(): List<LogFile> = error("Unused")

  override suspend fun read(dates: Collection<LocalDate>): String = error("Unused")

  override suspend fun deleteAll() = error("Unused")

  override suspend fun delete(date: LocalDate) = error("Unused")
}
