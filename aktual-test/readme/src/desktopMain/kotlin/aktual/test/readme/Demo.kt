package aktual.test.readme

import aktual.core.model.AktualVersions
import kotlinx.datetime.LocalDate

/**
 * Names shared by every README screenshot, so the images show one budget. Taken from upstream's
 * demo budget (`loot-core/src/mocks/budget.ts`).
 */
object Demo {
  const val BUDGET_NAME = "Demo Budget"

  val Today = LocalDate(2026, 10, 15)

  val Versions = AktualVersions(app = "2026.10.15", server = "26.10.0")

  object Accounts {
    const val BANK_OF_AMERICA = "Bank of America"
    const val ALLY_SAVINGS = "Ally Savings"
    const val CAPITAL_ONE = "Capital One Checking"
    const val HSBC = "HSBC"
    const val VANGUARD = "Vanguard 401k"
    const val MORTGAGE = "Mortgage"
    const val HOUSE_ASSET = "House Asset"
    const val ROTH_IRA = "Roth IRA"
  }

  object Payees {
    const val STARTING_BALANCE = "Starting Balance"
    const val KROGER = "Kroger"
    const val PUBLIX = "Publix"
    const val HOME_DEPOT = "Home Depot"
    const val MOVIES = "Movies"
    const val ONLINE_STORE = "Online store"
    const val DEPOSIT = "Deposit"
    const val DOMINION_POWER = "Dominion Power"
    const val EXTRA_WATERY = "Extra Watery"
    const val HOUSY_HOUSE = "Housy House"
    const val FAST_INTERNET = "Fast Internet"
    const val T_MOBILE = "T-mobile"
  }

  object Groups {
    const val USUAL_EXPENSES = "Usual Expenses"
    const val BILLS = "Bills"
    const val INCOME = "Income"
  }

  object Categories {
    const val FOOD = "Food"
    const val RESTAURANTS = "Restaurants"
    const val ENTERTAINMENT = "Entertainment"
    const val CLOTHING = "Clothing"
    const val GENERAL = "General"
    const val GIFT = "Gift"
    const val MEDICAL = "Medical"
    const val SAVINGS = "Savings"
    const val POWER = "Power"
    const val WATER = "Water"
    const val MORTGAGE = "Mortgage"
    const val INTERNET = "Internet"
    const val CELL = "Cell"
    const val INCOME = "Income"
    const val MISC = "Misc"
  }
}
