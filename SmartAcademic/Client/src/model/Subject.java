package model;
import java.io.Serializable;
public class Subject implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String name, professor;
    private int credits;
    private String externalProvider;
    private String externalCourseId;
    public Subject(String id, String name, String professor, int credits) {
        this.id=id; this.name=name; this.professor=professor; this.credits=credits;
    }
    public String getId(){return id;} public String getName(){return name;}
    public String getProfessor(){return professor;} public int getCredits(){return credits;}
    public String getExternalProvider(){return externalProvider;}
    public String getExternalCourseId(){return externalCourseId;}
    public void setExternalIdentity(String provider,String courseId){this.externalProvider=provider;this.externalCourseId=courseId;}
    @Override public String toString(){return name;}
}
