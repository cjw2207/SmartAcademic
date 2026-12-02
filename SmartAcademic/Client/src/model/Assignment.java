package model;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
public class Assignment implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id, subjectId, title;
    private final LocalDate dueDate;
    private final List<Task> tasks = new ArrayList<>();
    private String externalProvider;
    private String externalAssignmentId;
    public Assignment(String id,String subjectId,String title,LocalDate dueDate){
        this.id=id;this.subjectId=subjectId;this.title=title;this.dueDate=dueDate;
    }
    public void addTask(Task t){tasks.add(t);}
    public String getId(){return id;} public String getSubjectId(){return subjectId;}
    public String getTitle(){return title;} public LocalDate getDueDate(){return dueDate;}
    public List<Task> getTasks(){return tasks;}
    public int getProgressPercent(){
        if(tasks.isEmpty()) return 0;
        long done=tasks.stream().filter(Task::isCompleted).count();
        return (int)Math.round(done*100.0/tasks.size());
    }
    public long getRemainingTaskCount(){return tasks.stream().filter(t->!t.isCompleted()).count();}
    public String getExternalProvider(){return externalProvider;}
    public String getExternalAssignmentId(){return externalAssignmentId;}
    public void setExternalIdentity(String provider,String assignmentId){this.externalProvider=provider;this.externalAssignmentId=assignmentId;}
}
