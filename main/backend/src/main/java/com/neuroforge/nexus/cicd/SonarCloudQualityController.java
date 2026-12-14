package com.neuroforge.nexus.cicd;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/quality/sonar")
public class SonarCloudQualityController {
    private final SonarCloudQualityService quality;

    public SonarCloudQualityController(SonarCloudQualityService quality) {
        this.quality = quality;
    }

    @GetMapping
    public List<SonarCloudQualityService.SonarQualityProjectResponse> getVisibleProjectMetrics() {
        return quality.visibleProjectMetrics();
    }
}
