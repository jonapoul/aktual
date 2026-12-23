package aktual.prefs.ui.dates

import aktual.budget.model.FirstDayOfWeek
import kotlinx.datetime.DayOfWeek

// FirstDayOfWeek counts from Sunday = 0, DayOfWeek from Monday = 1
internal fun FirstDayOfWeek.toDayOfWeek(): DayOfWeek =
  if (this == Sunday) SUNDAY else DayOfWeek(value)
