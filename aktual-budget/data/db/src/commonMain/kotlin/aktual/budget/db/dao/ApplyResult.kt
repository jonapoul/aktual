package aktual.budget.db.dao

import kotlinx.serialization.json.JsonObject

value class ApplyResult(val merkle: JsonObject, val affectedTables: Set<String>)
