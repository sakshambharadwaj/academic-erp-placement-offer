package com.example.backend.exception;

public class CourseNotFoundException extends RuntimeException {

	public CourseNotFoundException(Long id) {
		super("Course with ID " + id + " was not found.");
	}
}
