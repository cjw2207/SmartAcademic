package model;
import java.io.Serializable;
import java.time.LocalDate;
public class Exam implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String subjectId,title,scope; private final LocalDate examDate;
    public Exam(String subjectId,String title,LocalDate examDate,String scope){
        this.subjectId=subjectId;this.title=title;this.examDate=examDate;this.scope=scope;
    }
    public String getSubjectId(){return subjectId;} public String getTitle(){return title;}
    public LocalDate getExamDate(){return examDate;} public String getScope(){return scope;}
}
