package com.example.backend.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.entity.Course;
import com.example.backend.repository.CourseRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CourseControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CourseRepository courseRepository;

	@BeforeEach
	void clearCourses() {
		courseRepository.deleteAll();
		courseRepository.flush();
	}

	@Test
	@WithMockUser(roles = "USER")
	void normalUserCanReadCoursesButCannotUpdateOrDeleteThem() throws Exception {
		Course course = courseRepository.saveAndFlush(course(
			"CS101", "Foundations", 3, 40, "Mon 09:00", "Systems"
		));

		mockMvc.perform(get("/api/courses"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].courseCode").value("CS101"));
		mockMvc.perform(get("/api/courses/{id}", course.getId()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.courseCode").value("CS101"));

		mockMvc.perform(put("/api/courses/{id}", course.getId())
				.with(csrf())
				.contentType("application/json")
				.content("""
					{
					  "courseCode": "CS102",
					  "name": "Changed Name",
					  "credits": 3,
					  "capacity": 40,
					  "schedule": "Mon 09:00",
					  "specialization": "Systems",
					  "prerequisiteIds": []
					}
					"""))
			.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/courses/{id}", course.getId()).with(csrf()))
			.andExpect(status().isForbidden());
	}

	@Test
	void csrfTokenCanBeFetchedBeforeCourseMutations() throws Exception {
		mockMvc.perform(get("/api/csrf"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
			.andExpect(jsonPath("$.token").isNotEmpty());
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void updateChangesCourseAndItsPrerequisites() throws Exception {
		Course prerequisite = courseRepository.saveAndFlush(course(
			"CS101", "Foundations", 3, 40, "Mon 09:00", "Systems"
		));
		Course target = courseRepository.saveAndFlush(course(
			"CS201", "Old Name", 3, 30, "Tue 10:00", "Systems"
		));

		mockMvc.perform(put("/api/courses/{id}", target.getId())
				.with(csrf())
				.contentType("application/json")
				.content("""
					{
					  "courseCode": "CS202",
					  "name": "Updated Name",
					  "credits": 4,
					  "capacity": 35,
					  "schedule": "Wed 11:00",
					  "specialization": "Data Science",
					  "prerequisiteIds": [%d]
					}
					""".formatted(prerequisite.getId())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.courseCode").value("CS202"))
			.andExpect(jsonPath("$.prerequisites", hasSize(1)))
			.andExpect(jsonPath("$.prerequisites[0].courseCode").value("CS101"));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void deletingPrerequisiteRemovesLinksButKeepsDependentCourses() throws Exception {
		Course prerequisite = courseRepository.saveAndFlush(course(
			"CS101", "Foundations", 3, 40, "Mon 09:00", "Systems"
		));
		Course dependent = courseRepository.saveAndFlush(course(
			"CS201", "Advanced Systems", 3, 30, "Tue 10:00", "Systems"
		));
		dependent.getPrerequisites().add(prerequisite);
		courseRepository.saveAndFlush(dependent);

		mockMvc.perform(delete("/api/courses/{id}", prerequisite.getId()).with(csrf()))
			.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/courses"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].id").value(dependent.getId()))
			.andExpect(jsonPath("$[0].prerequisites", hasSize(0)));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void invalidCourseUpdatesReturnValidationErrors() throws Exception {
		Course target = courseRepository.saveAndFlush(course(
			"CS201", "Advanced Systems", 3, 30, "Tue 10:00", "Systems"
		));

		mockMvc.perform(put("/api/courses/{id}", target.getId())
				.with(csrf())
				.contentType("application/json")
				.content("""
					{
					  "courseCode": "",
					  "name": " ",
					  "credits": 0,
					  "capacity": 30,
					  "schedule": "Tue 10:00",
					  "specialization": "Systems",
					  "prerequisiteIds": []
					}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void updateRejectsPrerequisiteCycles() throws Exception {
		Course first = courseRepository.saveAndFlush(course(
			"CS101", "Foundations", 3, 40, "Mon 09:00", "Systems"
		));
		Course second = courseRepository.saveAndFlush(course(
			"CS201", "Advanced Systems", 3, 30, "Tue 10:00", "Systems"
		));
		first.getPrerequisites().add(second);
		courseRepository.saveAndFlush(first);

		mockMvc.perform(put("/api/courses/{id}", second.getId())
				.with(csrf())
				.contentType("application/json")
				.content("""
					{
					  "courseCode": "CS201",
					  "name": "Advanced Systems",
					  "credits": 3,
					  "capacity": 30,
					  "schedule": "Tue 10:00",
					  "specialization": "Systems",
					  "prerequisiteIds": [%d]
					}
					""".formatted(first.getId())))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("COURSE_CONFLICT"));
	}

	private Course course(
		String code,
		String name,
		int credits,
		int capacity,
		String schedule,
		String specialization
	) {
		return new Course(code, name, credits, capacity, schedule, specialization);
	}
}
