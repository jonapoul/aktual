package aktual.budget.reports.vm.report

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.dao.ReportsDao
import aktual.budget.db.dao.TagsDao
import aktual.budget.reports.vm.QueryEditorDataLoader
import aktual.budget.rules.domain.ConditionEntitiesLoaderImpl
import aktual.core.utils.Calendar
import alakazam.kotlin.CoroutineContexts

internal fun BudgetDatabase.editorDataLoader(contexts: CoroutineContexts, calendar: Calendar) =
  CustomReportEditorDataLoader(
    queryEditorDataLoader =
      QueryEditorDataLoader(
        database = this,
        entityLoader = ConditionEntitiesLoaderImpl(this),
        reports = ReportsDao(this, contexts),
        calendar = calendar,
      ),
    budgetDao = BudgetDao(this, contexts),
    tagsDao = TagsDao(this, contexts),
  )
