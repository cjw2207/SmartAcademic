package model;
import java.io.Serializable;
public class Task implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String title; private boolean completed;
    public Task(String title, boolean completed){this.title=title;this.completed=completed;}
    public String getTitle(){return title;} public boolean isCompleted(){return completed;}
    public void setCompleted(boolean completed){this.completed=completed;}
}
