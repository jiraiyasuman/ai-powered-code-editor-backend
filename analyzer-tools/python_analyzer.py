"""Parse source only; no importing, compiling to bytecode, evaluation, or execution."""
import ast
import json
import sys

MAX_ITEMS = 150
def analyze(code):
    metrics = dict(parsed=True, classes=0, functions=0, complexity=0, callableLines=0,
                   functionsDoc=[], classesDoc=[], imports=[], findings=[], truncated=False)
    def add(key, value, limit=MAX_ITEMS):
        if len(metrics[key]) < limit:
            metrics[key].append(value)
        else:
            metrics['truncated'] = True
    def finding(rule, node):
        add('findings', {'rule': rule, 'line': node.lineno}, 100)
    try:
        tree = ast.parse(code, feature_version=(3, 10))
    except SyntaxError as exc:
        metrics['parsed'] = False
        add('findings', {'rule':'SYNTAX', 'line': max(1, exc.lineno or 1)})
        return metrics
    for n in ast.walk(tree):
        if isinstance(n, (ast.FunctionDef, ast.AsyncFunctionDef, ast.Lambda)):
            metrics['functions'] += 1
            metrics['complexity'] += 1
            length = max(1, getattr(n, 'end_lineno', n.lineno)-n.lineno+1)
            metrics['callableLines'] += length
            args = n.args
            names = [a.arg for a in (*args.posonlyargs, *args.args)]
            if args.vararg: names.append('*'+args.vararg.arg)
            names.extend(a.arg for a in args.kwonlyargs)
            if args.kwarg: names.append('**'+args.kwarg.arg)
            add('functionsDoc', (getattr(n, 'name', '<lambda>')+'('+', '.join(names)+') — line '+str(n.lineno))[:500])
            if length > 50: finding('LONG_FUNCTION', n)
            if any(isinstance(a,(ast.List,ast.Dict,ast.Set)) for a in [*args.defaults,*args.kw_defaults]):
                finding('MUTABLE_DEFAULT',n)
        if isinstance(n, ast.ClassDef):
            metrics['classes'] += 1
            add('classesDoc', (n.name+' — line '+str(n.lineno))[:500])
        if isinstance(n, (ast.If,ast.IfExp,ast.For,ast.AsyncFor,ast.While,ast.ExceptHandler)):
            metrics['complexity'] += 1
        if isinstance(n,ast.BoolOp): metrics['complexity'] += len(n.values)-1
        if isinstance(n,ast.comprehension): metrics['complexity'] += 1+len(n.ifs)
        if isinstance(n, ast.Match): metrics['complexity'] += max(0,len(n.cases)-1)
        if isinstance(n,ast.ExceptHandler) and n.type is None: finding('BARE_EXCEPT',n)
        if isinstance(n,ast.Call) and isinstance(n.func,ast.Name):
            if n.func.id in ('eval','exec'): finding('DYNAMIC_EVAL',n)
            if n.func.id=='print': finding('CONSOLE_LOG',n)
        if isinstance(n,ast.Import):
            for name in n.names: add('imports',name.name[:500])
        if isinstance(n,ast.ImportFrom): add('imports',('.'*n.level+(n.module or ''))[:500])
    return metrics

if __name__ == '__main__':
    if sys.platform.startswith('linux'):
        import resource
        resource.setrlimit(resource.RLIMIT_AS, (512*1024*1024,512*1024*1024))
        resource.setrlimit(resource.RLIMIT_CPU, (10,10))
    raw=sys.stdin.buffer.read(1048577)
    if len(raw)>1048576: sys.exit(2)
    try: print(json.dumps(analyze(raw.decode('utf-8-sig')),ensure_ascii=True))
    except (ValueError,RecursionError,MemoryError): sys.exit(3)
