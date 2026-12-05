package com.example.backend.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.dto.CourseRequest;
import com.example.backend.dto.CourseResponse;
import com.example.backend.service.CourseService;

@RestController
@RequestMapping("/api/courses")
public class CourseController {

	private final CourseService courseService;

	public CourseController(CourseService courseService) {
		this.courseService = courseService;
	}

	@GetMapping
	public List<CourseResponse> listCourses() {
		return courseService.listCourses();
	}

	@GetMapping("/{id}")
	public CourseResponse getCourse(@PathVariable Long id) {
		return courseService.getCourse(id);
	}

	@PutMapping("/{id}")
	public CourseResponse updateCourse(
		@PathVariable Long id,
		@Valid @RequestBody CourseRequest request
	) {
		return courseService.updateCourse(id, request);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteCourse(@PathVariable Long id) {
		courseService.deleteCourse(id);
		return ResponseEntity.noContent().build();
	}
}
