package com.example.backend.entity;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
	name = "courses",
	uniqueConstraints = @UniqueConstraint(name = "uk_course_code", columnNames = "course_code")
)
public class Course {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "course_code", nullable = false, length = 30)
	private String courseCode;

	@Column(nullable = false, length = 150)
	private String name;

	@Column(nullable = false)
	private int credits;

	@Column(nullable = false)
	private int capacity;

	@Column(nullable = false, length = 200)
	private String schedule;

	@Column(nullable = false, length = 100)
	private String specialization;

	@ManyToMany(fetch = FetchType.LAZY)
	@JoinTable(
		name = "course_prerequisites",
		joinColumns = @JoinColumn(name = "course_id"),
		inverseJoinColumns = @JoinColumn(name = "prerequisite_course_id"),
		uniqueConstraints = @UniqueConstraint(
			name = "uk_course_prerequisite",
			columnNames = { "course_id", "prerequisite_course_id" }
		)
	)
	private Set<Course> prerequisites = new HashSet<>();

	protected Course() {
	}

	public Course(
		String courseCode,
		String name,
		int credits,
		int capacity,
		String schedule,
		String specialization
	) {
		this.courseCode = courseCode;
		this.name = name;
		this.credits = credits;
		this.capacity = capacity;
		this.schedule = schedule;
		this.specialization = specialization;
	}

	public Long getId() {
		return id;
	}

	public String getCourseCode() {
		return courseCode;
	}

	public String getName() {
		return name;
	}

	public int getCredits() {
		return credits;
	}

	public int getCapacity() {
		return capacity;
	}

	public String getSchedule() {
		return schedule;
	}

	public String getSpecialization() {
		return specialization;
	}

	public Set<Course> getPrerequisites() {
		return prerequisites;
	}

	public void update(
		String courseCode,
		String name,
		int credits,
		int capacity,
		String schedule,
		String specialization,
		Set<Course> prerequisites
	) {
		this.courseCode = courseCode;
		this.name = name;
		this.credits = credits;
		this.capacity = capacity;
		this.schedule = schedule;
		this.specialization = specialization;
		this.prerequisites = prerequisites;
	}
}
