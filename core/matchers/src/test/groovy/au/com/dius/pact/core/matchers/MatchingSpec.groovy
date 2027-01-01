package au.com.dius.pact.core.matchers

import au.com.dius.pact.core.model.OptionalBody
import au.com.dius.pact.core.model.PactReaderKt
import au.com.dius.pact.core.model.Request
import au.com.dius.pact.core.model.Response
import au.com.dius.pact.core.model.matchingrules.ContentTypeMatcher
import au.com.dius.pact.core.model.matchingrules.DateMatcher
import au.com.dius.pact.core.model.matchingrules.EachValueMatcher
import au.com.dius.pact.core.model.matchingrules.MatchingRuleCategory
import au.com.dius.pact.core.model.matchingrules.MatchingRulesImpl
import au.com.dius.pact.core.model.matchingrules.RegexMatcher
import au.com.dius.pact.core.model.matchingrules.TypeMatcher
import au.com.dius.pact.core.model.matchingrules.ValuesMatcher
import au.com.dius.pact.core.model.matchingrules.expressions.MatchingRuleDefinition
import spock.lang.Issue
import spock.lang.Specification

import static au.com.dius.pact.core.matchers.Matchers.domatch
import static au.com.dius.pact.core.model.PathExpressionsKt.constructPath

class MatchingSpec extends Specification {

  private static Request request
  private MatchingContext headerContext
  private MatchingContext metadataContext
  private MatchingContext bodyContext

  def setup() {
    request = new Request('GET', '/', PactReaderKt.queryStringToMap('q=p&q=p2&r=s'),
      [testreqheader: 'testreqheadervalue'], OptionalBody.body('{"test": true}'.bytes))
    headerContext = new MatchingContext(new MatchingRuleCategory('header'), true)
    metadataContext = new MatchingContext(new MatchingRuleCategory('header'), true)
    bodyContext = new MatchingContext(new MatchingRuleCategory('body'), true)
  }

  def 'Header Matching - match empty'() {
    expect:
    Matching.matchHeaders(new Request('', ''), new Request('', ''), headerContext).empty
  }

  def 'Header Matching - match same headers'() {
    expect:
    Matching.matchHeaders(new Request('', '', [:], [A: ['B']]),
      new Request('', '', [:], [A: ['B']]), headerContext) == [new HeaderMatchResult('A', [])]
  }

  def 'Header Matching - ignore additional headers'() {
    expect:
    Matching.matchHeaders(new Request('', '', [:], [A: ['B']]),
      new Request('', '', [:], [A: ['B'], C: ['D']]), headerContext) == [new HeaderMatchResult('A', [])]
  }

  def 'Header Matching - complain about missing headers'() {
    expect:
    Matching.matchHeaders(new Request('', '', [:], [A: ['B'], C: ['D']]),
      new Request('', '', [:], [A: ['B']]), headerContext) == [
        new HeaderMatchResult('A', []),
        new HeaderMatchResult('C', [mismatch])
      ]

    where:
    mismatch = new HeaderMismatch('C', 'D', '', "Expected a header 'C' but was missing")
  }

  def 'Header Matching - complain about incorrect headers'() {
    expect:
    Matching.matchHeaders(new Request('', '', [:], [A: ['B']]),
      new Request('', '', [:], [A: ['C']]), headerContext) == [new HeaderMatchResult('A', [mismatch])]

    where:
    mismatch = new HeaderMismatch('A', 'B', 'C', "Expected header 'A' to have value 'B' but was 'C'")
  }

  @Issue('#1862')
  def 'Header Matching - applies a matcher to the whole value when the actual value was split'() {
    given:
    def category = new MatchingRuleCategory('header')
    category.addRule('Accept', new RegexMatcher(regex))
    def context = new MatchingContext(category, true)
    def expected = new Request('', '', [:], [Accept: ['application/json, application/*+json']])
    def actual = new Request('', '', [:], [Accept: ['application/json', 'application/*+json']])

    expect:
    Matching.matchHeaders(expected, actual, context)[0].result.empty == matches

    where:
    regex                         | matches
    'application/json.*'          | true
    'application/(json|\\*\\+json)' | true
    'text/.*'                     | false
  }

