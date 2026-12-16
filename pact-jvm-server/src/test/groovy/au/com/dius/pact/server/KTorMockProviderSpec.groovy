package au.com.dius.pact.server

import au.com.dius.pact.consumer.ConsumerPactBuilder
import au.com.dius.pact.consumer.dsl.PactDslJsonBody
import au.com.dius.pact.consumer.model.MockProviderConfig
import spock.lang.Specification
import spock.lang.Unroll

import java.util.zip.DeflaterOutputStream
import java.util.zip.GZIPOutputStream

class KTorMockProviderSpec extends Specification {

  @Unroll
  def 'decompresses request bodies with a content encoding of #encoding'() {
    given:
    def pact = ConsumerPactBuilder.consumer('CompressedBodyConsumer')
      .hasPactWith('CompressedBodyProvider')
      .uponReceiving('a request with a compressed body')
        .path('/values')
        .method('POST')
        .body(new PactDslJsonBody().integerType('id', 100))
      .willRespondWith()
        .status(200)
      .toPact()
    def port = new ServerSocket(0).withCloseable { it.localPort }
    def provider = new KTorMockProvider(new MockProviderConfig('127.0.0.1', port))
    provider.start(pact)

    when:
    def connection = new URL("http://127.0.0.1:$port/values").openConnection() as HttpURLConnection
    connection.requestMethod = 'POST'
    connection.doOutput = true
    connection.setRequestProperty('Content-Type', 'application/json; charset=UTF-8')
    connection.setRequestProperty('Content-Encoding', encoding)
    compressor.newInstance(connection.outputStream).withCloseable { it.write('{"id": 1}'.bytes) }

    then:
    connection.responseCode == 200
    provider.session.remainingResults().allMatched()

    cleanup:
    provider.stop()

    where:

    encoding  | compressor
    'gzip'    | GZIPOutputStream
    'deflate' | DeflaterOutputStream
  }
}
