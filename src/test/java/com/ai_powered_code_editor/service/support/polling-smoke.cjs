'use strict';
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const path=require('node:path');
const timers=[];
let refreshes=0;
let jobs={content:[{id:'r',status:'COMPLETED'},{id:'d',status:'QUEUED'}]};
const state={epoch:1,demo:false,review:'test'};
const context=vm.createContext({
  document:{}, $:()=>({on(){}}), registerPage(){}, state,
  setTimeout:fn=>{timers.push(fn);return timers.length;},
  terminal:s=>['COMPLETED','PARTIAL','FAILED'].includes(s),
  id:x=>x, A:{request:async p=>p.endsWith('/status')?{status:'COMPLETED'}:jobs,errorMessage:String},
  window:{scrollY:80,scrollTo(){}},navigate:async()=>{refreshes++;state.epoch++;},toast(){},console
});
vm.runInContext(fs.readFileSync(path.join(__dirname,'../frontend/static/js/review-details.js'),'utf8'),context);
(async()=>{
  context.jobs=jobs;
  vm.runInContext("renderedReviewStatus='COMPLETED';renderedJobsSignature=jobSignature(jobs);renderedPending=true;startPolling(1,'test')",context);
  assert.equal(timers.length,1);
  await timers.shift()();
  assert.equal(refreshes,0);assert.equal(timers.length,1);
  jobs={content:[{id:'r',status:'COMPLETED'},{id:'d',status:'COMPLETED'}]};
  await timers.shift()();
  assert.equal(refreshes,1);assert.equal(timers.length,0);
  console.log('PASS: child job completion redraws an already completed review');
})().catch(e=>{console.error(e);process.exitCode=1;});
