package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class LanguageAnalyzerFactory {
    private final JavaReviewAnalyzer java;
    private final ExternalLanguageAnalyzer external;
    public LanguageAnalyzerFactory(JavaReviewAnalyzer java,ExternalLanguageAnalyzer external){
        this.java=java;this.external=external;
    }
    public static ProgrammingLanguage languageOf(String name){
        String n=name.toLowerCase(Locale.ROOT);
        if(n.endsWith(".java"))return ProgrammingLanguage.JAVA;
        if(n.endsWith(".py"))return ProgrammingLanguage.PYTHON;
        if(n.endsWith(".js")||n.endsWith(".mjs")||n.endsWith(".cjs"))return ProgrammingLanguage.JAVASCRIPT;
        throw new IllegalArgumentException("Unsupported source language");
    }
    public JavaReviewAnalyzer.Result analyze(UUID id,String name,String code) {
        var lang=languageOf(name);
        return lang==ProgrammingLanguage.JAVA?java.analyze(id,code):external.analyze(id,name,code,lang).analysis();
    }
}
