package aktual.detekt.rules

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import dev.detekt.api.Finding
import dev.detekt.test.junit.KotlinCoreEnvironmentTest
import dev.detekt.test.utils.KotlinAnalysisApiEngine
import dev.detekt.test.utils.KotlinEnvironmentContainer
import org.intellij.lang.annotations.Language
import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.config.LanguageVersionSettingsImpl
import org.junit.jupiter.api.Test

@KotlinCoreEnvironmentTest
internal class LogTagFromReceiverTest(private val env: KotlinEnvironmentContainer) {
  private val rule = LogTagFromReceiver(empty)

  @Test
  fun `reports call in a lambda with a receiver`() =
    assertReported(
      """
      class Foo {
        fun foo() = launch {
          log.d { "a" }
        }
      }
      """
        .trimIndent(),
      "d" to "Scope",
    )

  @Test
  fun `reports call in a plain lambda nested in one with a receiver`() =
    assertReported(
      """
      class Foo {
        fun foo() = launch {
          plain {
            log.d { "a" }
          }
        }
      }
      """
        .trimIndent(),
      "d" to "Scope",
    )

  @Test
  fun `reports call in a standard library scope function`() =
    assertReported(
      """
      class Foo {
        fun foo() = "x".apply {
          log.i { "a" }
        }
      }
      """
        .trimIndent(),
      "i" to "String",
    )

  @Test
  fun `reports call in an extension function`() =
    assertReported(
      """
      class Foo {
        fun String.foo() {
          log.w { "a" }
        }
      }
      """
        .trimIndent(),
      "w" to "String",
    )

  @Test
  fun `reports call in a top-level extension function`() =
    assertReported(
      """
      fun String.foo() {
        log.w { "a" }
      }
      """
        .trimIndent(),
      "w" to "String",
    )

  @Test
  fun `reports call in an extension property`() =
    assertReported(
      """
      val String.foo: Int
        get() {
          log.v { "a" }
          return 1
        }
      """
        .trimIndent(),
      "v" to "String",
    )

  @Test
  fun `reports call using a context parameter`() =
    assertReported(
      """
      context(scope: Scope)
      fun foo() {
        log.e { "a" }
      }
      """
        .trimIndent(),
      "e" to "Scope",
    )

  @Test
  fun `reports call in a companion object extension function`() =
    assertReported(
      """
      class Foo {
        companion object {
          fun String.foo() {
            log.d { "a" }
          }
        }
      }
      """
        .trimIndent(),
      "d" to "String",
    )

  @Test
  fun `reports call with only a throwable`() =
    assertReported(
      """
      class Foo {
        fun foo(e: Exception) = launch {
          log.wtf(e) { "a" }
        }
      }
      """
        .trimIndent(),
      "wtf" to "Scope",
    )

  @Test
  fun `reports call with a null tag`() =
    assertReported(
      """
      class Foo {
        fun foo() = launch {
          log.d(tag = null) { "a" }
        }
      }
      """
        .trimIndent(),
      "d" to "Scope",
    )

  @Test
  fun `does not report call with a tag`() =
    assertNotReported(
      """
      class Foo {
        fun foo(e: Exception) = launch {
          log.d("Foo") { "a" }
          log.d(tag = "Foo") { "a" }
          log.d("Foo", e) { "a" }
          log.d(t = e, tag = "Foo") { "a" }
        }
      }
      """
        .trimIndent(),
    )

  @Test
  fun `does not report call in a class`() =
    assertNotReported(
      """
      class Foo {
        fun foo() = plain {
          log.d { "a" }
        }
      }
      """
        .trimIndent(),
    )

  @Test
  fun `does not report call in a companion object`() =
    assertNotReported(
      """
      class Foo {
        companion object {
          fun foo() {
            log.d { "a" }
          }
        }
      }
      """
        .trimIndent(),
    )

  @Test
  fun `does not report call in an anonymous object`() =
    assertNotReported(
      """
      class Foo {
        fun foo() = launch {
          object : Runnable {
            override fun run() {
              log.d { "a" }
            }
          }
        }
      }
      """
        .trimIndent(),
    )

  @Test
  fun `does not report receiver with the same outermost class`() =
    assertNotReported(
      """
      class Foo {
        class State

        fun State.foo() {
          log.d { "a" }
        }

        fun Foo.bar() {
          log.d { "a" }
        }
      }
      """
        .trimIndent(),
    )

  @Test
  fun `does not report functions of other classes`() =
    assertNotReported(
      """
      class Other {
        fun d(message: () -> String) = message()
      }

      fun Scope.foo(other: Other) {
        other.d { "a" }
      }
      """
        .trimIndent(),
    )

  private fun assertReported(@Language("kotlin") code: String, vararg calls: Pair<String, String>) {
    val expected = calls.map { (name, type) ->
      "'log.$name' gets its tag from a '$type' receiver, pass a tag explicitly"
    }
    assertThat(lint(code).map { it.message }).containsExactly(*expected.toTypedArray())
  }

  private fun assertNotReported(@Language("kotlin") code: String) = assertThat(lint(code)).isEmpty()

  private fun lint(code: String): List<Finding> =
    KotlinAnalysisApiEngine().use { engine ->
      val file =
        engine.compile(
          code = PREAMBLE + "\n" + code,
          javaSourceRoots = env.javaSourceRoots,
          jvmClasspathRoots = env.jvmClasspathRoots,
          allowCompilationErrors = false,
          languageVersionSettings = SETTINGS,
        )
      rule.visitFile(file, SETTINGS)
    }

  private companion object {
    val SETTINGS =
      LanguageVersionSettingsImpl(
        languageVersion = LATEST_STABLE,
        apiVersion = LATEST_STABLE,
        specificFeatures =
          mapOf(LanguageFeature.ContextParameters to LanguageFeature.State.ENABLED),
      )

    val PREAMBLE = buildString {
      appendLine("package aktual")
      appendLine("object log {")
      for (name in listOf("v", "d", "i", "w", "e", "wtf")) {
        appendLine(
          """
              context(subject: Any)
              inline fun $name(tag: String? = null, t: Throwable? = null, message: () -> String) {}
              context(subject: Any)
              inline fun $name(t: Throwable? = null, message: () -> String) {}
              inline fun $name(tag: String, t: Throwable? = null, message: () -> String) {}
            """
            .trimIndent(),
        )
      }
      appendLine("}")
      appendLine("interface Scope")
      appendLine("fun launch(block: Scope.() -> Unit) = Unit")
      appendLine("fun plain(block: () -> Unit) = Unit")
    }
  }
}
