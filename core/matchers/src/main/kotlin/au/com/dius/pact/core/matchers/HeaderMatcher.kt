package au.com.dius.pact.core.matchers

import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

object HeaderMatcher {

  fun matchHeaderWithParameters(headerKey: String, expected: String, actual: String): HeaderMismatch? {
    val expectedValues = expected.split(';').map { it.trim() }
    val actualValues = actual.split(';').map { it.trim() }
    val expectedValue = expectedValues.first()
    val actualValue = actualValues.first()
    val expectedParameters = parseParameters(expectedValues.drop(1))
    val actualParameters = parseParameters(actualValues.drop(1))
    val headerMismatch = HeaderMismatch(headerKey, expected, actual,
      "Expected header '$headerKey' to have value '$expected' but was '$actual'")

    val mismatch = if (expectedValue.equals(actualValue, ignoreCase = true)) {
      expectedParameters.map { entry ->
        if (actualParameters.contains(entry.key)) {
          if (entry.value.equals(actualParameters[entry.key], ignoreCase = true)) null
          else headerMismatch
        } else headerMismatch
      }.filterNotNull().firstOrNull()
    } else {
      headerMismatch
    }

    logger.debug { "Comparing $headerKey header: '$actual' to '$expected' -> $mismatch" }

    return mismatch
  }

  @JvmStatic
  fun parseParameters(values: List<String>): Map<String, String> {
    return values.map { value -> value.split('=').map { it.trim() } }
      .associate { it.first() to it.component2() }
  }

  fun stripWhiteSpaceAfterCommas(str: String): String = Regex(",\\s*").replace(str, ",")

  /**
   * If the values are the same after splitting both on commas. Only true when there are more actual values than
   * expected ones, i.e. the actual value was split and the whitespace around the commas is lost.
   */
  fun sameValuesWhenSplit(expected: List<String>, actual: List<String>): Boolean {
    val split = { values: List<String> -> values.flatMap { it.split(',') }.map { it.trim() } }
    return actual.size > expected.size && split(expected) == split(actual)
  }

  /**
   * Compares the expected header value to the actual, delegating to any matching rules if present
   */
  @JvmStatic
  fun compareHeader(headerKey: String, expected: String, actual: String, context: MatchingContext): HeaderMismatch? {
    logger.debug { "Comparing header '$headerKey': '$actual' to '$expected'" }

    val comparator = Comparator<String> { a, b -> a.compareTo(b, ignoreCase = true) }
    return when {
      context.matcherDefined(listOf(headerKey), comparator) -> {
        val matchResult = Matchers.domatch(context, listOf(headerKey), expected, actual,
          HeaderMismatchFactory, comparator)
        return matchResult.fold(null as HeaderMismatch?) { acc, item -> acc?.merge(item) ?: item }
      }
      headerKey.equals("Content-Type", ignoreCase = true) ||
        headerKey.equals("Accept", ignoreCase = true) -> matchHeaderWithParameters(headerKey, expected, actual)
      stripWhiteSpaceAfterCommas(expected) == stripWhiteSpaceAfterCommas(actual) -> null
      else -> HeaderMismatch(headerKey, expected, actual, "Expected header '$headerKey' to have value " +
        "'$expected' but was '$actual'")
    }
  }
}
