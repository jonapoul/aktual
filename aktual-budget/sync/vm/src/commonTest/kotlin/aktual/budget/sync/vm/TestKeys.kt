package aktual.budget.sync.vm

import aktual.core.model.KeyId
import aktual.core.model.Password

internal val TEST_KEY_PASSWORD = Password("P@ssw0rd!")

internal val TEST_KEY_ID = KeyId("a57fc3bf-fa98-44f2-82b7-54b4755703a9")

internal const val TEST_KEY_RESPONSE =
  """
  {
    "status": "ok",
    "data": {
      "id": "a57fc3bf-fa98-44f2-82b7-54b4755703a9",
      "salt": "1EqpueIJKQLC8Sbyfr0mH3Am+wyB0J6TTteJg/Yux0I=",
      "test": "{\"value\":\"CSoGSJ0+CX+sTq4xkaOBIVXoALreifDvbZ9Vwdx5R/yZPwwfoaMViDn/DH6J4mDuebTD5XF13z9PbzMw4hR4DJFD3OJKKtSDen0ozNfGxhQRELkGKLcsWMxzhjWDM1LQjRi9PUi2mEA=\",\"meta\":{\"keyId\":\"a57fc3bf-fa98-44f2-82b7-54b4755703a9\",\"algorithm\":\"aes-256-gcm\",\"iv\":\"dzrtFWZRScdJy6xq\",\"authTag\":\"hJodLzlWpyS4w9ZSn/iyfQ==\"}}"
    }
  }
  """
    .trimIndent()
