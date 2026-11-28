package com.jobhub.jobportal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record JobRequest(
        @NotBlank(message = "Job title is required.")
        @Size(max = 150, message = "Job title must be at most 150 characters.")
        String title,

        @NotBlank(message = "Company is required.")
        @Size(max = 150, message = "Company must be at most 150 characters.")
        String company,

        @NotBlank(message = "Location is required.")
        @Size(max = 150, message = "Location must be at most 150 characters.")
        String location,

        @NotBlank(message = "Description is required.")
        @Size(max = 2000, message = "Description must be at most 2000 characters.")
        String description,

        @NotNull(message = "Salary is required.")
        @Positive(message = "Salary must be greater than zero.")
        Double salary,

        @NotBlank(message = "Experience is required.")
        @Size(max = 100, message = "Experience must be at most 100 characters.")
        String experience
) {
}
