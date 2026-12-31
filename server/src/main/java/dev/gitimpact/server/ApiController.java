package dev.gitimpact.server;

import dev.gitimpact.core.ImpactReport;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {
    private static final int MAX_PAGE_SIZE = 200;
    private final SnapshotService snapshots;

    public ApiController(SnapshotService snapshots) {
        this.snapshots = snapshots;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/repositories")
    public List<String> repositories() throws IOException {
        return snapshots.repositories();
    }

    @GetMapping("/snapshot")
    public Map<String, Object> snapshot() {
        return snapshots.snapshot();
    }

    @GetMapping("/files")
    public List<ApiModels.FileRow> files(@RequestParam(name = "q", defaultValue = "") String q) {
        return snapshots.files(q);
    }

    @GetMapping("/commits")
    public List<ApiModels.CommitRow> commits(@RequestParam(name = "offset", defaultValue = "0") int offset,
                                              @RequestParam(name = "limit", defaultValue = "50") int limit) {
        if (offset < 0) throw new IllegalArgumentException("Offset cannot be negative.");
        if (limit < 1 || limit > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Limit must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return snapshots.commits(offset, limit);
    }

    @PostMapping("/import")
    public ApiModels.ImportResponse importRepo(@RequestBody ApiModels.ImportRequest request) throws IOException {
        if (request == null) throw new IllegalArgumentException("Request body is required.");
        return snapshots.importRepository(request);
    }

    @PostMapping("/impact")
    public ImpactReport impact(@RequestBody ApiModels.ImpactRequest request) {
        if (request == null) throw new IllegalArgumentException("Request body is required.");
        return snapshots.impact(request.paths());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> badInput(IllegalArgumentException e) {
        if (e instanceof InvalidPathException) {
            return Map.of("error", "Enter a valid repository directory.");
        }
        return Map.of("error", e.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> malformed() {
        return Map.of("error", "Check the supplied fields and try again.");
    }

    @ExceptionHandler(IOException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    Map<String, String> unreadable() {
        return Map.of("error", "Cannot read the repository or revision. Check the Git checkout.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    Map<String, String> snapshotRejected() {
        return Map.of("error", "Could not save the import. Your previous snapshot is unchanged.");
    }
}