  def 'Header Matching - without a matcher, compares all the values when the actual value was split'() {
    given:
    def expected = new Request('', '', [:], [(header): expectedValues])
    def actual = new Request('', '', [:], [(header): actualValues])

    expect:
    Matching.matchHeaders(expected, actual, headerContext)[0].result.empty == matches

    where:
    header     | expectedValues                         | actualValues                             | matches
    'X-Custom' | ['a, b']                               | ['a', 'b']                               | true
    'X-Custom' | ['a,b']                                | ['a', 'b']                               | true
    'X-Custom' | ['a , b']                              | ['a', 'b']                               | true
    'X-Custom' | ['a, b, c']                            | ['a, b', 'c']                            | true
    'X-Custom' | ['a, b', 'c']                          | ['a', 'b', 'c']                          | true
    'X-Custom' | ['a', 'b']                             | ['a', 'b']                               | true
    'X-Custom' | ['a, b']                               | ['a', 'c']                               | false
    'X-Custom' | ['a, b']                               | ['b', 'a']                               | false
    'X-Custom' | ['a, b']                               | ['a', 'b', 'c']                          | false
    'X-Custom' | ['a, b, c']                            | ['a', 'b']                               | false
    'X-Custom' | ['a']                                  | ['a', 'b']                               | false
    'X-Custom' | ['{"a": "x ,y"}']                      | ['{"a": "x, y"}']                        | false
    'Accept'   | ['application/json;q=0.5, text/plain'] | ['application/json;q=0.5', 'text/plain'] | true
    'Accept'   | ['application/json']                   | ['application/json;q=0.5', 'text/plain'] | false
  }

  def 'Metadata Matching - match empty'() {
    expect:
    Matching.compareMessageMetadata([:], [:], metadataContext).empty
  }

  def 'Metadata Matching - match same metadata'() {
    expect:
    Matching.compareMessageMetadata([x: 1], [x: 1], metadataContext).empty
  }

  def 'Metadata Matching - ignore additional keys'() {
    expect:
    Matching.compareMessageMetadata([A: 'B'], [A: 'B', C: 'D'], metadataContext).empty
  }

  def 'Metadata Matching - complain about missing keys'() {
    expect:
    Matching.compareMessageMetadata([A: 'B', C: 'D'], [A: 'B'], metadataContext) == mismatch

    where:
    mismatch = [
      new MetadataMismatch('C', 'D', null, "Expected metadata 'C' but was missing")
    ]
  }

  def 'Metadata Matching - complain about incorrect keys'() {
    expect:
    Matching.compareMessageMetadata([A: 'B'], [A: 'C'], metadataContext) == mismatch

    where:
    mismatch = [
      new MetadataMismatch('A', 'B', 'C',
        "Expected 'C' (String) to be equal to 'B' (String)")
    ]
  }

  def 'Metadata Matching - ignores missing content type'() {
    expect:
    Matching.compareMessageMetadata([A: 'B', contentType: 'D'], [A: 'B'], metadataContext).empty
  }

  def 'Body Matching - compares the bytes of the body'() {
    expect:
    Matching.INSTANCE.matchBody(expected, actual, bodyContext).mismatches.empty

    where:

    expected = new Response(200, [:], OptionalBody.body([1, 2, 3, 4] as byte[]))
    actual = new Response(200, [:], OptionalBody.body([1, 2, 3, 4] as byte[]))
  }

  def 'Body Matching - compares the bytes of the body with text'() {
    expect:
    Matching.INSTANCE.matchBody(expected, actual, bodyContext).mismatches.empty

    where:

    expected = new Response(200, [:], OptionalBody.body('hello'.bytes))
    actual = new Response(200, [:], OptionalBody.body('hello'.bytes))
  }

  def 'Body Matching - compares the body with any defined matcher'() {
    given:
    def matchingRulesImpl = new MatchingRulesImpl()
    matchingRulesImpl.addCategory('body').addRule('$', new ContentTypeMatcher('image/jpeg'))
    def expected = new Response(200, ['Content-Type': ['image/jpeg']], OptionalBody.body('hello'.bytes),
      matchingRulesImpl)
    def actual = new Response(200, [:], OptionalBody.body(MatchingSpec.getResourceAsStream('/RAT.JPG').bytes))

    when:
    def result = Matching.INSTANCE.matchBody(expected, actual, bodyContext)

    then:
    result.mismatches.empty
  }

