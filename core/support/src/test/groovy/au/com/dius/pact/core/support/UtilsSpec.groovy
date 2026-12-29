package au.com.dius.pact.core.support

import kotlin.Pair
import spock.lang.Specification
import spock.lang.Unroll

@SuppressWarnings('UnnecessaryBooleanExpression')
class UtilsSpec extends Specification {

  @Unroll
  def 'lookupInMap'() {
    expect:
    Utils.INSTANCE.lookupInMap(map, 'key', clazz, defaultVal) == value

    where:

    map          | clazz   | defaultVal || value
    [:]          | Boolean | true       || true
    [key: '']    | Boolean | true       || true
    [key: false] | Boolean | true       || false
    [key: null]  | Boolean | true       || true
  }

  @Unroll
  def 'lookupStringMapInMap - #description'() {
    expect:
    Utils.INSTANCE.lookupStringMapInMap(map, 'key') == value

    where:

    description                        | map                              || value
    'missing key'                      | [:]                              || [:]
    'null value'                       | [key: null]                      || [:]
    'value is not a map'               | [key: 'not a map']               || [:]
    'empty map'                        | [key: [:]]                       || [:]
    'string keys and values'           | [key: [a: '1', b: '2']]          || [a: '1', b: '2']
    'a value is not a string'          | [key: [a: '1', b: 2]]            || [:]
    'a key is not a string'            | [key: ['1': 'a', 2: 'b']]        || [:]
  }

  def 'permutations'() {
    given:
    List<Integer> list1 = [1, 2, 3]
    List<String> list2 = ['A', 'B']

    when:
    def result = Utils.INSTANCE.permutations(list1, list2)

    then:
    result == [
      new Pair(1, 'A'),
      new Pair(1, 'B'),
      new Pair(2, 'A'),
      new Pair(2, 'B'),
      new Pair(3, 'A'),
      new Pair(3, 'B')
    ]
  }

  def 'permutations when the first list is empty'() {
    given:
    List<Integer> list1 = []
    List<String> list2 = ['A', 'B']

    when:
    def result = Utils.INSTANCE.permutations(list1, list2)

    then:
    result == [
      new Pair(null, 'A'),
      new Pair(null, 'B')
    ]
  }

  def 'permutations when the second list is empty'() {
    given:
    List<Integer> list1 = [1, 2, 3]
    List<String> list2 = []

    when:
    def result = Utils.INSTANCE.permutations(list1, list2)

    then:
    result == [
      new Pair(1, null),
      new Pair(2, null),
      new Pair(3, null)
    ]
  }

  def 'permutations when the lists are empty'() {
    given:
    List<Integer> list1 = []
    List<String> list2 = []

    when:
    def result = Utils.INSTANCE.permutations(list1, list2)

    then:
    result == []
  }

  @Unroll
  def 'sizeOf "#size"'() {
    expect:
    Utils.INSTANCE.sizeOf(size) == result

    where:

    size       || result
    ''         || new Result.Err("'' is not a valid data size")
    '100'      || new Result.Err("'100' is not a valid data size")
    'aksldjsk' || new Result.Err("'aksldjsk' is not a valid data size")
    '-kb'      || new Result.Err("'-kb' is not a valid data size")
    '-1kb'     || new Result.Err("'-1kb' is not a valid data size")
    '22b'      || new Result.Ok(22)
    '2kb'      || new Result.Ok(2048)
    '2KB'      || new Result.Ok(2048)
    '2mb'      || new Result.Ok(2048 * 1024)
    '1gb'      || new Result.Ok(1024 * 1024 * 1024)
    '2gb'      || new Result.Ok(Integer.MAX_VALUE)
    '3gb'      || new Result.Ok(Integer.MAX_VALUE)
    '2tb'      || new Result.Ok(Integer.MAX_VALUE)
    '9999999999kb' || new Result.Ok(Integer.MAX_VALUE)
    '99999999999999999999kb' || new Result.Err("'99999999999999999999kb' is not a valid data size")
  }

  @Unroll
  @SuppressWarnings(['LineLength', 'ClosureAsLastMethodParameter'])
  def 'lookup value from environment - #description'() {
    given:

    def env = [
      'pact.publish.branch': 'value 2',
      'PACT_PUBLISH_BRANCH2': 'value 3'
    ]

    expect:
    Utils.INSTANCE.lookupEnvironmentValue(key, { it == key ? sysProp : null }, { env[it] }) == result

    where:

    description                                          | key                    | sysProp | result
    'key is a system property'                           | 'pact.publish.branch'  | 'value' | 'value'
    'key is an environment variable'                     | 'pact.publish.branch'  | null    | 'value 2'
    'key is an environment variable 2'                   | 'pact.publish.branch'  | ''      | 'value 2'
    'snake-case value of key is an environment variable' | 'pact.publish.branch2' | ''      | 'value 3'
    'key is not found'                                   | 'pact.publish.branch3' | null    | null
  }
}
