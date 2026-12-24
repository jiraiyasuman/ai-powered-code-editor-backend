package com.ai_powered_code_editor.service.support;
import com.ai_powered_code_editor.enums.*;
import com.ai_powered_code_editor.service.AnalysisJobService.*;
import java.util.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

public class MultiLanguageSmokeTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] a)throws Exception {
        var ext=new ExternalLanguageAnalyzer(a[0],a[1],a[2]);
        var factory=new LanguageAnalyzerFactory(new JavaReviewAnalyzer(),ext);
        var dir=Files.createTempDirectory("multilang-smoke");
        try {
            var storage=new PrivateStorage(dir.toString());
            var generator=new DocumentationGenerator(storage,ext);
            var files=new ArrayList<SourceInput>();
            var codes=Map.of("Example.java","class Example { void f() { System.out.println(1); } }",
                "example.py","import os\ndef f(x=[]):\n    if x:\n        print(x)\n    return x\n",
                "example.js","import fs from 'node:fs'; function f(x){ if(x == 1) console.log(x); }");
            for(var entry:codes.entrySet()) {
                UUID id=UUID.randomUUID();String key=UUID.randomUUID().toString();
                Files.writeString(dir.resolve(key),entry.getValue());
                var source=new SourceInput(id,entry.getKey(),key);
                var result=factory.analyze(id,entry.getKey(),entry.getValue());
                check(result.parsed(),entry.getKey()+" parse");
                check(result.metric().functionCount()==1,entry.getKey()+" function metric");
                check(!result.findings().isEmpty(),entry.getKey()+" findings");
                var claim=new Claim(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),JobType.REVIEW,Instant.now().plusSeconds(120),Map.of("aiEnabled",false),List.of(source));
                var worker=new ReviewAnalysisWorker(null,storage,factory,null,null,false);
                var review=worker.analyze(claim,new AtomicBoolean());
                check(review.status()==ReviewStatus.COMPLETED&&review.findings().size()>0,entry.getKey()+" review workflow");
                var docs=generator.generate(new Claim(claim.jobId(),claim.reviewId(),claim.token(),JobType.DOCUMENTATION,claim.leaseUntil(),
                    Map.of("docTypes",List.of("FUNCTION","CLASS","MODULE","README")),List.of(source)));
                check(docs.size()==4&&docs.get(DocumentationType.FUNCTION).contains(entry.getKey()),entry.getKey()+" documentation");
                check(docs.get(DocumentationType.FUNCTION).contains("f("),entry.getKey()+" function documentation");
                files.add(source);
                System.out.println("PASS "+entry.getKey()+" parsed, metrics, findings, review and docs");
            }
            check(!factory.analyze(UUID.randomUUID(),"bad.py","def f(").parsed(),"Python syntax rejection");
            check(!factory.analyze(UUID.randomUUID(),"bad.js","const = ;").parsed(),"JS syntax rejection");
            check(factory.analyze(UUID.randomUUID(),"main.cjs","const f = () => 1;").parsed(),"CJS");
            check(factory.analyze(UUID.randomUUID(),"main.mjs","export const f = () => 1;").parsed(),"ESM");
            try{factory.analyze(UUID.randomUUID(),"evil.txt","hello");throw new AssertionError("unsupported");}catch(IllegalArgumentException expected){}
            System.out.println("PASS syntax rejection, JS module modes, unsupported file rejection");
        }finally{try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
