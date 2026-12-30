import fs from 'node:fs'
import { students } from './src/data.js'          // module import
const buffer = Buffer.from('Student')              // raw bytes
console.log(buffer, buffer.toString())
fs.writeFileSync('students.json', JSON.stringify(students))   // file system
fs.createReadStream('students.json', 'utf8')       // stream: reads in chunks
  .on('data', chunk => console.log(chunk))
  .on('end', () => console.log('Done'))
// npm installs packages listed in package.json
