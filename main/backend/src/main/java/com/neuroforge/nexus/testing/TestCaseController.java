package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.dto.TestCaseRequest;
import com.neuroforge.nexus.api.dto.TestCaseResponse;
import com.neuroforge.nexus.api.dto.TestCaseTaskOption;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/test-cases")
public class TestCaseController {
    private final TestCaseService testCases;

    public TestCaseController(TestCaseService testCases) {
        this.testCases = testCases;
    }

    @GetMapping("/tasks")
    public List<TestCaseTaskOption> taskOptions(@RequestParam UUID projectId) {
        return testCases.taskOptions(projectId);
    }

    @GetMapping
    public List<TestCaseResponse> list(@RequestParam UUID projectId) {
        return testCases.list(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TestCaseResponse create(@Valid @RequestBody TestCaseRequest request) {
        return testCases.create(request);
    }

    @PutMapping("/{testCaseId}")
    public TestCaseResponse update(@PathVariable UUID testCaseId,
                                   @Valid @RequestBody TestCaseRequest request) {
        return testCases.update(testCaseId, request);
    }

    @DeleteMapping("/{testCaseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID testCaseId) {
        testCases.archive(testCaseId);
    }
}
