package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.dto.BugReportRequest;
import com.neuroforge.nexus.api.dto.BugReportResponse;
import com.neuroforge.nexus.api.dto.BugReportStatusRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bug-reports")
public class BugReportController {
    private final BugReportService bugs;
    public BugReportController(BugReportService bugs) { this.bugs = bugs; }

    @GetMapping
    public List<BugReportResponse> list(@RequestParam UUID projectId) { return bugs.list(projectId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BugReportResponse create(@Valid @RequestBody BugReportRequest request) { return bugs.create(request); }

    @PatchMapping("/{bugId}/status")
    public BugReportResponse changeStatus(@PathVariable UUID bugId, @Valid @RequestBody BugReportStatusRequest request) {
        return bugs.changeStatus(bugId, request.status());
    }
}
