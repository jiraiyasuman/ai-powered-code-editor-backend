package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.enums.DocumentationType;
import com.ai_powered_code_editor.service.AnalysisJobService.Claim;
import com.github.javaparser.*;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.*;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Component
public class DocumentationGenerator {
    private static final int MAX_DOCUMENT=450_000;
    private final PrivateStorage storage;
    private final ExternalLanguageAnalyzer external;
    public DocumentationGenerator(PrivateStorage storage,ExternalLanguageAnalyzer external) { this.storage=storage;this.external=external; }

    public Map<DocumentationType,String> generate(Claim claim) {
        Object requested=claim.payload().get("docTypes");
        if(!(requested instanceof Collection<?> values)||values.isEmpty())
            throw new IllegalArgumentException("No documentation types");
        EnumSet<DocumentationType> types=EnumSet.noneOf(DocumentationType.class);
        for(Object value:values) types.add(DocumentationType.valueOf(String.valueOf(value)));
        if(claim.files().isEmpty()) throw new IllegalArgumentException("No source files");
        var sections=new EnumMap<DocumentationType,BoundedText>(DocumentationType.class);
        for(var type:types) {
            var out=new BoundedText();
            out.add("# "+switch(type) {
                case FUNCTION -> "Function and constructor reference";
                case CLASS -> "Class and type reference";
                case MODULE -> "Package and module reference";
                case README -> "Source overview (README)";
            });
            out.add("Review: "+claim.reviewId());
            out.add("Generated from parsed source syntax. No source was executed. Runtime behavior and business intent are not inferred.");
            sections.put(type,out);
        }
        var parser=new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17));
        int parsed=0;
        for(var file:claim.files()) {
            if(Thread.currentThread().isInterrupted()) throw new IllegalStateException("Interrupted");
            String source=new String(storage.read(file.storageKey()),StandardCharsets.UTF_8);
            var language=LanguageAnalyzerFactory.languageOf(file.fileName());
            if(language!=com.ai_powered_code_editor.enums.ProgrammingLanguage.JAVA) {
                var ext=external.analyze(file.id(),file.fileName(),source,language);
                if(!ext.analysis().parsed()) {
                    sections.values().forEach(b->b.add("\n## "+file.fileName()+"\nNot analyzed: invalid or unsupported "+language+" syntax."));
                    continue;
                }
                parsed++;
                for(var entry:sections.entrySet()) {
                    var out=entry.getValue();
                    out.add("\n## "+file.fileName()+" ("+language+")");
                    var entries=switch(entry.getKey()){
                        case FUNCTION -> ext.functions();
                        case CLASS -> ext.classes();
                        case MODULE -> ext.imports();
                        case README -> List.of("Classes: "+ext.analysis().metric().classCount(),
                            "Functions: "+ext.analysis().metric().functionCount(),
                            "Lines: "+ext.analysis().metric().totalLines(),"Imports: "+String.join(", ",ext.imports()));
                    };
                    if(entries.isEmpty())out.add("No matching declarations or imports found.");
                    else entries.forEach(v->out.add("- "+v));
                    if(ext.analysis().truncated())out.add("Some declarations or findings exceeded the parser output limit.");
                }
                continue;
            }
            var result=parser.parse(source);
            if(!result.isSuccessful()||result.getResult().isEmpty()) {
                sections.values().forEach(b->b.add("\n## "+file.fileName()+"\nNot analyzed: invalid or incomplete Java 17 source."));
                continue;
            }
            parsed++;
            CompilationUnit unit=result.getResult().orElseThrow();
            String pkg=unit.getPackageDeclaration().map(x->x.getNameAsString()).orElse("(default package)");
            var declared=unit.findAll(TypeDeclaration.class);
            for(var entry:sections.entrySet()) {
                var out=entry.getValue();
                out.add("\n## "+file.fileName()+"\nPackage: "+pkg);
                switch(entry.getKey()) {
                    case FUNCTION -> {
                        var calls=unit.findAll(CallableDeclaration.class);
                        if(calls.isEmpty()) out.add("No explicitly declared functions or constructors.");
                        for(CallableDeclaration<?> call:calls) {
                            String owner=call.findAncestor(TypeDeclaration.class).map(t->t.getNameAsString()).orElse("(unknown type)");
                            // Declaration excludes method bodies; do not repeat literals or raw comments.
                            String params=String.join(", ",call.getParameters().stream().map(x->x.getTypeAsString()+
                                (x.isVarArgs()?"...":"")+" "+x.getNameAsString()).toList());
                            String returns=call instanceof MethodDeclaration method?method.getTypeAsString():"constructor";
                            out.add("- "+owner+"."+call.getNameAsString()+"("+params+") -> "+returns+"; line "+
                                call.getBegin().map(x->Integer.toString(x.line)).orElse("unknown"));
                            if(!call.getThrownExceptions().isEmpty()) out.add("  Declared throws: "+call.getThrownExceptions());
                        }
                    }
                    case CLASS -> {
                        if(declared.isEmpty())out.add("No declared types.");
                        for(TypeDeclaration<?> type:declared) {
                            out.add("- "+type.getClass().getSimpleName().replace("Declaration","")+" "+type.getNameAsString()+
                                "; line "+type.getBegin().map(x->Integer.toString(x.line)).orElse("unknown"));
                            for(var field:type.getFields()) for(var v:field.getVariables())
                                out.add("  Field: "+v.getTypeAsString()+" "+v.getNameAsString());
                            for(var method:type.getMethods())out.add("  Method: "+method.getNameAsString()+" -> "+method.getTypeAsString());
                        }
                    }
                    case MODULE -> {
                        out.add("Declared types: "+declared.stream().map(x->x.getNameAsString()).toList());
                        out.add("Imports (not verified dependencies):");
                        for(var i:unit.getImports())out.add("- "+(i.isStatic()?"static ":"")+i.getNameAsString()+(i.isAsterisk()?".*":""));
                        unit.getModule().ifPresent(m->out.add("JPMS module: "+m.getNameAsString()+"; directives: "+m.getDirectives().size()));
                    }
                    case README -> {
                        out.add("Declared types: "+declared.stream().map(x->x.getNameAsString()).toList());
                        out.add("Declared methods/constructors: "+unit.findAll(CallableDeclaration.class).size());
                        var mains=unit.findAll(MethodDeclaration.class).stream().filter(m->m.getNameAsString().equals("main")&&m.isStatic()).toList();
                        if(!mains.isEmpty())out.add("Static main method(s) found: "+mains.size()+" (launch configuration unverified).");
                    }
                }
            }
        }
        if(parsed==0)throw new IllegalArgumentException("No valid sources for documentation");
        var output=new EnumMap<DocumentationType,String>(DocumentationType.class);
        final int valid=parsed;
        sections.forEach((type,text)->output.put(type,text.finish("\nCoverage: "+valid+" / "+claim.files().size()+" files parsed.")));
        return output;
    }
    private static class BoundedText {
        private final StringBuilder b=new StringBuilder();
        private boolean truncated;
        void add(String s) {
            if(truncated)return;
            if(b.length()+s.length()+1>MAX_DOCUMENT-200){truncated=true;return;}
            b.append(s).append('\n');
        }
        String finish(String footer) {return b+(truncated?"\n[Output truncated at document size limit.]":"")+footer;}
    }
}
