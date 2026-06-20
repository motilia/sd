package com.sd.laborator.shared.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class StudentServiceTest {

    private val studentService: StudentService = InMemoryStudentRepository()

    @Test
    fun `returneaza toti studentii demo`() {
        val students = studentService.getAllStudents()

        assertEquals(4, students.size)
        assertEquals("Ana Popescu", students[0].name)
        assertEquals("andrei.stan", students[3].username)
    }

    @Test
    fun `gaseste student dupa id`() {
        val student = studentService.getStudentById(2)

        assertNotNull(student)
        assertEquals("Mihai Ionescu", student?.name)
    }
}
