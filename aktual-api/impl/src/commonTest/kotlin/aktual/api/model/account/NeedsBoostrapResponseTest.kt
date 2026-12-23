package aktual.api.model.account

import aktual.core.model.AvailableLoginMethod
import aktual.test.AccountResponses
import kotlin.test.Test

class NeedsBoostrapResponseTest {
  @Test
  fun `Decode from JSON`() =
    testDecoding(
      json = AccountResponses.NEEDS_BOOTSTRAP_SUCCESS_200,
      expected =
        NeedsBootstrapResponse.Success(
          data =
            NeedsBootstrapResponse.Data(
              bootstrapped = true,
              loginMethod = Password,
              availableLoginMethods =
                listOf(
                  AvailableLoginMethod(
                    method = Password,
                    isActive = true,
                    displayName = "Password",
                  ),
                ),
              isMultiUser = false,
            ),
        ),
    )

  @Test
  fun `Decode a new server`() =
    testDecoding(
      json = AccountResponses.NEEDS_BOOTSTRAP_NEW_SERVER_200,
      expected =
        NeedsBootstrapResponse.Success(
          data =
            NeedsBootstrapResponse.Data(
              bootstrapped = false,
              loginMethod = Password,
              availableLoginMethods = emptyList(),
              isMultiUser = false,
            ),
        ),
    )

  @Test
  fun `Decode a server that enforces OpenID`() =
    testDecoding(
      json = AccountResponses.NEEDS_BOOTSTRAP_OPENID_ENFORCED_200,
      expected =
        NeedsBootstrapResponse.Success(
          data =
            NeedsBootstrapResponse.Data(
              bootstrapped = true,
              loginMethod = OpenId,
              availableLoginMethods =
                listOf(
                  AvailableLoginMethod(method = OpenId, isActive = true, displayName = "OpenID"),
                ),
              isMultiUser = true,
              firstOpenIdLoginNeedsPassword = true,
            ),
        ),
    )
}
