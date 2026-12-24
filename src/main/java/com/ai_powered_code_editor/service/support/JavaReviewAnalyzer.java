package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.enums.*;
import com.ai_powered_code_editor.service.AnalysisJobService.*;
import com.github.javaparser.*;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
import org.springframework.stereotype.Component;

import java.math.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Component
public class JavaReviewAnalyzer {
    private static final String VERSION = "java-ast-v1";
    public record Result(boolean parsed, MetricResult metric, List<FindingResult> findings,
                         int callableLines, boolean truncated) {}

    static FindingResult finding(UUID id, FindingSource source, String rule,
            FindingCategory category, Severity severity, Integer line, String issue,
            String explanation, String suggestion) {
        String key = id + "|" + source + "|" + rule + "|" + line + "|" + issue;
        try {
            String fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(key.getBytes(StandardCharsets.UTF_8)));
            return new FindingResult(id, source, source == FindingSource.AI ? "Spring AI" : "JavaParser",
                source == FindingSource.AI ? "review-v1" : VERSION, rule, category, severity,
                issue, explanation, suggestion, line, fingerprint);
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    public Result analyze(UUID id, String code) {
        int lines = Math.toIntExact(code.lines().count());
        var parser = new JavaParser(new ParserConfiguration()
            .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17));
        var result = parser.parse(code);
        if (!result.isSuccessful() || result.getResult().isEmpty()) {
            return new Result(false, new MetricResult(id, lines, null, null, null, null, null, VERSION),
                List.of(finding(id, FindingSource.STATIC,"JAVA_PARSE",FindingCategory.BUG,Severity.HIGH,
                    null,"Java source could not be parsed","The source is not a complete valid Java 17 compilation unit.",
                    "Correct syntax or provide a complete Java 17 source file.")),0,false);
        }
        var unit = result.getResult().orElseThrow();
        int classes = unit.findAll(TypeDeclaration.class).size();
        var calls = unit.findAll(CallableDeclaration.class);
        int callLines = 0, complexity = calls.size();
        var found = new LinkedHashMap<String, FindingResult>();
        for (var call : calls) {
            int length = call.getRange().map(r -> r.end.line-r.begin.line+1).orElse(0);
            callLines += length;
            if(length > 50) add(found,id,call,"LONG_METHOD",FindingCategory.CODE_SMELL,Severity.MEDIUM,
                "Long method or constructor","More than 50 source lines can make a callable harder to maintain.",
                "Extract coherent operations into smaller methods.");
        }
        complexity += unit.findAll(IfStmt.class).size() + unit.findAll(ForStmt.class).size()
            + unit.findAll(ForEachStmt.class).size() + unit.findAll(WhileStmt.class).size()
            + unit.findAll(DoStmt.class).size() + unit.findAll(CatchClause.class).size()
            + unit.findAll(ConditionalExpr.class).size()
            + (int)unit.findAll(SwitchEntry.class).stream().filter(e -> !e.getLabels().isEmpty()).count()
            + (int)unit.findAll(BinaryExpr.class).stream().filter(e -> e.getOperator()==BinaryExpr.Operator.AND
                || e.getOperator()==BinaryExpr.Operator.OR).count();
        for (var c : unit.findAll(CatchClause.class))
            if(c.getBody().getStatements().isEmpty()) add(found,id,c,"EMPTY_CATCH",FindingCategory.BUG,Severity.MEDIUM,
                "Empty catch block","An exception may be silently discarded.","Handle it explicitly or document a deliberate ignore.");
        for (var c : unit.findAll(MethodCallExpr.class))
            if(c.getScope().map(Node::toString).filter(s -> s.equals("System.out") || s.equals("System.err")).isPresent())
                add(found,id,c,"CONSOLE_LOG",FindingCategory.BEST_PRACTICE,Severity.LOW,
                    "Direct console output","Console output is not structured application logging.",
                    "Use an appropriately configured logger in application code.");
        for(var e:unit.findAll(BinaryExpr.class))
            if ((e.getOperator()==BinaryExpr.Operator.EQUALS || e.getOperator()==BinaryExpr.Operator.NOT_EQUALS)
                    && (e.getLeft().isStringLiteralExpr() || e.getRight().isStringLiteralExpr()))
                add(found,id,e,"STRING_EQUALITY",FindingCategory.BUG,Severity.MEDIUM,
                    "String comparison uses reference equality","Reference equality may differ from text equality.",
                    "Use Objects.equals or String.equals with suitable null handling.");
        return new Result(true,new MetricResult(id,lines,classes,calls.size(),complexity,null,
            average(callLines,calls.size()),VERSION),found.values().stream().limit(100).toList(),callLines,found.size()>100);
    }
    private static void add(Map<String,FindingResult> map,UUID id,Node n,String rule,
            FindingCategory cat,Severity sev,String issue,String explanation,String suggestion) {
        var f = finding(id,FindingSource.STATIC,rule,cat,sev,n.getBegin().map(p -> p.line).orElse(null),
            issue,explanation,suggestion);
        map.putIfAbsent(f.fingerprint(),f);
    }
    static BigDecimal average(int total,int count) {
        return count==0 ? null : BigDecimal.valueOf(total).divide(BigDecimal.valueOf(count),2,RoundingMode.HALF_UP);
    }
    static BigDecimal score(Collection<FindingResult> list) {
        long penalty = list.stream().mapToLong(f -> switch(f.severity()) {
            case CRITICAL -> 25; case HIGH -> 12; case MEDIUM -> 5; case LOW -> 2; case INFO -> 0;
        }).sum();
        return BigDecimal.valueOf(Math.max(0,100-penalty));
    }
}
