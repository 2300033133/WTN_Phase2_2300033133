import { Component, EventEmitter, Input, Output, OnInit, OnChanges, OnDestroy, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink, RouterOutlet, Routes } from '@angular/router';
import { Subscription } from 'rxjs';
import { Student, StudentService } from './student.service';

@Component({ selector: 'student-card', imports: [CommonModule, RouterLink], template: `
  <div [ngClass]="{fail: student.marks < 40}" [ngStyle]="{border: '1px solid gray', padding: '8px', margin: '8px'}">
    <a [routerLink]="['/students', student.studentId]">{{ student.studentName | uppercase }}</a>
    {{ student.department | lowercase }}, {{ student.marks | number:'1.1-1' }}
    <button (click)="picked.emit(student)">Select</button>
    <button (click)="removed.emit(student.studentId)">Delete</button>
  </div>` })
export class StudentCard implements OnChanges {
  @Input({ required: true }) student!: Student;
  @Output() picked = new EventEmitter<Student>();
  @Output() removed = new EventEmitter<number>();
  ngOnChanges() { console.log('ngOnChanges', this.student); }
}

@Component({ imports: [StudentCard, FormsModule], template: `
  <input [(ngModel)]="department" placeholder="Filter by department">
  @if (loading()) { <p>Loading…</p> }
  @if (error()) { <p>{{ error() }}</p> }
  @for (s of students(); track s.studentId) {
    @if (!department || s.department.toLowerCase().includes(department.toLowerCase())) {
      <student-card [student]="s" (picked)="selected = s.studentName" (removed)="remove($event)" />
    }
  } @empty { <p>No students.</p> }
  <p>Selected: {{ selected }}</p>` })
export class StudentList implements OnInit, OnDestroy {
  private api = inject(StudentService);
  private route = inject(ActivatedRoute);
  students = signal<Student[]>([]); loading = signal(true); error = signal('');
  department = ''; selected = ''; private sub?: Subscription;
  ngOnInit() { this.load(); }
  load() {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.sub?.unsubscribe();
    this.sub = (id ? this.api.getStudentById(id) : this.api.getStudents()).subscribe({
      next: r => { this.students.set(([] as Student[]).concat(r)); this.loading.set(false); },
      error: () => { this.error.set('Could not load students.'); this.loading.set(false); } });
  }
  remove(id: number) { this.api.deleteStudent(id).subscribe({ next: () => this.load(), error: () => this.error.set('Delete failed.') }); }
  ngOnDestroy() { this.sub?.unsubscribe(); }
}

@Component({ imports: [ReactiveFormsModule], template: `
  <form [formGroup]="form" (ngSubmit)="save()">
    @for (f of fields; track f) {
      <p><input [formControlName]="f" [placeholder]="f" [type]="f === 'studentId' || f === 'marks' ? 'number' : 'text'">
      @if (form.get(f)?.touched && form.get(f)?.invalid) { <small>Check {{ f }}</small> }</p>
    }
    <button [disabled]="form.invalid">Register</button> {{ message() }}
  </form>` })
export class AddStudent {
  private api = inject(StudentService);
  form = inject(FormBuilder).nonNullable.group({
    studentId: [0, [Validators.required, Validators.min(1)]],
    studentName: ['', [Validators.required, Validators.minLength(3), Validators.pattern(/^[A-Za-z ]+$/)]],
    department: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    marks: [0, [Validators.min(0), Validators.max(100)]] });
  fields = Object.keys(this.form.controls);
  message = signal('');
  save() {
    this.api.addStudent(this.form.getRawValue()).subscribe({
      next: () => this.message.set('Saved'), error: () => this.message.set('Save failed') });
  }
}

@Component({ template: `<h2>Home</h2><p>Today: {{ today.toDateString() }}</p>` })
export class Home { today = new Date(); }

export const routes: Routes = [
  { path: '', redirectTo: 'home', pathMatch: 'full' },
  { path: 'home', component: Home },
  { path: 'students', component: StudentList },
  { path: 'students/:id', component: StudentList },
  { path: 'add-student', component: AddStudent } ];

@Component({ selector: 'app-root', imports: [RouterLink, RouterOutlet], template: `
  <header><h1>Student Management</h1>
    <a routerLink="/home">Home</a> | <a routerLink="/students">Students</a> | <a routerLink="/add-student">Add student</a></header>
  <router-outlet /><footer>Wipro TalentNext</footer>` })
export class App {}
