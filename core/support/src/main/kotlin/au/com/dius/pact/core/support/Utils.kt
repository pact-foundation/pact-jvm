package au.com.dius.pact.core.support

import io.github.oshai.kotlinlogging.KotlinLogging
import org.apache.commons.lang3.RandomUtils
import java.io.IOException
import java.net.ServerSocket
import java.util.Locale
import java.util.jar.JarInputStream
import kotlin.reflect.full.cast
import kotlin.reflect.full.declaredMemberProperties

private val logger = KotlinLogging.logger {}

/**
 * Common utility functions
 */
@Suppress("TooManyFunctions")
object Utils {
  /**
   * Recursively extracts a sequence of keys from a recursive Map structure
   */
  fun extractFromMap(json: Map<String, Any>, vararg s: String): Any? {
    return if (s.size == 1) {
      json[s.first()]
    } else if (json.containsKey(s.first())) {
      val map = json[s.first()]
      if (map is Map<*, *>) {
        extractFromMap(map as Map<String, Any>, *s.drop(1).toTypedArray())
      } else {
        null
      }
    } else {
      null
    }
  }

  /**
   * Looks up a key in a map of a particular type. If the key does not exist, or the value is not the correct type,
   * returns the default value
   */
  fun <T : Any> lookupInMap(map: Map<String, Any?>, key: String, clazz: Class<T>, default: T): T {
    return if (map.containsKey(key)) {
      val value = map[key]
      val valClass = clazz.kotlin
      if (valClass.isInstance(value)) {
        valClass.cast(value)
      } else {
        default
      }
    } else {
      default
    }
  }

  /**
   * Looks up a key in a map, expecting a map of strings to strings as the value. If the key does not exist, or the
   * value is not a map with only string keys and values, returns an empty map.
   */
  @Suppress("UNCHECKED_CAST")
  fun lookupStringMapInMap(map: Map<String, Any?>, key: String): Map<String, String> {
    val value = map[key]
    return if (value is Map<*, *> && value.all { it.key is String && it.value is String }) {
      value as Map<String, String>
    } else {
      emptyMap()
    }
  }

  /**
   * Finds a random open port between the min and max port values
   */
  fun randomPort(lower: Int = 10000, upper: Int = 60000): Int {
    var port: Int? = null
    var count = 0
    while (port == null && count < 20) {
      val randomPort = RandomUtils.insecure().randomInt(lower, upper)
      if (portAvailable(randomPort)) {
        port = randomPort
      }
      count++
    }

    return port ?: 0
  }

  /**
   * Determines if the given port number is available. Does this by trying to open a socket and then
   * immediately
   * closing it.
   */
  fun portAvailable(p: Int): Boolean {
    var socket: ServerSocket? = null
    return try {
      socket = ServerSocket(p)
      true
    } catch (_: IOException) {
      false
    } finally {
      try {
        socket?.close()
      } catch (_: Throwable) { }
    }
  }

  /**
   * Returns a list of pairs of all the permutations of combining two lists
   */
  fun <T1, T2> permutations(list1: List<T1>, list2: List<T2>): List<Pair<T1?, T2?>> {
    val result = mutableListOf<Pair<T1?, T2?>>()
    if (list1.isNotEmpty() || list2.isNotEmpty()) {
      val firstList = list1.ifEmpty { listOf<T1?>(null) }
      val secondList = list2.ifEmpty { listOf<T2?>(null) }
      for (item1 in firstList) {
        for (item2 in secondList) {
          result.add(item1 to item2)
        }
      }
    }
    return result
  }

  /**
   * Recursively converts an object properties into a map structure
   */
  fun objectToJsonMap(obj: Any?): Map<String, Any?>? {
    return if (obj != null) {
      obj::class.declaredMemberProperties.associate { prop ->
        val key = prop.name
        val value = prop.getter.call(obj)
        key to jsonSafeValue(value)
      }
    } else {
      null
    }
  }

