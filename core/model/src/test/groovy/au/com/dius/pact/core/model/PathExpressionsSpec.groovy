package au.com.dius.pact.core.model

import spock.lang.Issue
import spock.lang.Specification
import spock.lang.Unroll

@SuppressWarnings(['LineLength', 'UnnecessaryBooleanExpression'])
class PathExpressionsSpec extends Specification {

  def 'Parse Path Exp Handles Empty String'() {
    expect:
    PathExpressionsKt.parsePath('') == []
  }

  def 'Parse Path Exp Handles Root'() {
    expect:
    PathExpressionsKt.parsePath('$') == [PathToken.Root.INSTANCE]
  }

  def 'Parse Path Exp Handles Missing Root'() {
    when:
    PathExpressionsKt.parsePath('adsjhaskjdh')

    then:
    def ex = thrown(InvalidPathExpression)
    ex.message == 'Path expression "adsjhaskjdh" does not start with a root marker "$"'
  }

  def 'Parse Path Exp Handles Missing Path'() {
    when:
    PathExpressionsKt.parsePath('$adsjhaskjdh')

    then:
    def ex = thrown(InvalidPathExpression)
    ex.message == 'Expected a "." or "[" instead of "a" in path expression "$adsjhaskjdh" at index 1'
  }

  @Unroll
  def 'Parse Path Exp Handles Missing Path Name in "#expression"'() {
    when:
    PathExpressionsKt.parsePath(expression)

    then:
    def ex = thrown(InvalidPathExpression)
    ex.message == message

    where:

    expression | message
    '$.'       | 'Expected a path after "." in path expression "$." at index 1'
    '$.a.b.c.' | 'Expected a path after "." in path expression "$.a.b.c." at index 7'
  }

  @Unroll
  def 'Parse Path Exp Handles Invalid Identifiers in "#expression"'() {
    when:
    PathExpressionsKt.parsePath(expression)

    then:
    def ex = thrown(InvalidPathExpression)
    ex.message == message

    where:

    expression  | message
    '$.abc!'    | '"!" is not allowed in an identifier in path expression "$.abc!" at index 5'
    '$.a.b.c.}' | 'Expected either a "*" or path identifier in path expression "$.a.b.c.}" at index 8'
  }

  @Unroll
  def 'Parse Path Exp With Simple Identifiers - #expression'() {
    expect:
    PathExpressionsKt.parsePath(expression) == result

    where:

    expression | result
    '$.a'      | [PathToken.Root.INSTANCE, new PathToken.Field('a')]
    '$.a-b'    | [PathToken.Root.INSTANCE, new PathToken.Field('a-b')]
    '$.a_b'    | [PathToken.Root.INSTANCE, new PathToken.Field('a_b')]
    '$._b'     | [PathToken.Root.INSTANCE, new PathToken.Field('_b')]
    '$.a.b.c'  | [PathToken.Root.INSTANCE, new PathToken.Field('a'), new PathToken.Field('b'),
                  new PathToken.Field('c')]
  }

  @Unroll
  def 'Parse Path Exp With Punctuation in Identifiers - #expression'() {
    expect:
    PathExpressionsKt.parsePath(expression) == result

    where:

    expression                            | result
    '$.container_records.example-ABC'     | [PathToken.Root.INSTANCE, new PathToken.Field('container_records'), new PathToken.Field('example-ABC')]
    '$.container_records.example_ABC'     | [PathToken.Root.INSTANCE, new PathToken.Field('container_records'), new PathToken.Field('example_ABC')]
    '$.container_records.example:ABC'     | [PathToken.Root.INSTANCE, new PathToken.Field('container_records'), new PathToken.Field('example:ABC')]
    "\$.container_records['example:ABC']" | [PathToken.Root.INSTANCE, new PathToken.Field('container_records'), new PathToken.Field('example:ABC')]
    "\$.container_records['example/ABC']" | [PathToken.Root.INSTANCE, new PathToken.Field('container_records'), new PathToken.Field('example/ABC')]
  }

  @Unroll
  def 'Parse Path Exp With Star Instead Of Identifiers - #expression'() {
    expect:
    PathExpressionsKt.parsePath(expression) == result

    where:

    expression | result
    '$.*'      | [PathToken.Root.INSTANCE, PathToken.Star.INSTANCE]
    '$.a.*.c'  | [PathToken.Root.INSTANCE, new PathToken.Field('a'), PathToken.Star.INSTANCE,
                  new PathToken.Field('c')]
  }

  @Unroll
  def 'Parse Path Exp With Bracket Notation - #expression'() {
    expect:
    PathExpressionsKt.parsePath(expression) == result

    where:

    expression         | result
    "\$['val1']"       | [PathToken.Root.INSTANCE, new PathToken.Field('val1')]
    "\$.a['val@1.'].c" | [PathToken.Root.INSTANCE, new PathToken.Field('a'), new PathToken.Field('val@1.'),
                          new PathToken.Field('c')]
    "\$.a[1].c"        | [PathToken.Root.INSTANCE, new PathToken.Field('a'), new PathToken.Index(1),
                          new PathToken.Field('c')]
    "\$.a[*].c"        | [PathToken.Root.INSTANCE, new PathToken.Field('a'), PathToken.StarIndex.INSTANCE,
                          new PathToken.Field('c')]
  }

