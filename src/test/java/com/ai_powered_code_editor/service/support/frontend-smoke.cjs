'use strict';
const fs=require('node:fs'), vm=require('node:vm'), path=require('node:path'),assert=require('node:assert/strict');
const context=vm.createContext({document:{},$:()=>({on(){}}),registerPage(){},console});
vm.runInContext(fs.readFileSync(path.join(__dirname,'../frontend/static/js/new-review.js'),'utf8'),context);
for(const [name,lang,ok] of [['Main.java','JAVA',true],['main.py','PYTHON',true],['main.js','JAVASCRIPT',true],
  ['main.mjs','JAVASCRIPT',true],['main.cjs','JAVASCRIPT',true],['main.py','JAVA',false],['../main.js','JAVASCRIPT',false],
  ['main.jsx','JAVASCRIPT',false],['main.ts','JAVASCRIPT',false],['main.js','PYTHON',false]]) {
  assert.equal(vm.runInContext('validFile('+JSON.stringify(name)+','+JSON.stringify(lang)+')',context),ok);
}
console.log('PASS frontend extension validation for all languages');
