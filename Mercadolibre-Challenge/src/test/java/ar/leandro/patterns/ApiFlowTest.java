package ar.leandro.patterns;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiFlowTest {
    @Autowired private TestRestTemplate http;

    @Test
    void retryThroughHttpCountsOnceAndUnknownFieldsAreRejected() {
        var rows = List.of("AAAA", "CCCC", "TCTG", "GTAC");
        var request = Map.of("dna", rows);
        var unknownField = Map.of("dna", List.of("A"), "typo", true);
        assertEquals(HttpStatus.BAD_REQUEST,
                http.postForEntity("/mutant", unknownField, Void.class).getStatusCode());

        for (int attempt = 0; attempt < 2; attempt++) {
            var response = http.postForEntity("/mutant", request, Void.class);
            assertEquals(HttpStatus.OK, response.getStatusCode());
        }

        var stats = http.getForObject("/stats", JsonNode.class);
        assertEquals(1, stats.required("count_mutant_dna").intValue());
        assertEquals(0, stats.required("count_human_dna").intValue());
        assertEquals(0.0, stats.required("ratio").doubleValue());
    }
}
