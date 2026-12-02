package aktual.theme

import androidx.compose.ui.graphics.Color
import assertk.all
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

class JsonCustomColorsTest {
  @Test
  fun `Themes saved without accent colours take them from older colours`() {
    val theme =
      DarkColors.toCustomColors(
        name = "Old",
        repo = CustomThemeRepo.local("old"),
        overrides = mapOf("buttonPrimaryBackground" to Blue),
      )
    val encoded = ThemeJson.encodeToJsonElement(JsonCustomColors.serializer(), theme).jsonObject
    val button = encoded.getValue("button").jsonObject
    val saved =
      JsonObject(
        encoded - "accent" + ("button" to JsonObject(button - "calendarSelectedText")),
      )

    val decoded = ThemeJson.decodeFromJsonElement(JsonCustomColors.serializer(), saved)

    assertThat(decoded).all {
      prop(JsonCustomColors::accent).isEqualTo(Blue)
      prop(JsonCustomColors::accentText).isEqualTo(DarkColors.pageTextLink)
      prop(JsonCustomColors::calendarSelectedText).isEqualTo(DarkColors.buttonPrimaryText)
    }
  }

  @Test
  fun `Themes saved without base colours take them from older colours`() {
    val theme =
      DarkColors.toCustomColors(
        name = "Old",
        repo = CustomThemeRepo.local("old"),
        overrides = mapOf("tableBackground" to Blue, "pageText" to Blue),
      )
    val encoded = ThemeJson.encodeToJsonElement(JsonCustomColors.serializer(), theme).jsonObject
    val saved = JsonObject(encoded - "base")

    val decoded = ThemeJson.decodeFromJsonElement(JsonCustomColors.serializer(), saved)

    assertThat(decoded).all {
      prop(JsonCustomColors::background).isEqualTo(Blue)
      prop(JsonCustomColors::text).isEqualTo(Blue)
      prop(JsonCustomColors::border).isEqualTo(DarkColors.tableBorder)
    }
  }

  @Test
  fun `Themes saved without status colours take them from older colours`() {
    val theme =
      DarkColors.toCustomColors(
        name = "Old",
        repo = CustomThemeRepo.local("old"),
        overrides = mapOf("noticeBorder" to Blue, "pillBackgroundSelected" to Blue),
      )
    val encoded = ThemeJson.encodeToJsonElement(JsonCustomColors.serializer(), theme).jsonObject
    val saved = JsonObject(encoded - "statusBase")

    val decoded = ThemeJson.decodeFromJsonElement(JsonCustomColors.serializer(), saved)

    assertThat(decoded).all {
      prop(JsonCustomColors::success).isEqualTo(Blue)
      prop(JsonCustomColors::infoBackground).isEqualTo(Blue)
      prop(JsonCustomColors::error).isEqualTo(DarkColors.errorBorder)
    }
  }

  @Test
  fun `Themes saved without the subdued sidebar text colour derive it`() {
    val theme = DarkColors.toCustomColors(name = "Old", repo = CustomThemeRepo.local("old"))
    val encoded = ThemeJson.encodeToJsonElement(JsonCustomColors.serializer(), theme).jsonObject
    val navigation = encoded.getValue("navigation").jsonObject
    val saved =
      JsonObject(encoded + ("navigation" to JsonObject(navigation - "sidebarItemTextSubdued")))

    val decoded = ThemeJson.decodeFromJsonElement(JsonCustomColors.serializer(), saved)

    assertThat(decoded)
      .prop(JsonCustomColors::sidebarItemTextSubdued)
      .isEqualTo(DarkColors.sidebarItemTextSubdued)
  }

  private companion object {
    val Blue = Color(0xFF2B8FED)
  }
}
