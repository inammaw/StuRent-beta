import http from 'node:http';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
const root = fileURLToPath(new URL('./public/', import.meta.url));
const files = {'/':'index.html','/index.html':'index.html','/style.css':'style.css'};
http.createServer((req,res)=>{
  const name=files[req.url.split('?')[0]];
  if(!name){res.writeHead(404);return res.end('Not found');}
  try {res.writeHead(200,{'Content-Type':name.endsWith('.css')?'text/css':'text/html','Cache-Control':'no-store'});res.end(readFileSync(root+name));}
  catch {res.writeHead(500);res.end('Preview unavailable');}
}).listen(3000,'0.0.0.0');
