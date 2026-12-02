package model;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
public class AppData implements Serializable {
    private static final long serialVersionUID = 1L;
    public List<Subject> subjects = new ArrayList<>();
    public List<Assignment> assignments = new ArrayList<>();
    public List<Exam> exams = new ArrayList<>();
}
