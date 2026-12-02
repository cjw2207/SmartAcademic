package database;

import service.SecurityService;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** Authentication-only MySQL repository. Academic and Canvas data never pass through this server. */
public final class DatabaseManager {
    private final String url, username, password;
    public DatabaseManager(Path config) throws Exception {
        Properties p=new Properties(); if(Files.exists(config))try(InputStream in=Files.newInputStream(config)){p.load(in);}
        String host=setting("SMART_DB_HOST",p,"db.host","localhost"),port=setting("SMART_DB_PORT",p,"db.port","3306"),name=setting("SMART_DB_NAME",p,"db.name","smartacademic");
        if(!host.matches("[a-zA-Z0-9._:-]+")||!port.matches("[0-9]{1,5}")||!name.matches("[a-zA-Z0-9_]+"))throw new IllegalArgumentException("Invalid database settings");
        username=setting("SMART_DB_USER",p,"db.user","smartacademic_app");password=setting("SMART_DB_PASSWORD",p,"db.password","");
        url="jdbc:mysql://"+host+":"+port+"/"+name+"?connectionTimeZone=UTC&useUnicode=true&characterEncoding=UTF-8&sslMode="+setting("SMART_DB_SSL_MODE",p,"db.sslMode","PREFERRED");
        Class.forName("com.mysql.cj.jdbc.Driver");
        try(Connection c=connect();Statement s=c.createStatement()){
            s.executeUpdate("CREATE TABLE IF NOT EXISTS users (id BIGINT PRIMARY KEY AUTO_INCREMENT, username VARCHAR(32) NOT NULL UNIQUE, password_hash VARCHAR(255) NOT NULL, role VARCHAR(5) NOT NULL, failed_attempts INT NOT NULL DEFAULT 0, locked_until BIGINT NOT NULL DEFAULT 0, created_at VARCHAR(40) NOT NULL, CONSTRAINT chk_role CHECK(role IN ('ADMIN','USER'))) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS audit_log (id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NULL, action VARCHAR(64) NOT NULL, occurred_at VARCHAR(40) NOT NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS bootstrap_lock (id INT PRIMARY KEY) ENGINE=InnoDB");s.executeUpdate("INSERT IGNORE INTO bootstrap_lock(id) VALUES(1)");
        }
    }
    private static String setting(String env,Properties p,String key,String fallback){String e=System.getenv(env);return e!=null?e:p.getProperty(key,fallback);}
    private Connection connect()throws SQLException{return DriverManager.getConnection(url,username,password);}
    public static final class Account {public final long id;public final String username,role;public Account(long id,String username,String role){this.id=id;this.username=username;this.role=role;}public boolean isAdmin(){return "ADMIN".equals(role);}}
    public boolean hasAccounts()throws SQLException{try(Connection c=connect();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT COUNT(*) FROM users")){return r.next()&&r.getLong(1)>0;}}
    private boolean existsAdmin(Connection c,Account a)throws SQLException{if(a==null||!a.isAdmin())return false;try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM users WHERE id=? AND username=? AND role='ADMIN'")){p.setLong(1,a.id);p.setString(2,a.username);try(ResultSet r=p.executeQuery()){return r.next();}}}
    public Account register(String name,char[] pass,String role,Account actor)throws SQLException{
        name=Objects.requireNonNull(name).trim().toLowerCase(Locale.ROOT);if(!name.matches("[a-z0-9_.-]{3,32}"))throw new IllegalArgumentException("아이디는 영문 소문자, 숫자, ., _, - 조합 3~32자여야 해.");SecurityService.validatePassword(pass);if(!"USER".equals(role)&&!"ADMIN".equals(role))throw new SecurityException("Invalid role");String hash=SecurityService.hash(pass);
        try(Connection c=connect()){c.setAutoCommit(false);try{if(actor==null){try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT id FROM bootstrap_lock WHERE id=1 FOR UPDATE")){if(!r.next())throw new SQLException("Bootstrap lock missing");}long count;try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT COUNT(*) FROM users")){r.next();count=r.getLong(1);}if(count==0&& !"ADMIN".equals(role))throw new SecurityException("첫 계정은 관리자여야 해.");if(count>0&& !"USER".equals(role))throw new SecurityException("일반 회원가입은 USER만 가능해.");}else if(!existsAdmin(c,actor))throw new SecurityException("관리자 권한이 필요해.");long id;try(PreparedStatement p=c.prepareStatement("INSERT INTO users(username,password_hash,role,created_at) VALUES(?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){p.setString(1,name);p.setString(2,hash);p.setString(3,role);p.setString(4,Instant.now().toString());p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){if(!r.next())throw new SQLException("Missing user ID");id=r.getLong(1);}}audit(c,id,"USER_CREATED");c.commit();return new Account(id,name,role);}catch(SQLException|RuntimeException e){c.rollback();throw e;}}
    }
    private static final String DUMMY=SecurityService.hash("dummy-long-password-2026".toCharArray());
    public Account authenticate(String name,char[] pass)throws SQLException{if(pass==null)return null;name=name==null?"":name.trim().toLowerCase(Locale.ROOT);try(Connection c=connect()){c.setAutoCommit(false);try{long id;String dbName,hash,role;int failures;long locked;try(PreparedStatement p=c.prepareStatement("SELECT id,username,password_hash,role,failed_attempts,locked_until FROM users WHERE username=? FOR UPDATE")){p.setString(1,name);try(ResultSet r=p.executeQuery()){if(!r.next()){SecurityService.verify(pass,DUMMY);c.commit();return null;}id=r.getLong(1);dbName=r.getString(2);hash=r.getString(3);role=r.getString(4);failures=r.getInt(5);locked=r.getLong(6);}}long now=System.currentTimeMillis();if(locked>now){c.commit();return null;}boolean ok=SecurityService.verify(pass,hash);int next=ok?0:failures+1;try(PreparedStatement p=c.prepareStatement("UPDATE users SET failed_attempts=?,locked_until=? WHERE id=?")){p.setInt(1,next>=5?0:next);p.setLong(2,ok?0:next>=5?now+900000L:0);p.setLong(3,id);p.executeUpdate();}audit(c,id,ok?"LOGIN_SUCCESS":"LOGIN_FAILURE");c.commit();return ok?new Account(id,dbName,role):null;}catch(SQLException|RuntimeException e){c.rollback();throw e;}}}
    public void changePassword(Account a,char[] oldPw,char[] newPw)throws SQLException{SecurityService.validatePassword(newPw);try(Connection c=connect()){c.setAutoCommit(false);try{String hash;try(PreparedStatement p=c.prepareStatement("SELECT password_hash FROM users WHERE id=? AND username=? AND role=? FOR UPDATE")){p.setLong(1,a.id);p.setString(2,a.username);p.setString(3,a.role);try(ResultSet r=p.executeQuery()){if(!r.next())throw new SecurityException("Invalid account");hash=r.getString(1);}}if(!SecurityService.verify(oldPw,hash))throw new SecurityException("현재 비밀번호가 올바르지 않아.");try(PreparedStatement p=c.prepareStatement("UPDATE users SET password_hash=?,failed_attempts=0,locked_until=0 WHERE id=?")){p.setString(1,SecurityService.hash(newPw));p.setLong(2,a.id);p.executeUpdate();}audit(c,a.id,"PASSWORD_CHANGED");c.commit();}catch(SQLException|RuntimeException e){c.rollback();throw e;}}}
    public String listUsers(Account admin)throws SQLException{StringBuilder b=new StringBuilder();try(Connection c=connect()){if(!existsAdmin(c,admin))throw new SecurityException("관리자 권한이 필요해.");try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT id,username,role,created_at FROM users ORDER BY id")){while(r.next())b.append(r.getLong(1)).append(" | ").append(r.getString(2)).append(" | ").append(r.getString(3)).append(" | ").append(r.getString(4)).append('\n');}}return b.toString();}
    private void audit(Connection c,Long id,String action)throws SQLException{try(PreparedStatement p=c.prepareStatement("INSERT INTO audit_log(user_id,action,occurred_at) VALUES(?,?,?)")){if(id==null)p.setNull(1,Types.BIGINT);else p.setLong(1,id);p.setString(2,action);p.setString(3,Instant.now().toString());p.executeUpdate();}}
}
