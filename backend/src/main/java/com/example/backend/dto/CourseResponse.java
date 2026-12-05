package com.example.backend.dto;

import java.util.List;

import com.example.backend.entity.Course;
public record CourseResponse(
	Long id,
	String courseCode,
	String name,
	int credits,
	int capacity,
	String schedule,
	String specialization,
	List<PrerequisiteResponse> prerequisites
) {

	public static CourseResponse from(Course course) {
		List<PrerequisiteResponse> prerequisites = course.getPrerequisites().stream()
			.map(prerequisite -> new PrerequisiteResponse(
				prerequisite.getId(),
				prerequisite.getCourseCode(),
				prerequisite.getName()
			))
			.sorted((first, second) -> first.courseCode().compareToIgnoreCase(second.courseCode()))
			.toList();

		return new CourseResponse(
			course.getId(),
			course.getCourseCode(),
			course.getName(),
			course.getCredits(),
			course.getCapacity(),
			course.getSchedule(),
			course.getSpecialization(),
			prerequisites
		);
	}

	public record PrerequisiteResponse(Long id, String courseCode, String name) {
	}
}
