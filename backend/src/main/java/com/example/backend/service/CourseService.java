package com.example.backend.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.dto.CourseRequest;
import com.example.backend.dto.CourseResponse;
import com.example.backend.entity.Course;
import com.example.backend.exception.CourseConflictException;
import com.example.backend.exception.CourseNotFoundException;
import com.example.backend.repository.CourseRepository;

@Service
public class CourseService {

	private final CourseRepository courseRepository;

	public CourseService(CourseRepository courseRepository) {
		this.courseRepository = courseRepository;
	}

	@Transactional(readOnly = true)
	public List<CourseResponse> listCourses() {
		return courseRepository.findAllByOrderByCourseCodeAsc().stream()
			.map(CourseResponse::from)
			.toList();
	}

	@Transactional(readOnly = true)
	public CourseResponse getCourse(Long id) {
		return CourseResponse.from(findCourse(id));
	}

	@Transactional
	public CourseResponse updateCourse(Long id, CourseRequest request) {
		Course course = findCourse(id);
		if (courseRepository.existsByCourseCodeIgnoreCaseAndIdNot(request.courseCode().trim(), id)) {
			throw new CourseConflictException("A course with that course code already exists.");
		}

		Set<Long> prerequisiteIds = new HashSet<>(request.prerequisiteIds());
		if (prerequisiteIds.size() != request.prerequisiteIds().size()) {
			throw new CourseConflictException("Prerequisite course IDs must be unique.");
		}

		List<Course> prerequisites = courseRepository.findAllById(prerequisiteIds);
		if (prerequisites.size() != prerequisiteIds.size()) {
			throw new CourseConflictException("One or more prerequisite courses do not exist.");
		}
		for (Course prerequisite : prerequisites) {
			if (prerequisite.getId().equals(id)
				|| hasPrerequisite(prerequisite, id, new HashSet<>())) {
				throw new CourseConflictException("Course prerequisites cannot contain a cycle.");
			}
		}

		course.update(
			request.courseCode().trim(),
			request.name().trim(),
			request.credits(),
			request.capacity(),
			request.schedule().trim(),
			request.specialization().trim(),
			new HashSet<>(prerequisites)
		);
		return CourseResponse.from(courseRepository.save(course));
	}

	@Transactional
	public void deleteCourse(Long id) {
		Course course = findCourse(id);
		List<Course> dependents = courseRepository.findAllByPrerequisites_Id(id);
		dependents.forEach(dependent -> dependent.getPrerequisites().remove(course));
		courseRepository.saveAll(dependents);
		courseRepository.delete(course);
	}

	private Course findCourse(Long id) {
		return courseRepository.findById(id)
			.orElseThrow(() -> new CourseNotFoundException(id));
	}

	private boolean hasPrerequisite(Course course, Long targetId, Set<Long> visited) {
		if (!visited.add(course.getId())) {
			return false;
		}
		for (Course prerequisite : course.getPrerequisites()) {
			if (prerequisite.getId().equals(targetId)
				|| hasPrerequisite(prerequisite, targetId, visited)) {
				return true;
			}
		}
		return false;
	}
}
