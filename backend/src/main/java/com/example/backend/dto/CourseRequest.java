package com.example.backend.dto;

import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CourseRequest(
	@NotBlank @Size(max = 30) String courseCode,
	@NotBlank @Size(max = 150) String name,
	@Min(1) int credits,
	@Min(1) int capacity,
	@NotBlank @Size(max = 200) String schedule,
	@NotBlank @Size(max = 100) String specialization,
	@NotNull List<@NotNull @Min(1) Long> prerequisiteIds
) {
}