  def 'Body Matching - only use a matcher that can handle the body type'() {
    given:
    def matchingRulesImpl = new MatchingRulesImpl()
    matchingRulesImpl.addCategory('body').addRule('$', TypeMatcher.INSTANCE)
    def expected = new Response(200, ['Content-Type': ['image/jpeg']], OptionalBody.body('hello'.bytes),
      matchingRulesImpl)
    def actual = new Response(200, [:], OptionalBody.body(MatchingSpec.getResourceAsStream('/RAT.JPG').bytes))

    when:
    def result = Matching.INSTANCE.matchBody(expected, actual, bodyContext).mismatches

    then:
    !result.empty
    result[0].mismatch.endsWith('is not equal to the expected body [image/jpeg, 5 bytes, starting with 68656c6c6f]')
  }

  def 'Body Matching - ignores well known body matchers if there is a content type matcher'() {
    given:
    def example = '<?xml version="1.0" encoding="utf-8"?><example>foo</example>'
    def example2 = '<?xml version="1.0" encoding="utf-8"?><someOther>foo</someOther>'
    def matchingRulesImpl = new MatchingRulesImpl()
    matchingRulesImpl.addCategory('body').addRule('$', new ContentTypeMatcher('application/xml'))
    def expected = new Response(200, ['Content-Type': ['application/xml']], OptionalBody.body(example.bytes),
      matchingRulesImpl)
    def actual = new Response(200, [:], OptionalBody.body(example2.bytes))

    when:
    def result = Matching.INSTANCE.matchBody(expected, actual, bodyContext)

    then:
    result.mismatches.empty
  }

  @Issue('#401')
  def 'Body Matching - eachKeyMappedToAnArrayLike does not work on "nested" property'() {
    given:
    bodyContext.matchers
      .addRule('$.date', new DateMatcher("yyyyMMdd'T'HHmmss"))
      .addRule('$.system', new RegexMatcher('.+'))
      .addRule('$.data', ValuesMatcher.INSTANCE)
      .addRule('$.data.*[*].id', TypeMatcher.INSTANCE)

    def body =
      '{\n' +
      '  "date": "20000131T140000",\n' +
      '  "system": "systemname",\n' +
      '  "data": {\n' +
      '    "subsystem_name": [\n' +
      '      {\n' +
      '        "id": "1234567"\n' +
      '      }\n' +
      '    ]\n' +
      '  }\n' +
      '}'
    def actualBody = '{\n' +
    '  "date": "19880101T120101",\n' +
    '  "system_name": "s1",\n' +
    '  "data": {\n' +
    '    "sub": [\n' +
    '      {\n' +
    '        "hop":"san"\n' +
    '      }\n' +
    '    ]\n' +
    '  }\n' +
    '}'
    def expected = new Response(200, ['content-type': ['application/json']], OptionalBody.body(body.bytes))
    def actual = new Response(200, ['content-type': ['application/json']], OptionalBody.body(actualBody.bytes))

    when:
    def result = Matching.INSTANCE.matchBody(expected, actual, bodyContext).mismatches

    then:
    result.size() == 2
    result[0].mismatch == 'Actual map is missing the following keys: system'
    result[1].mismatch == 'Actual map is missing the following keys: id'
  }

  def 'each value matcher applying a regex to a list of strings'() {
    given:
    def eachValueMatcher = new EachValueMatcher(new MatchingRuleDefinition('00000000000000000000000000000000',
      new RegexMatcher('[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}|\\*'), null, ''))
    bodyContext.matchers
      .addRule('$', eachValueMatcher)
    def callback = { List<String> p, String a, String b, MatchingContext c ->
      [new BodyItemMatchResult(constructPath(p), domatch(c, p, a, b, BodyMismatchFactory.INSTANCE))]
    }

    when:
    def result = Matchers.INSTANCE.compareLists(
      ['$'],
      eachValueMatcher,
      ['*'],
      ['*', '*'],
      bodyContext,
      { -> '' },
      false,
      callback
    )
    def result2 = Matchers.INSTANCE.compareLists(
      ['$'],
      eachValueMatcher,
      ['*'],
      ['*', 'x'],
      bodyContext,
      { -> '' },
      false,
      callback
    )

    then:
    result == [new BodyItemMatchResult('$[0]', []), new BodyItemMatchResult('$[1]', [])]
    result2 == [
      new BodyItemMatchResult('$[0]', []),
      new BodyItemMatchResult('$[1]', [new BodyMismatch('*', 'x',
        "Expected 'x' to match '[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}|\\*'",
        '$[1]', null)])
    ]
  }
}
