package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.enums.*;
import com.ai_powered_code_editor.service.AnalysisJobService.*;
import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Component
public class ExternalLanguageAnalyzer {
    private final Path tools;
    private final String python,node;
    private final ObjectMapper mapper=new ObjectMapper();

    public ExternalLanguageAnalyzer(@Value("${app.analysis.tools-directory:./analyzer-tools}") String tools,
           @Value("${app.analysis.python-command:python}") String python,
           @Value("${app.analysis.node-command:node}") String node) {
        this.tools=Path.of(tools).toAbsolutePath().normalize();this.python=python;this.node=node;
    }
    public record Result(JavaReviewAnalyzer.Result analysis,List<String> functions,List<String> classes,List<String> imports) {}

    public Result analyze(UUID id,String name,String code,ProgrammingLanguage language) {
        if(language==ProgrammingLanguage.JAVA)throw new IllegalArgumentException("External parser is not Java");
        Path dir=null;Process child=null;
        try {
            byte[] bytes=code.getBytes(StandardCharsets.UTF_8);
            if(bytes.length>1048576)throw new IllegalArgumentException("Source exceeds limit");
            dir=Files.createTempDirectory("code-review-parser-");
            Path in=dir.resolve("input.txt"),out=dir.resolve("result.json");
            Files.write(in,bytes);
            List<String> command;
            if(language==ProgrammingLanguage.PYTHON)
                command=List.of(python,"-I","-B",tools.resolve("python_analyzer.py").toString());
            else {
                String lower=name.toLowerCase(Locale.ROOT);
                String mode=lower.endsWith(".mjs")?"mjs":lower.endsWith(".cjs")?"cjs":"js";
                command=List.of(node,"--max-old-space-size=128",tools.resolve("javascript_analyzer.cjs").toString(),mode);
            }
            var builder=new ProcessBuilder(command).directory(tools.toFile()).redirectInput(in.toFile())
                .redirectOutput(out.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
            // Preserve only runtime-related environment; never send application credentials.
            var env=builder.environment();
            env.keySet().removeIf(k -> !Set.of("PATH","SYSTEMROOT","WINDIR","TEMP","TMP","PATHEXT","LANG","LC_ALL").contains(k.toUpperCase(Locale.ROOT)));
            child=builder.start();
            if(!child.waitFor(15,TimeUnit.SECONDS))throw new IllegalStateException("Parser timed out");
            if(child.exitValue()!=0||!Files.exists(out)||Files.size(out)>1048576)throw new IllegalStateException("Parser unavailable or failed");
            JsonNode data=mapper.readTree(Files.readAllBytes(out));
            if(data==null||!data.path("parsed").isBoolean()||!data.path("truncated").isBoolean())throw new IllegalStateException("Invalid parser response");
            boolean ok=data.path("parsed").asBoolean(),truncated=data.path("truncated").asBoolean();
            int lines=Math.toIntExact(code.lines().count());
            int count=number(data,"functions"),callableLines=number(data,"callableLines");
            String version=language==ProgrammingLanguage.PYTHON?"python-ast-v1":"javascript-ast-v1";
            String tool=language==ProgrammingLanguage.PYTHON?"Python AST":"Acorn";
            Map<String,FindingResult> findings=new LinkedHashMap<>();
            JsonNode list=data.path("findings");
            if(!list.isArray()||list.size()>100)throw new IllegalStateException("Invalid parser findings");
            for(JsonNode f:list) {
                String rule=f.path("rule").asText();
                int line=number(f,"line");
                if(line<1||line>Math.max(1,lines))line=Math.max(1,Math.min(line,lines));
                var details=rule(rule);
                var base=JavaReviewAnalyzer.finding(id,FindingSource.STATIC,language.name()+"_"+rule,
                    details.category,details.severity,line,details.title,details.explanation,details.suggestion);
                var finding=new FindingResult(id,base.source(),tool,version,base.ruleId(),base.category(),base.severity(),
                    base.issue(),base.explanation(),base.suggestion(),base.lineNumber(),base.fingerprint());
                findings.putIfAbsent(finding.fingerprint(),finding);
            }
            var metric=new MetricResult(id,lines,ok?number(data,"classes"):null,ok?count:null,
                ok?number(data,"complexity"):null,null,ok?JavaReviewAnalyzer.average(callableLines,count):null,version);
            var analysis=new JavaReviewAnalyzer.Result(ok,metric,List.copyOf(findings.values()),callableLines,truncated);
            return new Result(analysis,strings(data,"functionsDoc"),strings(data,"classesDoc"),strings(data,"imports"));
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();throw new IllegalStateException("Parser interrupted");
        } catch(java.io.IOException e) {throw new IllegalStateException("Configured parser failed; check runtime and tools directory");}
        finally {
            if(child!=null&&child.isAlive()) {
                child.destroyForcibly();
                try{child.waitFor(2,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
            }
            if(dir!=null)try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
            catch(java.io.IOException ignored){}
        }
    }
    private static int number(JsonNode data,String key) {
        JsonNode n=data.path(key);if(!n.isIntegralNumber()||!n.canConvertToInt()||n.intValue()<0)throw new IllegalStateException("Invalid metric");
        return n.intValue();
    }
    private static List<String> strings(JsonNode data,String key) {
        JsonNode a=data.path(key);if(!a.isArray()||a.size()>150)throw new IllegalStateException("Invalid declarations");
        var out=new ArrayList<String>();for(var x:a){if(!x.isTextual()||x.asText().length()>1000)throw new IllegalStateException("Invalid declaration");out.add(x.asText());}return List.copyOf(out);
    }
    private record Rule(FindingCategory category,Severity severity,String title,String explanation,String suggestion){}
    private static Rule rule(String code) {
        return switch(code) {
            case "SYNTAX" -> new Rule(FindingCategory.BUG,Severity.HIGH,"Source syntax could not be parsed","The configured parser rejected the source.","Correct syntax or use the supported language version.");
            case "LONG_FUNCTION" -> new Rule(FindingCategory.CODE_SMELL,Severity.MEDIUM,"Long function","More than 50 source lines can reduce readability.","Extract coherent operations into smaller functions.");
            case "CONSOLE_LOG" -> new Rule(FindingCategory.BEST_PRACTICE,Severity.LOW,"Direct console output","Direct output may not be suitable for structured application logging.","Use an appropriate logger where applicable.");
            case "DYNAMIC_EVAL" -> new Rule(FindingCategory.SECURITY,Severity.HIGH,"Dynamic code evaluation","Evaluating dynamically constructed code may expose an injection risk.","Avoid dynamic evaluation; use explicit operations and validate input.");
            case "MUTABLE_DEFAULT" -> new Rule(FindingCategory.BUG,Severity.MEDIUM,"Mutable default parameter","Mutable default values can be shared across calls.","Use None and initialize the value inside the function.");
            case "BARE_EXCEPT" -> new Rule(FindingCategory.BUG,Severity.MEDIUM,"Bare except clause","It can catch exceptions more broadly than intended.","Catch specific exception types.");
            case "LOOSE_EQUALITY" -> new Rule(FindingCategory.BUG,Severity.MEDIUM,"Loose equality comparison","Implicit type coercion may produce surprising results.","Prefer strict equality unless coercion is intentional.");
            case "VAR_DECLARATION" -> new Rule(FindingCategory.CODE_SMELL,Severity.LOW,"Function-scoped var declaration","Function scope can make bindings less predictable.","Prefer let or const when block scope is intended.");
            case "EMPTY_CATCH" -> new Rule(FindingCategory.BUG,Severity.MEDIUM,"Empty catch block","An exception may be silently discarded.","Handle or explicitly document the ignored exception.");
            default -> throw new IllegalStateException("Unknown parser rule");
        };
    }
}
