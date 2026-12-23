package aktual.budget.budgeting.domain

import aktual.budget.model.Template
import aktual.core.model.jsNumberToString

// Line numbers are indices into the note
internal data class ParsedTemplateNote(
  val templates: List<Template>,
  val directiveLines: List<Int>,
  val descriptionLines: List<Int>,
)

// packages/loot-core/src/server/budget/template-notes.ts parseTemplateNote(). Text directly above
// a template describes it, up to a blank line or another directive
internal fun parseTemplateNote(note: String): ParsedTemplateNote {
  val templates = mutableListOf<Template>()
  val directiveLines = mutableListOf<Int>()
  val descriptionLines = mutableListOf<Int>()
  val pending = mutableListOf<IndexedValue<String>>()

  for ([index, line] in note.split('\n').withIndex()) {
    val directive = line.substring(line.indexOf('#').coerceAtLeast(0)).trim()
    when {
      directive.startsWith(TEMPLATE_PREFIX) || directive.startsWith(GOAL_PREFIX) -> {
        val description = pending.joinToString("\n") { it.value }.ifEmpty { null }
        templates += readTemplate(line, directive, description)
        directiveLines += index
        descriptionLines += pending.map { it.index }
        pending.clear()
      }

      line.isBlank() || directive.startsWith(CLEANUP_PREFIX) -> pending.clear()

      else -> pending += IndexedValue(index, line.trimEnd())
    }
  }

  return ParsedTemplateNote(templates, directiveLines, descriptionLines)
}

private fun readTemplate(line: String, directive: String, description: String?): Template {
  val template = parseTemplate(directive, description)
  val error = if (template == null) UNREADABLE else template.adjustmentError()
  return if (template == null || error != null) {
    Template.Invalid(line, error.orEmpty(), description)
  } else {
    template
  }
}

private fun Template.adjustmentError(): String? {
  val percent = (this as? Adjustable)?.takeIf { it.adjustmentType == Percent }?.adjustment
  return if (percent == null || percent > MIN_PERCENT && percent <= MAX_PERCENT) {
    null
  } else {
    val shown = jsNumberToString(percent)
    "Invalid adjustment percentage ($shown%). Must be between -100% and 1000%"
  }
}

private const val TEMPLATE_PREFIX = "#template"
private const val GOAL_PREFIX = "#goal"
private const val CLEANUP_PREFIX = "#cleanup"
private const val UNREADABLE = "Can't read this template"
private const val MIN_PERCENT = -100.0
private const val MAX_PERCENT = 1000.0
