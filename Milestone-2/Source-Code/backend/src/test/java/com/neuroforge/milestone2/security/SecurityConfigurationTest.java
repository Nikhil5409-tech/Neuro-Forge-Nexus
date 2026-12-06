package com.neuroforge.milestone2.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuroforge.milestone2.common.ApiError;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SecurityConfigurationTest {
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void securityErrorsUseTheCommonApiErrorShape() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tasks");
        MockHttpServletResponse response = new MockHttpServletResponse();

        SecurityConfiguration.writeError(request, response, objectMapper, 403, "Forbidden.");

        ApiError body = objectMapper.readValue(response.getContentAsByteArray(), ApiError.class);
        assertEquals(403, response.getStatus());
        assertEquals(403, body.status());
        assertEquals("Forbidden", body.error());
        assertEquals("Forbidden.", body.message());
        assertEquals("/api/tasks", body.path());
        assertEquals(Map.of(), body.fieldErrors());
    }
}
