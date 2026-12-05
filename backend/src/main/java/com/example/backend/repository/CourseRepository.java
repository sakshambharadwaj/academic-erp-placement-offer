package com.example.backend.repository;

import java.util.List;

import com.example.backend.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, Long> {

	List<Course> findAllByOrderByCourseCodeAsc();

	List<Course> findAllByPrerequisites_Id(Long prerequisiteId);

	boolean existsByCourseCodeIgnoreCaseAndIdNot(String courseCode, Long id);
}
