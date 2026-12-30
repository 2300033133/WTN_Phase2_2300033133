import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
export interface Student { studentId: number; studentName: string; department: string; email: string; marks: number; }
@Injectable({ providedIn: 'root' })
export class StudentService {
  private http = inject(HttpClient);
  private url = '/api/students';
  getStudents() { return this.http.get<Student[]>(this.url); }
  getStudentById(id: number) { return this.http.get<Student>(`${this.url}/${id}`); }
  addStudent(s: Student) { return this.http.post<Student>(this.url, s); }
  updateStudent(s: Student) { return this.http.put<Student>(`${this.url}/${s.studentId}`, s); }
  deleteStudent(id: number) { return this.http.delete(`${this.url}/${id}`, { responseType: 'text' }); }
}
