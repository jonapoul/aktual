package aktual.account.vm

// The first OpenID sign-in makes that user the server owner, and needs the server password if the
// server has one
enum class OpenIdFirstLogin {
  Checking,
  CheckFailed,
  NotFirst,
  First,
  FirstWithPassword,
}