  @Unroll
  def 'Parse Path Exp With Invalid Bracket Notation - #expression'() {
    when:
    PathExpressionsKt.parsePath(expression)

    then:
    def ex = thrown(InvalidPathExpression)
    ex.message == message

    where:

    expression                | message
    '$['                      | 'Expected a "\'" (single quote) or a digit in path expression "$[" after index 1'
    '$[\''                    | 'Unterminated string in path expression "$[\'" at index 2'
    '$[\'Unterminated string' | 'Unterminated string in path expression "$[\'Unterminated string" at index 21'
    '$[\'\']'                 | 'Empty strings are not allowed in path expression "$[\'\']" at index 3'
    '$[\'test\'.b.c'          | 'Unterminated brackets, found "." instead of "]" in path expression "$[\'test\'.b.c" at index 8'
    '$[\'test\''              | 'Unterminated brackets in path expression "$[\'test\'" at index 2'
    '$[\'test\']b.c'          | 'Expected a "." or "[" instead of "b" in path expression "$[\'test\']b.c" at index 9'
  }

  @Unroll
  def 'Parse Path Exp With Invalid Bracket Index Notation - #expression'() {
    when:
    PathExpressionsKt.parsePath(expression)

    then:
    def ex = thrown(InvalidPathExpression)
    ex.message == message

    where:

    expression | message
    '$[dhghh]' | 'Indexes can only consist of numbers or a "*", found "d" instead in path expression "$[dhghh]" at index 2'
    '$[12abc]' | 'Indexes can only consist of numbers or a "*", found "a" instead in path expression "$[12abc]" at index 4'
    '$[]'      | 'Empty bracket expressions are not allowed in path expression "$[]" at index 2'
    '$[-1]'    | 'Indexes can only consist of numbers or a "*", found "-" instead in path expression "$[-1]" at index 2'
  }

  @Unroll
  def 'Constructing valid path expressions'() {
    expect:
    PathExpressionsKt.constructValidPath(segment, root, true) == result

    where:

    segment | root  || result
    ''      | ''    || ''
    'a'     | ''    || 'a'
    ''      | 'a'   || 'a'
    'a'     | 'a'   || 'a.a'
    'a'     | 'a.'  || 'a.a'
    'a'     | 'a.b' || 'a.b.a'
    'a$'    | 'a.b' || "a.b['a\$']"
    'a b'   | 'a.b' || "a.b['a b']"
    '$a.b'  | 'a.b' || "a.b['\$a.b']"
    '*'     | 'a.b' || 'a.b.*'
    '1234'  | 'a.b' || 'a.b[1234]'
  }

  @Unroll
  def 'correctly generates a key for an attribute name'() {
    expect:
    PathExpressionsKt.constructValidPath(name, 'a.b.c.', true) == result

    where:

    name         | result
    'a'          | 'a.b.c.a'
    'a1'         | 'a.b.c.a1'
    '_a'         | 'a.b.c._a'
    '@a'         | 'a.b.c.@a'
    '#a'         | 'a.b.c.#a'
    'b-a'        | 'a.b.c.b-a'
    'b:a'        | 'a.b.c.b:a'
    '01/01/2001' | "a.b.c['01/01/2001']"
    'a['         | "a.b.c['a[']"
  }

  @Issue('#1851')
  def 'Constructing valid path expressions where numbers are not considered indices'() {
    expect:
    PathExpressionsKt.constructValidPath('1234', 'a.b', false) == 'a.b.1234'
  }

  def 'construct path from tokens'() {
    expect:
    PathExpressionsKt.pathFromTokens(tokens) == result

    where:

    tokens                                                                            | result
    []                                                                                | ''
    [PathToken.Root.INSTANCE]                                                         | '$'
    [PathToken.Root.INSTANCE, new PathToken.Field('a')]                               | '$.a'
    [new PathToken.Field('a')]                                                        | 'a'
    [PathToken.Root.INSTANCE, new PathToken.Field('a.b')]                             | '$[\'a.b\']'
    [new PathToken.Field('a.b')]                                                      | '[\'a.b\']'
    [PathToken.Root.INSTANCE, PathToken.Star.INSTANCE]                                | '$.*'
    [PathToken.Star.INSTANCE]                                                         | '*'
    [PathToken.Root.INSTANCE, PathToken.StarIndex.INSTANCE]                           | '$[*]'
    [PathToken.StarIndex.INSTANCE]                                                    | '[*]'
    [PathToken.Root.INSTANCE, new PathToken.Field('a'), PathToken.StarIndex.INSTANCE] | '$.a[*]'
  }

  def 'parsing the same expression again returns the cached tokens'() {
    expect:
    PathExpressionsKt.parsePath('$.cached.path[*]').is(PathExpressionsKt.parsePath('$.cached.path[*]'))
  }

  def 'cached tokens cannot be modified by a caller'() {
    when:
    PathExpressionsKt.parsePath('$.immutable.path').add(PathToken.StarIndex.INSTANCE)

    then:
    thrown(UnsupportedOperationException)
  }

  def 'an invalid expression is not cached and fails every time'() {
    when:
    PathExpressionsKt.parsePath('not.a.path')

    then:
    thrown(InvalidPathExpression)

    when:
    PathExpressionsKt.parsePath('not.a.path')

    then:
    thrown(InvalidPathExpression)
  }
}
