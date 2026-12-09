package aktual.budget.formula

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

// Cases ported from upstream's packages/loot-core/src/server/rules/formula-action.test.ts
// (actualbudget/actual#9236), plus JavaScript's RegExp behaviour for the rest
class RegexFunctionsTest {
  @Test
  fun `REGEXMATCH matches with and without flags`() = runTest {
    assertThat(evaluate("""=REGEXMATCH("hello world", "hello")""")).isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=REGEXMATCH("hello world", "goodbye")""")).isEqualTo(BooleanValue(false))
    assertThat(evaluate("""=REGEXMATCH("hello world", "HELLO", "i")"""))
      .isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=REGEXMATCH("hello world", "HELLO")""")).isEqualTo(BooleanValue(false))
  }

  @Test
  fun `REGEXEXTRACT returns the match`() = runTest {
    assertThat(evaluate("""=REGEXEXTRACT("hello world", "hello")""")).isEqualTo(TextValue("hello"))
    assertThat(evaluate("""=REGEXEXTRACT("hello world", "goodbye")""")).isEqualTo(TextValue(""))
    assertThat(evaluate("""=REGEXEXTRACT("hello world", "HELLO", "i")"""))
      .isEqualTo(TextValue("hello"))
    assertThat(evaluate("""=REGEXEXTRACT("hello world", "HELLO")""")).isEqualTo(TextValue(""))
  }

  @Test
  fun `REGEXEXTRACT returns capture groups`() = runTest {
    assertThat(evaluate("""=REGEXEXTRACT("hello world", "h(ello)")""")).isEqualTo(TextValue("ello"))
    assertThat(evaluate("""=CONCATENATE(REGEXEXTRACT("hello world", "h(ello) w(orld)"))"""))
      .isEqualTo(TextValue("elloorld"))
    assertThat(evaluate("""=INDEX(REGEXEXTRACT("hello world", "h(ello) w(orld)"), 1, 2)"""))
      .isEqualTo(TextValue("orld"))
    assertThat(evaluate("""=REGEXEXTRACT("ab", "a(x)?b")""")).isEqualTo(TextValue(""))
  }

  @Test
  fun `REGEXEXTRACT returns a row per match with the global flag`() = runTest {
    assertThat(evaluate("""=CONCATENATE(REGEXEXTRACT("a1 b2", "[a-z]\d", "g"))"""))
      .isEqualTo(TextValue("a1b2"))
    assertThat(evaluate("""=INDEX(REGEXEXTRACT("a1 b2", "[a-z]\d", "g"), 2)"""))
      .isEqualTo(TextValue("b2"))
    assertThat(evaluate("""=INDEX(REGEXEXTRACT("a1 b2", "([a-z])(\d)", "g"), 2, 1)"""))
      .isEqualTo(TextValue("b"))
    assertThat(evaluate("""=INDEX(REGEXEXTRACT("a1 b2", "([a-z])(\d)", "g"), 1, 2)"""))
      .isEqualTo(TextValue("1"))
    // A formula's result is the array's first value
    assertThat(evaluate("""=REGEXEXTRACT("a1 b2", "[a-z]\d", "g")""")).isEqualTo(TextValue("a1"))
    assertThat(evaluate("""=REGEXEXTRACT("abc", "\d", "g")""")).isEqualTo(TextValue(""))
  }

  @Test
  fun `REGEXREPLACE replaces with and without flags`() = runTest {
    assertThat(evaluate("""=REGEXREPLACE("hello world", "world", "there")"""))
      .isEqualTo(TextValue("hello there"))
    assertThat(evaluate("""=REGEXREPLACE("hello world", "HELLO", "hi", "i")"""))
      .isEqualTo(TextValue("hi world"))
    assertThat(evaluate("""=REGEXREPLACE("hello world", "HELLO", "hi")"""))
      .isEqualTo(TextValue("hello world"))
  }

  @Test
  fun `REGEXREPLACE expands capture groups`() = runTest {
    assertThat(evaluate("""=REGEXREPLACE("hello world", "h(ello) w(orld)", "hi $1 $2")"""))
      .isEqualTo(TextValue("hi ello orld"))
  }

  @Test
  fun `REGEXREPLACE replaces every match unless the flags leave out g`() = runTest {
    assertThat(evaluate("""=REGEXREPLACE("hello world hello", "hello", "hi", "")"""))
      .isEqualTo(TextValue("hi world hello"))
    assertThat(evaluate("""=REGEXREPLACE("hello world hello", "hello", "hi")"""))
      .isEqualTo(TextValue("hi world hi"))
    assertThat(evaluate("""=REGEXREPLACE("a b c", " ")""")).isEqualTo(TextValue("abc"))
    assertThat(evaluate("""=REGEXREPLACE("abc", "x*", "-")""")).isEqualTo(TextValue("-a-b-c-"))
  }

  @Test
  fun `Sticky flag only matches from the start`() = runTest {
    assertThat(evaluate("""=REGEXMATCH("ab", "b", "y")""")).isEqualTo(BooleanValue(false))
    assertThat(evaluate("""=REGEXREPLACE("aab", "a", "x", "gy")""")).isEqualTo(TextValue("xxb"))
    assertThat(evaluate("""=REGEXREPLACE("aba", "a", "x", "gy")""")).isEqualTo(TextValue("xba"))
  }

  @Test
  fun `Dot matches new lines with the s flag`() = runTest {
    assertThat(evaluate("""=REGEXMATCH(CHAR(10), ".")""")).isEqualTo(BooleanValue(false))
    assertThat(evaluate("""=REGEXMATCH(CHAR(10), ".", "s")""")).isEqualTo(BooleanValue(true))
  }

  @Test
  fun `Bad patterns and flags are errors`() = runTest {
    assertThat(evaluate("""=REGEXMATCH("a", "(")""")).isError(Value, InvalidRegex)
    assertThat(evaluate("""=REGEXEXTRACT("a", "a", "x")""")).isError(Value, InvalidRegex)
    assertThat(evaluate("""=REGEXREPLACE("a", "a", "b", "gg")""")).isError(Value, InvalidRegex)
    assertThat(evaluate("""=REGEXMATCH("a", "a", "uv")""")).isError(Value, InvalidRegex)
  }
}
