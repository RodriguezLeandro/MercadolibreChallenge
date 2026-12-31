package ar.leandro.patterns;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
final class PatternController {
    private static final Logger log = LoggerFactory.getLogger(PatternController.class);
    private final ClassificationService service;

    PatternController(ClassificationService service) { this.service = service; }

    record Request(String[] dna) {}
    record Stats(long count_mutant_dna, long count_human_dna, double ratio) {}

    @PostMapping("/mutant")
    ResponseEntity<Void> classify(@RequestBody Request request) {
        return ResponseEntity.status(service.classify(request.dna()) ? 200 : 403).build();
    }

    @GetMapping("/stats")
    Stats stats() {
        var counts = service.counts();
        return new Stats(counts.mutants(), counts.humans(), counts.ratio());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalid(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(PatternStore.Unavailable.class)
    ProblemDetail unavailable(PatternStore.Unavailable e) {
        log.error("Store operation failed", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
            "No se pudo confirmar la operación. Reintentá la misma solicitud.");
    }
}
