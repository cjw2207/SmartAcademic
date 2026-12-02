package storage;

import model.AppData;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Client-side local data store. This class deliberately has no JDBC or SQL dependency. */
public final class ClientDataStore {
    private final Path root;
    public ClientDataStore() throws IOException {
        root=Path.of(System.getProperty("user.home"), ".smartacademic");
        Files.createDirectories(root);
    }
    private Path userDir(Account a) throws IOException {
        if(a==null) throw new SecurityException("Login required");
        Path p=root.resolve(a.username.replaceAll("[^a-zA-Z0-9_.-]", "_"));
        Files.createDirectories(p); return p;
    }
    public static final class Account {
        public final long id; public final String username,role;
        public Account(long id,String username,String role){this.id=id;this.username=username;this.role=role;}
        public boolean isAdmin(){return "ADMIN".equals(role);}
    }
    public static final class ProfileSettings {
        public String displayName="",department="",schoolYear="",studentNumber="",semester="",gradingScale="4.5",gradeMethod="weighted",theme="light",dashboardPage="dashboard",deadlineDisplay="all";
        public double targetGpa=4.0; public boolean notificationsEnabled=true;
    }
    public static final class CanvasSettings {
        public final String baseUrl,token;
        public CanvasSettings(String baseUrl,String token){this.baseUrl=baseUrl;this.token=token;}
    }
    public void save(Account a,AppData data) throws Exception {
        Path f=userDir(a).resolve("academic-data.dat"), tmp=f.resolveSibling(f.getFileName()+".tmp");
        try(ObjectOutputStream out=new ObjectOutputStream(Files.newOutputStream(tmp))){out.writeObject(data);}
        try{Files.move(tmp,f,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,f,StandardCopyOption.REPLACE_EXISTING);}
    }
    public AppData load(Account a) throws Exception {
        Path f=userDir(a).resolve("academic-data.dat"); if(!Files.exists(f))return new AppData();
        try(ObjectInputStream in=new ObjectInputStream(Files.newInputStream(f))){Object o=in.readObject();if(!(o instanceof AppData))throw new IOException("Invalid local data file");return (AppData)o;}
    }
    private Properties loadProps(Account a,String file) throws IOException {Properties p=new Properties();Path f=userDir(a).resolve(file);if(Files.exists(f))try(InputStream in=Files.newInputStream(f)){p.load(in);}return p;}
    private void saveProps(Account a,String file,Properties p) throws IOException {Path f=userDir(a).resolve(file);try(OutputStream out=Files.newOutputStream(f)){p.store(out,"SmartAcademic local settings");} try { Files.setPosixFilePermissions(f, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")); } catch (UnsupportedOperationException ignored) { /* Windows uses the current user's inherited ACL. */ }}
    public ProfileSettings loadProfileSettings(Account a) throws IOException {
        Properties p=loadProps(a,"profile.properties");ProfileSettings v=new ProfileSettings();
        v.displayName=p.getProperty("displayName",v.displayName);v.department=p.getProperty("department",v.department);v.schoolYear=p.getProperty("schoolYear",v.schoolYear);v.studentNumber=p.getProperty("studentNumber",v.studentNumber);v.semester=p.getProperty("semester",v.semester);v.gradingScale=p.getProperty("gradingScale",v.gradingScale);v.gradeMethod=p.getProperty("gradeMethod",v.gradeMethod);v.theme=p.getProperty("theme",v.theme);v.dashboardPage=p.getProperty("dashboardPage",v.dashboardPage);v.deadlineDisplay=p.getProperty("deadlineDisplay",v.deadlineDisplay);v.targetGpa=Double.parseDouble(p.getProperty("targetGpa",Double.toString(v.targetGpa)));v.notificationsEnabled=Boolean.parseBoolean(p.getProperty("notificationsEnabled","true"));return v;
    }
    public void saveProfileSettings(Account a,ProfileSettings v) throws IOException {Properties p=new Properties();p.setProperty("displayName",v.displayName);p.setProperty("department",v.department);p.setProperty("schoolYear",v.schoolYear);p.setProperty("studentNumber",v.studentNumber);p.setProperty("semester",v.semester);p.setProperty("gradingScale",v.gradingScale);p.setProperty("gradeMethod",v.gradeMethod);p.setProperty("theme",v.theme);p.setProperty("dashboardPage",v.dashboardPage);p.setProperty("deadlineDisplay",v.deadlineDisplay);p.setProperty("targetGpa",Double.toString(v.targetGpa));p.setProperty("notificationsEnabled",Boolean.toString(v.notificationsEnabled));saveProps(a,"profile.properties",p);}
    public CanvasSettings loadCanvasSettings(Account a) throws IOException {Properties p=loadProps(a,"canvas.properties");return new CanvasSettings(p.getProperty("baseUrl","https://canvas.sunmoon.ac.kr"),p.getProperty("token",""));}
    public void saveCanvasSettings(Account a,String base,String token) throws IOException {if(base==null||!base.matches("https://[^\\s]+")||token==null||token.isBlank())throw new IllegalArgumentException("Canvas URL/token을 확인해줘.");Properties p=new Properties();p.setProperty("baseUrl",base.trim().replaceAll("/+$",""));p.setProperty("token",token.trim());saveProps(a,"canvas.properties",p);}
    public void deleteCanvasSettings(Account a) throws IOException {Files.deleteIfExists(userDir(a).resolve("canvas.properties"));}
}
