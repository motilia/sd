package com.sd.laborator.shared.service

import com.sd.laborator.shared.model.Student

class InMemoryStudentRepository : StudentService {
    private val students = listOf(
        Student(1, "Ana Popescu", "ana.popescu"),
        Student(2, "Mihai Ionescu", "mihai.ionescu"),
        Student(3, "Maria Georgescu", "maria.georgescu"),
        Student(4, "Andrei Stan", "andrei.stan")
    )

    override fun getAllStudents(): List<Student> = students

    override fun getStudentById(id: Int): Student? = students.find { it.id == id }
}
