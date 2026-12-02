package service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Canvas LMS REST API client. Uses only Java 21 standard libraries. */
public class CanvasApiService {
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public static class CanvasCourse {
        public final String id;
        public final String name;
        public final String code;
        public final String teacher;
        public CanvasCourse(String id, String name, String code, String teacher) {
            this.id=id; this.name=name; this.code=code; this.teacher=teacher;
        }
        @Override public String toString() {
            return name + (code == null || code.isBlank() ? "" : "  (" + code + ")");
        }
    }

    public List<CanvasCourse> fetchCourses(String baseUrl, String token)
            throws IOException, InterruptedException {
        String base=normalizeBase(baseUrl);
        if(token==null || token.isBlank()) throw new IOException("Canvas API 토큰을 입력해줘.");
        List<CanvasCourse> result=new ArrayList<>();
        String next=base+"/api/v1/courses?enrollment_state=active&per_page=100&include%5B%5D=teachers";
        int pages=0;
        while(next!=null && pages++<20) {
            HttpRequest request=HttpRequest.newBuilder(URI.create(next))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization","Bearer "+cleanToken(token))
                    .header("Accept","application/json").GET().build();
            HttpResponse<String> response=client.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()==401 || response.statusCode()==403)
                throw new IOException("인증에 실패했어. API 토큰과 Canvas 권한을 확인해줘. (HTTP "+response.statusCode()+")");
            if(response.statusCode()<200 || response.statusCode()>=300)
                throw new IOException("Canvas API 요청 실패 (HTTP "+response.statusCode()+"): "+response.body());
            Object parsed=new Json(response.body()).parse();
            if(parsed instanceof List<?>) {
                for(Object item:(List<?>)parsed) {
                    if(!(item instanceof Map<?,?>)) continue;
                    Map<?,?> m=(Map<?,?>)item;
                    String id=string(m.get("id"));
                    String name=string(m.get("name"));
                    if(id==null || name==null || name.isBlank()) continue;
                    String code=string(m.get("course_code"));
                    String teacher="";
                    Object teachers=m.get("teachers");
                    if(teachers instanceof List<?> && !((List<?>)teachers).isEmpty()) {
                        Object t=((List<?>)teachers).get(0);
                        if(t instanceof Map<?,?>) teacher=orEmpty(string(((Map<?,?>)t).get("display_name")));
                    }
                    result.add(new CanvasCourse(id,name,code,teacher));
                }
            }
            next=parseNext(response.headers().firstValue("Link").orElse(null));
        }
        return result;
    }


    public static class CanvasAssignment {
        public final String id, name, dueDate, description;
        public CanvasAssignment(String id,String name,String dueDate,String description){this.id=id;this.name=name;this.dueDate=dueDate;this.description=description;}
        @Override public String toString(){return name+(dueDate==null?"":" · 마감 "+dueDate);}
    }

    public List<CanvasAssignment> fetchAssignments(String baseUrl,String token,String courseId) throws IOException,InterruptedException {
        String base=normalizeBase(baseUrl);
        if(token==null||token.isBlank())throw new IOException("Canvas API 토큰을 입력해줘.");
        if(courseId==null||!courseId.matches("[0-9]+"))throw new IOException("Canvas 과목 ID가 올바르지 않아.");
        List<CanvasAssignment> result=new ArrayList<>();
        String next=base+"/api/v1/courses/"+courseId+"/assignments?per_page=100";
        int pages=0;
        while(next!=null&&pages++<20){
            HttpRequest request=HttpRequest.newBuilder(URI.create(next)).timeout(Duration.ofSeconds(30))
                .header("Authorization","Bearer "+cleanToken(token)).header("Accept","application/json").GET().build();
            HttpResponse<String> response=client.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()==401||response.statusCode()==403)throw new IOException("Canvas 인증에 실패했어. API 토큰과 권한을 확인해줘. (HTTP "+response.statusCode()+")");
            if(response.statusCode()<200||response.statusCode()>=300)throw new IOException("Canvas 과제 조회 실패 (HTTP "+response.statusCode()+"): "+response.body());
            Object parsed=new Json(response.body()).parse();
            if(parsed instanceof List<?>)for(Object item:(List<?>)parsed){
                if(!(item instanceof Map<?,?>))continue; Map<?,?> m=(Map<?,?>)item;
                String id=string(m.get("id")),name=string(m.get("name")),due=string(m.get("due_at")),desc=string(m.get("description"));
                if(id==null||name==null||name.isBlank())continue;
                String date=(due==null||due.length()<10)?null:due.substring(0,10);
                result.add(new CanvasAssignment(id,name,date,desc));
            }
            next=parseNext(response.headers().firstValue("Link").orElse(null));
        }
        return result;
    }


    public static class CanvasAnnouncement {
        public final String id, title, message, postedAt, author;
        public CanvasAnnouncement(String id, String title, String message, String postedAt, String author) {
            this.id=id; this.title=title; this.message=message; this.postedAt=postedAt; this.author=author;
        }
        @Override public String toString() { return title + (postedAt == null ? "" : " · " + postedAt); }
    }

    /**
     * Fetch published announcements for one Canvas course.
     * Uses the official Announcements API and explicit date range because
     * Canvas otherwise defaults to a short recent-date window.
     */
    public List<CanvasAnnouncement> fetchAnnouncements(String baseUrl, String token, String courseId)
            throws IOException, InterruptedException {
        String base = normalizeBase(baseUrl);
        validateTokenAndCourse(token, courseId);

        List<CanvasAnnouncement> result = new ArrayList<>();
        String contextCode = "course_" + courseId;
        String next = base + "/api/v1/announcements?context_codes%5B%5D="
                + contextCode + "&start_date=2000-01-01&end_date=2099-12-31&per_page=100";
        int pages = 0;

        while (next != null && pages++ < 20) {
            HttpResponse<String> response = sendGet(next, token);
            ensureSuccess(response, "Canvas 공지사항 조회");

            Object parsed = new Json(response.body()).parse();
            if (!(parsed instanceof List<?>)) {
                throw new IOException("Canvas 공지사항 응답 형식이 배열이 아니야.");
            }

            for (Object item : (List<?>) parsed) {
                if (!(item instanceof Map<?, ?>)) continue;
                Map<?, ?> m = (Map<?, ?>) item;

                // The endpoint may return announcements from each requested context.
                String returnedContext = string(m.get("context_code"));
                if (returnedContext != null && !contextCode.equals(returnedContext)) continue;

                String id = string(m.get("id"));
                String title = string(m.get("title"));
                if (id == null || title == null || title.isBlank()) continue;

                String posted = string(m.get("posted_at"));
                if (posted != null && posted.length() >= 10) posted = posted.substring(0, 10);
                String author = "";
                Object user = m.get("author");
                if (user instanceof Map<?, ?>) {
                    author = orEmpty(string(((Map<?, ?>) user).get("display_name")));
                }
                result.add(new CanvasAnnouncement(
                        id, title, orEmpty(string(m.get("message"))), posted, author));
            }
            next = parseNext(response.headers().firstValue("Link").orElse(null));
        }
        result.sort((a, b) -> {
            String left = a.postedAt == null ? "" : a.postedAt;
            String right = b.postedAt == null ? "" : b.postedAt;
            return right.compareTo(left);
        });
        return result;
    }

    private HttpResponse<String> sendGet(String url, String token) throws IOException, InterruptedException {
        HttpRequest request=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(40))
                .header("Authorization","Bearer "+cleanToken(token)).header("Accept","application/json").GET().build();
        return client.send(request,HttpResponse.BodyHandlers.ofString());
    }

    private void validateTokenAndCourse(String token, String courseId) throws IOException {
        if(token==null || token.isBlank()) throw new IOException("Canvas API 토큰을 입력해줘.");
        if(courseId==null || !courseId.matches("[0-9]+")) throw new IOException("Canvas 과목 ID가 올바르지 않아.");
    }

    private void ensureSuccess(HttpResponse<String> response, String action) throws IOException {
        if(response.statusCode()==401 || response.statusCode()==403)
            throw new IOException("Canvas 인증 또는 권한이 없어. API 토큰과 과목 접근 권한을 확인해줘. (HTTP "+response.statusCode()+")");
        if(response.statusCode()<200 || response.statusCode()>=300)
            throw new IOException(action+" 실패 (HTTP "+response.statusCode()+"): "+response.body());
    }

    private static String cleanToken(String token) {
        String value = token == null ? "" : token.trim();
        if (value.regionMatches(true, 0, "Bearer ", 0, 7)) value = value.substring(7).trim();
        return value;
    }

    public static String normalizeBase(String value) throws IOException {
        if(value==null || value.isBlank()) throw new IOException("Canvas 주소를 입력해줘.");
        String base=value.trim().replaceAll("/+$","");
        if(!base.matches("(?i)^https://[^/]+$"))
            throw new IOException("Canvas 주소는 https://학교주소 형식으로 입력해줘.");
        return base;
    }
    private static String parseNext(String link) {
        if(link==null) return null;
        for(String part:link.split(",")) {
            if(part.contains("rel=\"next\"")) {
                int a=part.indexOf('<'), b=part.indexOf('>');
                if(a>=0 && b>a) return part.substring(a+1,b);
            }
        }
        return null;
    }
    private static String string(Object o){return o==null?null:String.valueOf(o);}
    private static String orEmpty(String s){return s==null?"":s;}

    /** Small JSON reader for Canvas course responses; no external Gson/JAR required. */
    private static class Json {
        private final String s; private int i;
        Json(String s){this.s=s;}
        Object parse() throws IOException { Object v=value(); ws(); if(i!=s.length()) throw error(); return v; }
        private Object value() throws IOException {
            ws(); if(i>=s.length()) throw error(); char c=s.charAt(i);
            if(c=='{') return object(); if(c=='[') return array(); if(c=='"') return string();
            if(c=='t' && take("true")) return Boolean.TRUE;
            if(c=='f' && take("false")) return Boolean.FALSE;
            if(c=='n' && take("null")) return null;
            int st=i; if(c=='-') i++; while(i<s.length() && (Character.isDigit(s.charAt(i))||".eE+-".indexOf(s.charAt(i))>=0)) i++;
            if(st==i) throw error(); return s.substring(st,i);
        }
        private Map<String,Object> object() throws IOException {
            Map<String,Object> m=new LinkedHashMap<>(); i++; ws(); if(ch('}')) return m;
            while(true){ws(); if(i>=s.length()||s.charAt(i)!='"') throw error(); String k=string(); ws(); if(!ch(':')) throw error(); m.put(k,value()); ws(); if(ch('}')) return m; if(!ch(',')) throw error();}
        }
        private List<Object> array() throws IOException {
            List<Object> a=new ArrayList<>(); i++; ws(); if(ch(']')) return a;
            while(true){a.add(value()); ws(); if(ch(']')) return a; if(!ch(',')) throw error();}
        }
        private String string() throws IOException {
            if(!ch('"')) throw error(); StringBuilder b=new StringBuilder();
            while(i<s.length()){char c=s.charAt(i++); if(c=='"') return b.toString(); if(c=='\\'){
                if(i>=s.length()) throw error(); char e=s.charAt(i++);
                switch(e){case '"':case '\\':case '/':b.append(e);break;case 'b':b.append('\b');break;case 'f':b.append('\f');break;case 'n':b.append('\n');break;case 'r':b.append('\r');break;case 't':b.append('\t');break;case 'u':if(i+4>s.length())throw error();try{b.append((char)Integer.parseInt(s.substring(i,i+4),16));}catch(NumberFormatException ex){throw error();}i+=4;break;default:throw error();}
            } else b.append(c);} throw error();
        }
        private boolean take(String x){if(s.startsWith(x,i)){i+=x.length();return true;}return false;}
        private boolean ch(char c){if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
        private void ws(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
        private IOException error(){return new IOException("Canvas 응답 JSON을 해석하지 못했어.");}
    }
}
