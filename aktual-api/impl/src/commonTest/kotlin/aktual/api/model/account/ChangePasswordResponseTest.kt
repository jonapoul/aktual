package aktual.api.model.account

import aktual.test.AccountResponses
import kotlin.test.Test

class ChangePasswordResponseTest {
  @Test
  fun `Decode from JSON 200`() =
    testDecoding(
      json = AccountResponses.CHANGE_PASSWORD_SUCCESS_200,
      expected = ChangePasswordResponse.Success(),
    )

  @Test
  fun `Decode from JSON 400`() =
    testDecoding(
      json = AccountResponses.CHANGE_PASSWORD_INVALID_CURRENT_400,
      expected = ChangePasswordResponse.Failure(reason = InvalidCurrentPassword),
    )

  @Test
  fun `Decode from JSON 401`() =
    testDecoding(
      json = AccountResponses.CHANGE_PASSWORD_TOKEN_NOT_FOUND_401,
      expected =
        ChangePasswordResponse.Failure(
          reason = Unauthorized,
          details = "token-not-found",
        ),
    )
}
