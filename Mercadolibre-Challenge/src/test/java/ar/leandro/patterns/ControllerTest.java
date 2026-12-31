package ar.leandro.patterns;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ControllerTest {
    private static MockMvc api(PatternStore store) {
        return MockMvcBuilders.standaloneSetup(new PatternController(new ClassificationService(store))).build();
    }

    @Test void distinguishBadRequestsHumansAndMutants() throws Exception {
        var api = api(new MemoryStore());
        for (String body : new String[]{"{", "{}", "{\"dna\":null}", "{\"dna\":[null]}", "{\"dna\":[\"123\",\"456\"]}"}) {
            api.perform(post("/mutant").contentType("application/json").content(body)).andExpect(status().isBadRequest());
        }
        api.perform(get("/stats")).andExpect(jsonPath("$.count_human_dna").value(0));
        api.perform(post("/mutant").contentType("application/json")
            .content("{\"dna\":[\"AAAA\",\"CGTC\",\"TCTG\",\"GTAC\"]}")).andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++) {
            api.perform(post("/mutant").contentType("application/json")
                .content("{\"dna\":[\"AAAA\",\"CCCC\",\"TCTG\",\"GTAC\"]}")).andExpect(status().isOk());
        }
        api.perform(get("/stats")).andExpect(status().isOk())
            .andExpect(jsonPath("$.count_human_dna").value(1))
            .andExpect(jsonPath("$.count_mutant_dna").value(1))
            .andExpect(jsonPath("$.ratio").value(1.0));
        api.perform(get("/mutant")).andExpect(status().isMethodNotAllowed());
    }

    @Test void storageFailureIsNotAClassification() throws Exception {
        var api = api(new PatternStore() {
            public void recordOnce(MatrixClassifier.Result result) { throw new Unavailable(null); }
            public Counts counts() { throw new Unavailable(null); }
        });
        api.perform(post("/mutant").contentType("application/json")
            .content("{\"dna\":[\"A\"]}")).andExpect(status().isServiceUnavailable());
        api.perform(get("/stats")).andExpect(status().isServiceUnavailable());
    }
}
