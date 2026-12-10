package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.dto.TestExecutionRequest;
import com.neuroforge.nexus.api.dto.TestExecutionResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/test-executions")
public class TestExecutionController {
    private final TestExecutionService executions;
    public TestExecutionController(TestExecutionService executions) { this.executions = executions; }

    @GetMapping
    public List<TestExecutionResponse> list(@RequestParam UUID testCaseId) { return executions.list(testCaseId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TestExecutionResponse create(@Valid @RequestBody TestExecutionRequest request) { return executions.create(request); }
}
