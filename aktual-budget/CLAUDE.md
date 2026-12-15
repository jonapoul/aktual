# aktual-budget

Everything that works on an open budget: its data, sync, and the screens inside it.

## Modules

- `utils` - shared budget-level types: `BudgetFiles`, `BudgetLocalPreferences`, `BudgetSync`, `SyncEvents`, `SyncStateHolder`, `SyncHistoryHolder`.
  - `SyncStateHolder` goes back to `Inactive` soon after a failed sync, so `SyncHistoryHolder` keeps the last success and failure (with times) until the budget closes. The sync status sheet (opened from the bottom bar or the sidebar's sync line) shows both. Wide layouts with the permanent sidebar hide the bottom bar, since the sidebar header shows the same state.
  - `BudgetFiles` keeps downloaded budgets in a folder per server (`budgets/servers/<server>/<id>`), so each server only lists its own. Local-only budgets, the demo and older downloads sit in the shared `budgets/<id>`. Path lookups take the `ServerUrl` (null for none) and check its folder before the shared one. `BudgetReconciler` moves an older download into a server's folder once that server lists it.
- `model` - budget model types and ID value classes.
- `data:db` - SQLDelight schema, DAOs and migrations. See [data/db](data/db/CLAUDE.md).
- `data:encryption`, `data:proto`, `data:impl` - encryption, sync protobuf encoding, and their implementations. `data:impl` also holds the database migrations and `AndroidxSqlDriverFactory`.
- `sync` - syncing with the server (`BudgetSyncImpl`), the implementation of `BudgetSync` in `utils`.
- `formula` - formula parser and evaluator (spreadsheet-style functions), ported from upstream.
- `demo` - the demo budget, which opens without a server. The root module holds the `DemoBudget` interface; `demo:impl` holds the bundled database and its compose resources, and fakes bank sync for it: `DemoBankSyncContainer` replaces `BankSyncApiImpl`'s binding with `DemoBankSyncApi` when the open budget is the demo, and `canBankSync()` in `banksync` lets it sync without a server.
- `list` - picking a budget. It runs before a budget is open, so its VMs live in `LoggedInScope`, not `BudgetScope`.
- The rest (`accounts`, `transactions`, `schedules`, `rules`, ...) are feature modules following the usual `domain` / `vm` / `ui` / `components` split.
- `accounts`, `banksync`, `budgeting`, `payees`, `rules`, `schedules`, `tags` and `transactions` instead split their domain layer in two. The feature's root module (e.g. `:aktual-budget:rules`) holds the models and interfaces (`TransactionRulesLoader`, `TransactionWriter`, `RulesLoader`, `SchedulesLoader`, ...) that VMs and other modules use, and `:impl` holds the implementations, so callers don't depend on them. Keep the root modules free of `data:db` where possible; only `transactions` and `tags` use it, for models built from db rows. `transactions:model` holds the transaction models (`Patch`, `NewTransaction`, `TransactionDraft`, ...) without `data:db` or `rules`, for root modules like `accounts` that only need those. `banksync` exports `aktual-api`, since its interfaces use API types. `accounts:vm`, `budgeting:vm`, `home:vm`, `navrail:vm`, `payees:vm`, `reports:vm`, `rules:vm`, `schedules:vm`, `tags:vm`, `transactions:vm` and `banksync:vm` only depend on root modules; their tests pull in the `impl` ones to build the real implementations. The app gets each `impl` through some other module's `api` chain, or `aktual-app:di` if nothing else exports it, so Metro sees its bindings.
- `reports` has no `impl`: its root module holds the report models (`ChartData`, `ReportMeta`, ...) and the `PinnedReports` interface, so `home:vm` and `reports:components` don't depend on `reports:vm`, which holds the implementations. It keeps the `aktual.budget.reports.vm` package.

## DI

- `BudgetGraph` (in `aktual-di:runlevel`) is a child of `AppGraph`, not of `LoggedInGraph`, so a budget can open with no server (the demo budget). Bindings from `ServerChosenScope` and `LoggedInScope` aren't visible here.
- Server details come from the `BudgetServer` the graph is created with: `Remote(url, token)` or `None`. Code needing the server injects `BudgetServer` and handles `None`, e.g. by hiding or disabling the feature (see `BankSyncViewModel`).
- The graph also provides `BudgetId`, `DbMetadata` and the `SqlDriver`, which closes with the graph.
- VMs needing the open budget use `@ContributesIntoMap(BudgetScope::class)`. Long-running work uses `BudgetCoroutineScope`.
- Lifecycle hooks use Metro's `@OnGraphInit` / `@OnGraphClose` in a `@ContributesTo(BudgetScope::class)` interface, nested in the class as `Lifecycle`, like `ScheduleAdvancer.Lifecycle` and `BudgetSyncImpl.Lifecycle`.

## Screens

- Implement `BudgetNavEntryContributor` with `@ContributesIntoSet(BudgetScope::class)` instead of `NavEntryContributor`.
- Add the new `:ui` module to `aktual-app/ui-budget/build.gradle.kts`, not `ui-app`, so Metro finds it.
