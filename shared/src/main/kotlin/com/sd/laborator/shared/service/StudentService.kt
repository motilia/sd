package com.sd.laborator.shared.service

import com.sd.laborator.shared.model.Student

interface StudentService {
    fun getAllStudents(): List<Student>
    fun getStudentById(id: Int): Student?
}
