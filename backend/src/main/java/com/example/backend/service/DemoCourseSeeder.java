package com.example.backend.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.entity.Course;
import com.example.backend.repository.CourseRepository;

@Component
public class DemoCourseSeeder implements ApplicationRunner {

	private static final List<CourseDefinition> DEMO_COURSES = List.of(
		new CourseDefinition("CS101", "Introduction to Programming", 3, 60, "Mon/Wed 09:00", "Theory & Systems"),
		new CourseDefinition("MTH101", "Discrete Mathematics", 3, 60, "Tue/Thu 09:00", "Theory & Systems"),
		new CourseDefinition("MTH102", "Linear Algebra", 3, 60, "Mon/Wed 11:00", "Data Science"),
		new CourseDefinition("MTH103", "Probability and Statistics", 3, 50, "Tue/Thu 11:00", "Data Science", "MTH102"),
		new CourseDefinition("CS102", "Computer Organization", 3, 50, "Fri 09:00", "Theory & Systems", "CS101"),
		new CourseDefinition("CS201", "Data Structures", 4, 50, "Mon/Wed 13:00", "Theory & Systems", "CS101"),
		new CourseDefinition("CS202", "Algorithms", 4, 45, "Tue/Thu 13:00", "Theory & Systems", "CS201", "MTH101"),
		new CourseDefinition("CS203", "Database Systems", 3, 50, "Fri 11:00", "Theory & Systems", "CS101"),
		new CourseDefinition("CS204", "Operating Systems", 4, 40, "Mon/Wed 15:00", "Theory & Systems", "CS102", "CS201"),
		new CourseDefinition("CS205", "Computer Networks", 3, 45, "Tue/Thu 15:00", "Theory & Systems", "CS102"),
		new CourseDefinition("CS206", "Software Engineering", 3, 50, "Fri 13:00", "Theory & Systems", "CS201"),
		new CourseDefinition("DS101", "Python for Data Science", 3, 60, "Mon/Wed 09:30", "Data Science", "CS101"),
		new CourseDefinition("DS102", "Data Analysis and Visualization", 3, 50, "Tue/Thu 09:30", "Data Science", "DS101"),
		new CourseDefinition("DS201", "Machine Learning", 4, 40, "Mon/Wed 11:30", "Data Science", "MTH103", "DS101"),
		new CourseDefinition("DS202", "Data Mining", 3, 40, "Tue/Thu 11:30", "Data Science", "DS201", "CS203"),
		new CourseDefinition("DS203", "Big Data Systems", 3, 35, "Fri 09:30", "Data Science", "CS203", "CS205"),
		new CourseDefinition("AI101", "Introduction to Artificial Intelligence", 3, 45, "Mon/Wed 13:30", "Artificial Intelligence", "CS201", "MTH103"),
		new CourseDefinition("AI201", "Natural Language Processing", 3, 35, "Tue/Thu 13:30", "Artificial Intelligence", "AI101", "DS201"),
		new CourseDefinition("AI202", "Computer Vision", 3, 35, "Fri 11:30", "Artificial Intelligence", "AI101", "MTH102"),
		new CourseDefinition("AI203", "Deep Learning", 4, 30, "Mon/Wed 15:30", "Artificial Intelligence", "DS201"),
		new CourseDefinition("CYB101", "Cybersecurity Fundamentals", 3, 45, "Tue/Thu 15:30", "Cybersecurity", "CS205"),
		new CourseDefinition("CYB201", "Network Security", 3, 35, "Fri 13:30", "Cybersecurity", "CYB101", "CS205"),
		new CourseDefinition("CS301", "Distributed Systems", 4, 30, "Mon/Wed 17:00", "Theory & Systems", "CS204", "CS205"),
		new CourseDefinition("CS302", "Cloud Computing", 3, 35, "Tue/Thu 17:00", "Theory & Systems", "CS301", "DS203"),
		new CourseDefinition("DS301", "Data Engineering", 3, 35, "Fri 15:00", "Data Science", "CS203", "DS201")
	);

	private final CourseRepository courseRepository;

	public DemoCourseSeeder(CourseRepository courseRepository) {
		this.courseRepository = courseRepository;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		List<Course> existingCourses = courseRepository.findAll();
		if (existingCourses.size() >= DEMO_COURSES.size()) {
			return;
		}

		Map<String, Course> coursesByCode = new HashMap<>();
		existingCourses.forEach(course -> coursesByCode.put(course.getCourseCode(), course));

		List<Course> seededCourses = new ArrayList<>();
		for (CourseDefinition definition : DEMO_COURSES) {
			if (coursesByCode.containsKey(definition.courseCode())) {
				continue;
			}
			Course course = new Course(
				definition.courseCode(),
				definition.name(),
				definition.credits(),
				definition.capacity(),
				definition.schedule(),
				definition.specialization()
			);
			coursesByCode.put(definition.courseCode(), course);
			seededCourses.add(course);
		}

		courseRepository.saveAllAndFlush(seededCourses);
		for (CourseDefinition definition : DEMO_COURSES) {
			Course course = coursesByCode.get(definition.courseCode());
			if (!seededCourses.contains(course)) {
				continue;
			}
			for (String prerequisiteCode : definition.prerequisiteCodes()) {
				Course prerequisite = Objects.requireNonNull(
					coursesByCode.get(prerequisiteCode),
					() -> "Unknown demo prerequisite: " + prerequisiteCode
				);
				course.getPrerequisites().add(prerequisite);
			}
		}
		courseRepository.saveAll(seededCourses);
	}

	private record CourseDefinition(
		String courseCode,
		String name,
		int credits,
		int capacity,
		String schedule,
		String specialization,
		List<String> prerequisiteCodes
	) {
		private CourseDefinition(
			String courseCode,
			String name,
			int credits,
			int capacity,
			String schedule,
			String specialization,
			String... prerequisiteCodes
		) {
			this(courseCode, name, credits, capacity, schedule, specialization, List.of(prerequisiteCodes));
		}
	}
}
