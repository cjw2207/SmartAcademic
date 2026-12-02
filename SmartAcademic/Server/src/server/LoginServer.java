package server;

import database.DatabaseManager;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Handles login authentication only. Canvas API calls remain in the desktop client. */
public final class LoginServer implements AutoCloseable {
    private static final int MAX_PASSWORD_BYTES = 4096;
    private final int port;
    private final DatabaseManager database;
    private final ExecutorService clients = Executors.newCachedThreadPool();
    private volatile boolean running;
    private ServerSocket serverSocket;

    public LoginServer(DatabaseManager database, int port) {
        if (database == null) throw new IllegalArgumentException("DatabaseManager is required");
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port");
        this.database = database;
        this.port = port;
    }

    public void start() throws IOException {
        // Binds on available interfaces for LAN clients. Do not expose publicly before TLS is added.
        serverSocket = new ServerSocket(port);
        running = true;
        System.out.println("SmartAcademic 로그인 서버 실행 중: port " + port);
        while (running) {
            try {
                Socket client = serverSocket.accept();
                clients.submit(() -> handle(client));
            } catch (SocketException ex) {
                if (running) throw ex;
            }
        }
    }

    private void handle(Socket socket) {
        try (Socket client = socket;
             DataInputStream in = new DataInputStream(client.getInputStream());
             DataOutputStream out = new DataOutputStream(client.getOutputStream())) {
            client.setSoTimeout(6000);
            String command = in.readUTF();
            switch (command) {
                case "LOGIN": {
                    String username=in.readUTF(); int length=in.readInt(); if(length<1||length>MAX_PASSWORD_BYTES){out.writeBoolean(false);break;}
                    byte[] bytes=new byte[length];in.readFully(bytes);char[] password=new String(bytes,java.nio.charset.StandardCharsets.UTF_8).toCharArray();Arrays.fill(bytes,(byte)0);
                    try { DatabaseManager.Account a=database.authenticate(username,password);out.writeBoolean(a!=null);if(a!=null){out.writeLong(a.id);out.writeUTF(a.username);out.writeUTF(a.role);} } finally {Arrays.fill(password,'\0');} break;
                }
                case "HAS_ACCOUNTS": out.writeBoolean(database.hasAccounts()); break;
                case "REGISTER": {
                    String username=in.readUTF(),role=in.readUTF();DatabaseManager.Account actor=null;
                    if(in.readBoolean())actor=new DatabaseManager.Account(in.readLong(),in.readUTF(),in.readUTF());
                    char[] pw=readPassword(in);try{database.register(username,pw,role,actor);out.writeBoolean(true);out.writeUTF("OK");}catch(Exception e){out.writeBoolean(false);out.writeUTF(safeMessage(e));}finally{Arrays.fill(pw,'\0');}break;
                }
                case "CHANGE_PASSWORD": {
                    DatabaseManager.Account a=new DatabaseManager.Account(in.readLong(),in.readUTF(),in.readUTF());char[] old=readPassword(in),fresh=readPassword(in);
                    try{database.changePassword(a,old,fresh);out.writeBoolean(true);out.writeUTF("OK");}catch(Exception e){out.writeBoolean(false);out.writeUTF(safeMessage(e));}finally{Arrays.fill(old,'\0');Arrays.fill(fresh,'\0');}break;
                }
                case "LIST_USERS": {
                    DatabaseManager.Account a=new DatabaseManager.Account(in.readLong(),in.readUTF(),in.readUTF());try{out.writeBoolean(true);out.writeUTF(database.listUsers(a));}catch(Exception e){out.writeBoolean(false);out.writeUTF(safeMessage(e));}break;
                }
                default: out.writeBoolean(false);out.writeUTF("지원하지 않는 요청이야.");
            }
            out.flush();
        } catch (Exception ex) {
            // Do not send database details or stack traces to the client.
            System.err.println("로그인 요청 처리 실패: " + ex.getClass().getSimpleName());
            try {
                if (!socket.isClosed()) {
                    DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                    out.writeBoolean(false);
                    out.flush();
                }
            } catch (IOException ignored) {}
        }
    }


    private static char[] readPassword(DataInputStream in) throws IOException { int n=in.readInt();if(n<1||n>MAX_PASSWORD_BYTES)throw new IOException("비밀번호 길이가 올바르지 않아.");byte[] b=new byte[n];in.readFully(b);char[] c=new String(b,java.nio.charset.StandardCharsets.UTF_8).toCharArray();Arrays.fill(b,(byte)0);return c; }
    private static String safeMessage(Exception e){String m=e.getMessage();if(m==null||m.isBlank())return "요청을 처리하지 못했어.";return m.length()>180?m.substring(0,180):m;}

    @Override public void close() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) {}
        clients.shutdownNow();
    }
}