  /**
   * Ensures a value is safe to be converted into JSON
   */
  fun jsonSafeValue(value: Any?): Any? {
    return if (value != null) {
      when (value) {
        is Boolean -> value
        is String -> value
        is Number -> value
        is Enum<*> -> value.toString()
        is Map<*, *> -> value.entries.associate { it.key.toString() to jsonSafeValue(it.value) }
        is Collection<*> -> value.map { jsonSafeValue(it) }
        else -> objectToJsonMap(value)
      }
    } else {
      null
    }
  }

  /**
   * Tries to lookup the version of the library that invoked this method by accessing the Implementation-Version
   * from the Jar manifest
   */
  fun lookupVersion(clazz: Class<*>): String {
    val url = clazz.protectionDomain?.codeSource?.location
    return if (url != null) {
      val openStream = url.openStream()
      try {
        val jarStream = JarInputStream(openStream)
        jarStream.manifest?.mainAttributes?.getValue("Implementation-Version") ?: ""
      } catch (e: IOException) {
        logger.warn(e) { "Could not load pact-jvm manifest" }
        ""
      } finally {
        openStream.close()
      }
    } else {
      ""
    }
  }

  private val SIZE_REGEX = Regex("(\\d+)(\\w+)")
  private val DATA_SIZES = listOf("b", "kb", "mb", "gb", "tb")

  fun sizeOf(value: String): Result<Int, String> {
    val matchResult = SIZE_REGEX.matchEntire(value.lowercase(Locale.getDefault()))
    return if (matchResult != null) {
      val unitPower = DATA_SIZES.indexOf(matchResult.groupValues[2])
      val amount = matchResult.groupValues[1].toLongOrNull()
      if (unitPower >= 0 && amount != null) {
        // Cap at Int.MAX_VALUE instead of overflowing: sizes of 2gb and above
        // used to wrap around to negative values. Callers compare the result
        // against an Int length, so the cap preserves the intended meaning.
        val multiplier = 1L shl (10 * unitPower)
        if (amount > Int.MAX_VALUE / multiplier) {
          Result.Ok(Int.MAX_VALUE)
        } else {
          Result.Ok((amount * multiplier).toInt())
        }
      } else {
        Result.Err("'$value' is not a valid data size")
      }
    } else {
      Result.Err("'$value' is not a valid data size")
    }
  }

  /**
   * Looks up a value from the environment, first by looking for the JVM system property with the key, then
   * looking for an environment variable with the key, then looking for the snake-cased version of the key as an
   * environment variable.
   */
  fun lookupEnvironmentValue(key: String): String? {
    return lookupEnvironmentValue(key, { k: String -> System.getProperty(k) }, { k: String -> System.getenv(k) })
  }

  /**
   * Looks up a value from the environment, first by looking for the JVM system property with the key, then
   * looking for an environment variable with the key, then looking for the snake-cased version of the key as an
   * environment variable.
   */
  fun lookupEnvironmentValue(
    key: String,
    sysLookup: (key: String) -> String?,
    envLookup: (key: String) -> String?
  ): String? {
    var value: String? = sysLookup(key)
    if (value.isNullOrEmpty()) {
      value = envLookup(key)
    }
    if (value.isNullOrEmpty()) {
      value = envLookup(snakeCase(key))
    }
    return value
  }

  /**
   * Convert a value to snake-case form (a.b.c -> A_B_C)
   */
  private fun snakeCase(key: String) = key.split('.').joinToString("_") { it.uppercase(Locale.getDefault()) }

  /**
   * Try to convert an any to an Int, throwing an exception if the conversion can't happen
   */
  @Suppress("TooGenericExceptionThrown")
  fun toInt(any: Any?): Int {
    if (any == null) {
      throw RuntimeException("Required an integer value, but got a NULL")
    } else {
      return when (any) {
        is Number -> any.toInt()
        is String -> any.toInt()
        else -> throw RuntimeException("Required an integer value, but got a $any")
      }
    }
  }
}
