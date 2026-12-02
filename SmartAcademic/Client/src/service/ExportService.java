package service;

import model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Portable CSV and RFC 5545-compatible calendar export, implemented with the JDK only. */
public final class ExportService {
    private String csv(String value){return "\""+(value==null?"":value).replace("\"","\"\"")+"\"";}
    private String subject(AppData data,String id){return data.subjects.stream().filter(s->s.getId().equals(id)).map(Subject::getName).findFirst().orElse("Unknown");}
    public void exportCsv(AppData data,Path target)throws IOException{
        StringBuilder b=new StringBuilder("type,subject,title,date,details,progress\r\n");
        for(Assignment a:data.assignments)b.append("assignment,").append(csv(subject(data,a.getSubjectId()))).append(',').append(csv(a.getTitle())).append(',').append(a.getDueDate()).append(',').append(csv(a.getRemainingTaskCount()+" tasks remaining")).append(',').append(a.getProgressPercent()).append("\r\n");
        for(Exam e:data.exams)b.append("exam,").append(csv(subject(data,e.getSubjectId()))).append(',').append(csv(e.getTitle())).append(',').append(e.getExamDate()).append(',').append(csv(e.getScope())).append(",\r\n");
        Files.writeString(target,"\ufeff"+b,StandardCharsets.UTF_8);
    }
    private String ics(String s){return (s==null?"":s).replace("\\","\\\\").replace("\n","\\n").replace(",","\\,").replace(";","\\;").replace("\r","");}
    public void exportCalendar(AppData data,Path target)throws IOException{
        StringBuilder b=new StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//SmartAcademic//Java//KO\r\nCALSCALE:GREGORIAN\r\n");
        DateTimeFormatter f=DateTimeFormatter.BASIC_ISO_DATE;
        for(Assignment a:data.assignments)event(b,"assignment-"+a.getId(),"과제: "+a.getTitle(),subject(data,a.getSubjectId()),a.getDueDate().format(f),a.getDueDate().plusDays(1).format(f));
        int i=0;for(Exam e:data.exams)event(b,"exam-"+(i++),"시험: "+e.getTitle(),subject(data,e.getSubjectId())+" | "+e.getScope(),e.getExamDate().format(f),e.getExamDate().plusDays(1).format(f));
        b.append("END:VCALENDAR\r\n");Files.writeString(target,b,StandardCharsets.UTF_8);
    }
    private void event(StringBuilder b,String id,String title,String detail,String start,String end){
        b.append("BEGIN:VEVENT\r\nUID:").append(ics(id)).append("@smartacademic.local\r\nDTSTAMP:20261118T000000Z\r\nDTSTART;VALUE=DATE:").append(start).append("\r\nDTEND;VALUE=DATE:").append(end).append("\r\nSUMMARY:").append(ics(title)).append("\r\nDESCRIPTION:").append(ics(detail)).append("\r\nEND:VEVENT\r\n");
    }
}
