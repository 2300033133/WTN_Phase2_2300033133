interface Printable { details(): string }
class Person { constructor(public name: string) {} }
class Student extends Person implements Printable {
  constructor(public id: number, name: string, public marks: number) { super(name) }
  details(): string { return `${this.id} ${this.name}: ${this.marks} (${this.marks >= 40 ? 'Pass' : 'Fail'})` }
}
const students: Student[] = [new Student(101, 'Rahul', 85), new Student(102, 'Ravi', 30)]
for (const s of students) console.log(s.details())

function average(list: Student[]): number {
  if (list.length === 0) return 0
  let total = 0
  for (const s of list) total += s.marks
  return total / list.length
}
console.log('Average:', average(students))
