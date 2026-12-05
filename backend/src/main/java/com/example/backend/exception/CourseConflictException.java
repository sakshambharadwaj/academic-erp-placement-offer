package com.example.backend.exception;

public class CourseConflictException extends RuntimeException {

	public CourseConflictException(String message) {
		super(message);
	}
}
