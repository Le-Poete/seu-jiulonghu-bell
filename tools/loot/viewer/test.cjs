const {chromium}=(()=>{
 try{return require("playwright")}
 catch{return require(process.env.APPDATA+'/npm/node_modules/@playwright/cli/node_modules/playwright-core')}
})()
const {pathToFileURL}=require("node:url")
const assert=require("node:assert/strict")
;(async()=>{
 const browser=await chromium.launch({headless:true,timeout:55000,executablePath:process.env.BROWSER_PATH})
 try{
 const p=await browser.newPage({viewport:{width:1320,height:840}})
 await p.context().setOffline(true)
 const errors=[];p.on('pageerror',e=>errors.push(e.message));
 const file=pathToFileURL(__dirname+'/九龙湖_藏品展台_2.2.html').href
 await p.goto(file)
 await p.waitForFunction(()=>ready && document.getElementById("scene").buffer!=null,{},{timeout:10000});
 await p.screenshot({path:'start.png'})
 const widths=[320,390,768,1320];
 for(const w of widths){
  await p.setViewportSize({width:w,height:w===320?600:840})
  await p.waitForTimeout(50);
  const sizes=await p.evaluate(()=>[window.innerWidth, document.documentElement.scrollWidth,document.documentElement.scrollHeight])
  console.log('layout',sizes);assert.equal(sizes[0],sizes[1])
  if(w===390)await p.screenshot({path:'compact.png'})
 }
 await p.emulateMedia({reducedMotion:"reduce"})
 for(const key of ["dispatch","strongbox","suitcase","instrument","locker13"]){
  await p.click('[data-model='+key+']')
  const frames=[]
  for(const stage of [0,1,2,3]){
   await p.click('[data-stage="'+stage+'"]')
   await p.waitForFunction(()=>!dirty&&!scheduled)
   frames.push(await p.evaluate(()=>{
    const data=document.getElementById('scene').buffer.img.data
    let area=0;for(let j=3;j<data.length;j+=4)if(data[j])area++;
    return area
   }))
   if(stage===3||stage===0)await p.screenshot({path:key+stage+'.png'})
  }
  console.log(key,frames);assert.equal(new Set(frames).size,4);assert.ok(Math.min(...frames)>20000)
 }
 await p.click("#toggle");await p.click('#plus');assert.equal(await p.innerText('#zoom'),'125%')
 const yawBefore=await p.evaluate(()=>yaw)
 await p.mouse.move(550,360);await p.mouse.down();await p.mouse.move(810,430,{steps:8});await p.mouse.up()
 assert.ok(Math.abs(await p.evaluate(()=>yaw)-yawBefore)>1)
 await p.click('#spin');await p.waitForTimeout(120);assert.equal(await p.getAttribute('#spin','aria-pressed'),'true')
 await p.click('#reset');assert.equal(await p.innerText('#zoom'),'100%')
 await p.click('#next');assert.equal(await p.innerText('#name'),'机要文件箱')
 await p.emulateMedia({reducedMotion:'no-preference'})
 await p.click('#toggle');await p.waitForTimeout(900)
 assert.equal(await p.evaluate(()=>angle),84)
 assert.deepEqual(errors,[]); console.log("PASS")
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
