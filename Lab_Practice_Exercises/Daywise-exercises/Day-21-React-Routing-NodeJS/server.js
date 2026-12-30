import http from 'node:http'
import { students } from './src/data.js'
http.createServer((req, res) => {
  const found = req.url === '/students'
  res.writeHead(found ? 200 : 404, { 'Content-Type': 'application/json' })
  res.end(JSON.stringify(found ? students : { error: 'Not found' }))
}).listen(3000, () => console.log('http://localhost:3000/students'))
