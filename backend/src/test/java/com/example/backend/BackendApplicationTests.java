package com.example.backend;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.backend.dto.CourseResponse;
import com.example.backend.service.CourseService;

@SpringBootTest
class BackendApplicationTests {

	@Autowired
	private CourseService courseService;

	@Test
	void contextLoads() {
	}

	@Test
	void seedsDemoCoursesWhenCatalogHasFewerThanTwentyFive() {
		List<CourseResponse> courses = courseService.listCourses();
		assertTrue(courses.size() >= 25);
		assertTrue(courses.stream().anyMatch(course -> !course.prerequisites().isEmpty()));
	}
}
