import {S3Client} from '@aws-sdk/client-s3'
import assert from 'node:assert/strict'
import sharp from 'sharp'
Object.assign(process.env,{B2_ENDPOINT:'https://s3.eu-central-003.backblazeb2.com',B2_REGION:'eu-central-003',B2_BUCKET:'fixture',B2_KEY_ID:'mock',B2_APPLICATION_KEY:'mock',PORT:'3066',HOST:'127.0.0.1',ORIGIN:'http://127.0.0.1:3066'})
const raw=global.fetch
let stored,row
S3Client.prototype.send=async cmd=>{stored=cmd.input;return {}}
global.fetch=async (input,opts)=>{
 const request=new Request(input,opts)
 const path=new URL(request.url).pathname
 if(path==='/auth/v1/user')return Response.json({id:'student'})
 if(path==='/rest/v1/profiles')return Response.json([{college_id:'college'}])
 if(path.startsWith('/storage/v1/object/campus-documents/student/'))return Response.json({Key:path})
 if(path==='/rest/v1/messages'){row=await request.json();return new Response(null,{status:201})}
 if(path==='/rest/v1/posts'){row=await request.json();return new Response(null,{status:201})}
 throw Error(path)
}
await import('../server.mjs')
const payload=new FormData()
for(const [k,v] of Object.entries({kind:'Market',title:'Books',body:'Study',tag:'Math',place:'Library'}))payload.set(k,v)
const image=await sharp({create:{width:3000,height:1500,channels:3,background:'orange'}}).png().toBuffer()
payload.set('image',new Blob([image]),'image.png')
const publish=()=>raw(process.env.ORIGIN+'/api/post',{method:'POST',headers:{Authorization:'Bearer test',Origin:process.env.ORIGIN},body:payload})
const r=await publish()
console.log(r.status,await r.text())
assert.equal(r.status,200)
assert.equal(row.image_path,stored.Key)
assert.equal(stored.ContentType,'image/webp')
assert.equal((await sharp(stored.Body).metadata()).width,1440)
payload.set('image',new Blob(['text']),'image.png')
assert.equal((await publish()).status,400)
console.log('PASS: Hono, resize, WebP, storage object reference and file validation with simulated external services')
const doc = new FormData()
doc.set('body','Class notes')
doc.set('peer','classmate')
const send=()=>raw(process.env.ORIGIN+'/api/message',{method:'POST',headers:{Authorization:'Bearer test',Origin:process.env.ORIGIN},body:doc})
doc.set('image',new Blob(['invalid'],{type:'application/pdf'}),'notes.pdf')
assert.equal((await send()).status,400)
doc.set('image',new Blob(['%PDF-1.4\n%%EOF'],{type:'application/pdf'}),'notes.pdf')
assert.equal((await send()).status,200)
assert.match(row.attachment,/^student\/[a-f0-9-]+\.pdf$/)
console.log('PASS: PDF upload and invalid signature handling with simulated storage')
process.exit()
