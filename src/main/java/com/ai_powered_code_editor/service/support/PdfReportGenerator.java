package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.service.AnalysisJobService.ExportSnapshot;
import com.ai_powered_code_editor.dto.response.ReviewMetricResponse;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.springframework.stereotype.Component;
import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class PdfReportGenerator {
    public byte[] generate(ExportSnapshot data) throws Exception {
        var bytes=new ByteArrayOutputStream();
        var doc=new Document(PageSize.A4,42,42,42,42);
        PdfWriter.getInstance(doc,bytes);
        // Embedded font shipped by OpenPDF, no Windows font path or external download.
        BaseFont base;
        try(var in=PdfReportGenerator.class.getResourceAsStream("/font-fallback/LiberationSans-Regular.ttf")) {
            if(in==null)throw new IOException("Bundled PDF font missing");
            base=BaseFont.createFont("LiberationSans-Regular.ttf",BaseFont.IDENTITY_H,BaseFont.EMBEDDED,true,in.readAllBytes(),null);
        }
        var title=new Font(base,22,Font.BOLD);
        var heading=new Font(base,14,Font.BOLD);
        var body=new Font(base,10,Font.NORMAL);
        doc.addTitle("AI Code Review Report");
        doc.addCreator("AI Code Review Assistant");
        doc.open();
        try {
            add(doc,title,"AI Code Review Report");
            add(doc,body,"Project: "+data.projectName());
            var r=data.review();
            add(doc,body,"Review ID: "+r.id()+" | Status: "+r.status());
            add(doc,body,"Completed: "+display(r.completedAt())+" | Quality score: "+display(r.reviewScore())+
                (r.reviewScore()==null?"":"/100"));
            add(doc,body,"Score method: "+display(r.scoreVersion())+" (heuristic, not a guarantee of correctness)");
            add(doc,heading,"Review summary");
            add(doc,body,limit(display(r.summary()),12000));
            add(doc,heading,"Aggregate metrics");
            add(doc,body,metrics(data.aggregate()));
            var names=data.files().stream().collect(Collectors.toMap(f->f.id(),f->f.fileName(),(a,b)->a));
            if(!data.fileMetrics().isEmpty()) {
                add(doc,heading,"Per-file metrics");
                for(var m:data.fileMetrics()) {
                    add(doc,body,names.getOrDefault(m.sourceFileId(),"Unknown source")+": "+metrics(m));
                }
            }
            add(doc,heading,"Review findings");
            add(doc,body,"Included "+data.findings().size()+" of "+data.totalFindings()+" stored findings. Long text is abbreviated.");
            if(data.findings().isEmpty())add(doc,body,"No findings were recorded. This is not proof of defect-free code.");
            int n=0;
            for(var f:data.findings()) {
                add(doc,heading,(++n)+". "+f.severity()+" | "+f.category()+" | "+f.source());
                add(doc,body,display(f.fileName())+(f.lineNumber()==null?"":":"+f.lineNumber())+" - "+limit(f.issue(),700));
                add(doc,body,"Explanation: "+limit(f.explanation(),1000));
                add(doc,body,"Suggestion: "+limit(f.suggestion(),1000));
            }
            add(doc,heading,"Documentation available at export time");
            if(data.documents().isEmpty())add(doc,body,"No published documentation yet. Request a new export after documentation completes if needed.");
            for(var d:data.documents()) {
                add(doc,heading,d.docType().name());
                add(doc,body,limit(d.content(),15000));
            }
        } finally {doc.close();}
        return bytes.toByteArray();
    }
    private static String display(Object x){return x==null?"Not available":x.toString();}
    private static String metrics(ReviewMetricResponse m) {
        return m==null?"Not available":"Lines: "+display(m.totalLines())+" | Classes: "+display(m.classCount())+
            " | Functions: "+display(m.functionCount())+" | Complexity: "+display(m.cyclomaticComplexity())+
            " | Maintainability: "+display(m.maintainabilityIndex())+" | Average function length: "+display(m.avgFunctionLength());
    }
    private static String limit(String s,int n) {
        if(s==null)return "Not available";
        if(s.length()<=n)return s;
        int end=n;
        if(Character.isHighSurrogate(s.charAt(end-1)))end--;
        return s.substring(0,end)+"\n[Abbreviated in PDF; see workspace for full text.]";
    }
    private static void add(Document doc,Font font,String text) throws DocumentException {
        // Render literal text only (no HTML, scripts, or URLs as active links).
        String safe=display(text).replaceAll("[\\p{Cc}&&[^\\n\\t]]"," ");
        var p=new Paragraph(safe,font);
        p.setSpacingAfter(6);
        doc.add(p);
    }
}
