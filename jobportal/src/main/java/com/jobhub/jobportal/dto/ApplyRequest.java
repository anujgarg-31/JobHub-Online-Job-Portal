package com.jobhub.jobportal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;

/**
 * Only jobId is used. A "userId" sent by older clients is ignored on purpose:
 * the applicant is always the user identified by the session token.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ApplyRequest(
        @NotNull(message = "jobId is required.")
        Integer jobId
) {
}
