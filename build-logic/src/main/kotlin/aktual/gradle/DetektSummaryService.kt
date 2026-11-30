package aktual.gradle

import java.util.concurrent.ConcurrentHashMap
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.logging.Logging
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

// Collects the issues of every detektCheck task in the build, then prints them deduplicated and
// grouped by rule when the build finishes
abstract class DetektSummaryService : BuildService<DetektSummaryService.Params>, AutoCloseable {
  interface Params : BuildServiceParameters {
    val reportFile: RegularFileProperty
  }

  private val issues = ConcurrentHashMap.newKeySet<DetektIssue>()

  internal fun add(issues: Collection<DetektIssue>) {
    this.issues += issues
  }

  override fun close() {
    val report = issues.toReport()
    val reportFile = parameters.reportFile.get().asFile
    reportFile.parentFile.mkdirs()
    reportFile.writeText(report)
    if (issues.isEmpty()) return

    val logger = Logging.getLogger(DetektSummaryService::class.java)
    logger.error("\nFound ${issues.size} detekt issue(s), see file://${reportFile.path}")
    logger.error(report.trimEnd())
  }

  companion object {
    const val NAME = "detektSummary"
  }
}

internal data class DetektIssue(
  val path: String,
  val line: Int,
  val column: Int,
  val rule: String,
  val message: String,
) : Comparable<DetektIssue> {
  override fun compareTo(other: DetektIssue) = ORDER.compare(this, other)

  // Terminals and the IDE console make a file URL with a line and column clickable
  override fun toString() = "file://$path:$line:$column $message"

  private companion object {
    val ORDER = compareBy<DetektIssue>({ it.path }, { it.line }, { it.column }, { it.rule })
  }
}

// Parsed by .github/actions/pr-comment/pr_comment.py
internal fun Collection<DetektIssue>.toReport(): String =
  groupBy { it.rule }
    .toSortedMap()
    .map { (rule, issues) -> "$rule:\n" + issues.sorted().joinToString("") { "$it\n" } }
    .joinToString("\n")
