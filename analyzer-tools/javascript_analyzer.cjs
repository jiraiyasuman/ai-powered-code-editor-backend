'use strict';
// Acorn builds an AST. No eval, require/import of submitted source, or execution.
const fs=require('node:fs'), acorn=require('acorn');
const raw=fs.readFileSync(0);
if(raw.length>1048576)process.exit(2);
const code=raw.toString('utf8').replace(/^\uFEFF/,'');
const mode=process.argv[2];
const result={parsed:true,classes:0,functions:0,complexity:0,callableLines:0,functionsDoc:[],classesDoc:[],imports:[],findings:[],truncated:false};
function add(key,value,max=150){if(result[key].length<max)result[key].push(value);else result.truncated=true;}
function finding(rule,n){add('findings',{rule,line:n.loc.start.line},100);}
let root;
try{
  const parse=sourceType=>acorn.parse(code,{ecmaVersion:2024,sourceType,locations:true,allowHashBang:true});
  if(mode==='mjs')root=parse('module');
  else if(mode==='cjs')root=parse('script');
  else {try{root=parse('module');}catch(e){if(!(e instanceof SyntaxError))throw e;root=parse('script');}}
}catch(e){if(!(e instanceof SyntaxError))process.exit(3);result.parsed=false;add('findings',{rule:'SYNTAX',line:e.loc?.line||1});console.log(JSON.stringify(result));process.exit(0);}
const funcs=new Set(['FunctionDeclaration','FunctionExpression','ArrowFunctionExpression']);
const branches=new Set(['IfStatement','ConditionalExpression','ForStatement','ForInStatement','ForOfStatement','WhileStatement','DoWhileStatement','CatchClause']);
function param(p){if(p.type==='Identifier')return p.name;if(p.type==='RestElement')return '...'+param(p.argument);if(p.type==='AssignmentPattern')return param(p.left)+' = [default]';return '[pattern]';}
function label(n){return n?.type==='Identifier'?n.name:'<anonymous>';}
const stack=[[root,null]];
while(stack.length){
  const [n,parent]=stack.pop();
  if(funcs.has(n.type)){
    result.functions++;result.complexity++;
    const len=n.loc.end.line-n.loc.start.line+1;result.callableLines+=len;
    const name=n.id?.name||(parent?.type==='VariableDeclarator'?label(parent.id):parent?.type==='MethodDefinition'?label(parent.key):'<anonymous>');
    add('functionsDoc',(name+'('+n.params.map(param).join(', ')+') — line '+n.loc.start.line).slice(0,500));
    if(len>50)finding('LONG_FUNCTION',n);
  }
  if(n.type==='ClassDeclaration'||n.type==='ClassExpression'){result.classes++;add('classesDoc',(label(n.id)+' — line '+n.loc.start.line).slice(0,500));}
  if(branches.has(n.type)||n.type==='LogicalExpression'||(n.type==='SwitchCase'&&n.test))result.complexity++;
  if(n.type==='BinaryExpression'&&['==','!='].includes(n.operator))finding('LOOSE_EQUALITY',n);
  if(n.type==='VariableDeclaration'&&n.kind==='var')finding('VAR_DECLARATION',n);
  if(n.type==='CatchClause'&&!n.body.body.length)finding('EMPTY_CATCH',n);
  if(n.type==='CallExpression'){
    if(n.callee.type==='Identifier'&&n.callee.name==='eval')finding('DYNAMIC_EVAL',n);
    if(n.callee.type==='MemberExpression'&&n.callee.object.type==='Identifier'&&n.callee.object.name==='console')finding('CONSOLE_LOG',n);
    if(n.callee.type==='Identifier'&&n.callee.name==='require'&&n.arguments[0]?.type==='Literal'&&typeof n.arguments[0].value==='string')add('imports',n.arguments[0].value.slice(0,500));
  }
  if(['ImportDeclaration','ExportNamedDeclaration','ExportAllDeclaration'].includes(n.type)&&typeof n.source?.value==='string')add('imports',n.source.value.slice(0,500));
  for(const value of Object.values(n)){
    if(Array.isArray(value)){for(let i=value.length-1;i>=0;i--)if(value[i]?.type)stack.push([value[i],n]);}
    else if(value&&typeof value==='object'&&value.type)stack.push([value,n]);
  }
}
console.log(JSON.stringify(result));
