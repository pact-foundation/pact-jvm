// Auto-generated — run './gradlew generateDoctests' to regenerate from README.md
// Source: README.md block block28
package au.com.dius.pact.consumer.doctest;

import au.com.dius.pact.consumer.dsl.DslPart;
import au.com.dius.pact.consumer.dsl.LambdaDsl;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class README_java_block28_Test {

    @Test
    void block() {
        // @DOCTEST-BEGIN README.md:java:block28
        DslPart body = LambdaDsl.newJsonBody(root -> {
            root.minArrayLike("users", 2, user -> {
                user.id();
                user.stringType("name");
            });
        }).build();
        // @DOCTEST-END

        assertEquals(2, body.getBody().get("users").size());
        assertEquals(Set.of("$.users", "$.users[*].id", "$.users[*].name"),
            body.getMatchers().getMatchingRules().keySet());
    }
}
