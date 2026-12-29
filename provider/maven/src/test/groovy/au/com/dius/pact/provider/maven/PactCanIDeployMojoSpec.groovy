package au.com.dius.pact.provider.maven

import au.com.dius.pact.core.pactbroker.CanIDeployResult
import au.com.dius.pact.core.pactbroker.IgnoreSelector
import au.com.dius.pact.core.pactbroker.Latest
import au.com.dius.pact.core.pactbroker.PactBrokerClient
import au.com.dius.pact.core.pactbroker.To
import org.apache.maven.plugin.MojoExecutionException
import spock.lang.Issue
import spock.lang.Specification
import spock.lang.Unroll

class PactCanIDeployMojoSpec extends Specification {

  private PactCanIDeployMojo mojo

  def setup() {
    mojo = new PactCanIDeployMojo()
    mojo.pactBrokerUrl = 'http://broker:1234'
    mojo.pacticipant = 'test'
    mojo.pacticipantVersion = '1234'
  }

  def 'throws an exception if pactBrokerUrl is not provided'() {
    given:
    mojo.pactBrokerUrl = null

    when:
    mojo.execute()

    then:
    def ex = thrown(MojoExecutionException)
    ex.message == 'pactBrokerUrl is required'
  }

  def 'throws an exception if pacticipant is not provided'() {
    given:
    mojo.pacticipant = null

    when:
    mojo.execute()

    then:
    def ex = thrown(MojoExecutionException)
    ex.message == 'The can-i-deploy task requires -Dpacticipant=...'
  }

  def 'throws an exception if pacticipantVersion and latest is not provided'() {
    given:
    mojo.pacticipantVersion = null

    when:
    mojo.execute()

    then:
    def ex = thrown(MojoExecutionException)
    ex.message == 'The can-i-deploy task requires -DpacticipantVersion=..., -Dlatest=true or -Dlatest=<TAG>'
  }

  @Unroll
  def 'throws an exception if pacticipantVersion is not provided and latest is "#latest"'() {
    given:
    mojo.pacticipantVersion = null
    mojo.latest = latest
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    0 * mojo.brokerClient.canIDeploy(*_)
    def ex = thrown(MojoExecutionException)
    ex.message == 'The can-i-deploy task requires -DpacticipantVersion=..., -Dlatest=true or -Dlatest=<TAG>'

    where:
    latest << ['false', '']
  }

  @Unroll
  def 'throws an exception if pacticipantVersion is provided together with latest=#latest'() {
    given:
    mojo.latest = latest
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    0 * mojo.brokerClient.canIDeploy(*_)
    def ex = thrown(MojoExecutionException)
    ex.message == 'The can-i-deploy task does not accept -DpacticipantVersion=... together with -Dlatest=true or ' +
      '-Dlatest=<TAG>'

    where:
    latest << ['true', 'prod']
  }

  @Unroll
  def 'pacticipantVersion can be provided if latest is "#latest"'() {
    given:
    mojo.latest = latest
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '1234', new Latest.UseLatest(false), new To('', ''), _) >>
      new CanIDeployResult(true, '', '', null, null)

    where:
    latest << ['false', '']
  }

  def 'pacticipantVersion can be missing if latest is provided'() {
    given:
    mojo.pacticipantVersion = null
    mojo.latest = 'true'
    mojo.brokerClient = Mock(PactBrokerClient) {
      canIDeploy(_, _, _, _, _) >> new CanIDeployResult(true, '', '', null, null)
    }

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
  }

  @Issue('#1512')
  def 'pacticipantVersion can be missing if latest is a tag'() {
    given:
    mojo.pacticipantVersion = null
    mojo.latest = 'prod'
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '', new Latest.UseLatestTag('prod'), new To('', ''), _) >>
      new CanIDeployResult(true, '', '', null, null)
  }

  def 'calls the pact broker client'() {
    given:
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '1234', _, _, _) >>
      new CanIDeployResult(true, '', '', null, null)
  }

  def 'passes optional parameters to the pact broker client'() {
    given:
    mojo.pacticipantVersion = null
    mojo.latest = 'true'
    mojo.toTag = 'prod'
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '',
      new Latest.UseLatest(true), new To('prod', ''), _) >> new CanIDeployResult(true, '', '', null, null)
  }

  def 'passes toEnvironment parameter to the pact broker client'() {
    given:
    mojo.pacticipantVersion = null
    mojo.latest = 'true'
    mojo.toEnvironment = 'prod'
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '',
      new Latest.UseLatest(true), new To('', 'prod'), _) >> new CanIDeployResult(true, '', '', null, null)
  }

  def 'passes toMainBranch parameter to the pact broker client'() {
    given:
    mojo.pacticipantVersion = null
    mojo.latest = 'true'
    mojo.toMainBranch = true
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '',
            new Latest.UseLatest(true), new To('', '', true), _) >> new CanIDeployResult(true, '', '', null, null)
  }

  def 'passes ignore parameters to the pact broker client'() {
    given:
    IgnoreSelector[] selectors = [new IgnoreSelector('bob')] as IgnoreSelector[]
    mojo.pacticipantVersion = null
    mojo.latest = 'true'
    mojo.ignore = selectors
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '',
      new Latest.UseLatest(true), new To('', ''), selectors) >> new CanIDeployResult(true, '', '', null, null)
  }

  def 'prints verification results url when pact broker client returns one'() {
    given:
    IgnoreSelector[] selectors = [new IgnoreSelector('bob')] as IgnoreSelector[]
    mojo.pacticipantVersion = null
    mojo.latest = 'true'
    mojo.ignore = selectors
    mojo.brokerClient = Mock(PactBrokerClient)
    def to = new To('', '')

    when:
    mojo.execute()

    then:
    notThrown(MojoExecutionException)
    1 * mojo.brokerClient.canIDeploy('test', '',
      new Latest.UseLatest(true), to, selectors) >> new CanIDeployResult(true, '', '', null, 'verificationResultUrl')
  }

  def 'throws an exception if the pact broker client says no'() {
    given:
    mojo.brokerClient = Mock(PactBrokerClient)

    when:
    mojo.execute()

    then:
    1 * mojo.brokerClient.canIDeploy('test', '1234', _, _, _) >>
      new CanIDeployResult(false, 'Bad version', 'Bad version', null, null)
    def ex = thrown(MojoExecutionException)
    ex.message == 'Can you deploy? Computer says no ¯\\_(ツ)_/¯ Bad version'
  }
}
