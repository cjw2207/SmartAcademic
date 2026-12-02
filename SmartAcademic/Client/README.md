# SmartAcademic Client

- Java 21 이상 필요
- MySQL/JDBC 드라이버 및 SQL 접속 설정 없음
- 로그인·회원가입·비밀번호 변경·관리자 사용자 목록은 Socket으로 Server에 요청
- Canvas API는 클라이언트에서 직접 HTTPS 호출
- 학업 데이터/프로필/Canvas 연결 설정은 사용자 PC의 `~/.smartacademic/<username>/`에 저장

`config/auth.properties.example`을 `auth.properties`로 복사하고 `auth.server.host`를 서버 주소로 변경한 뒤 `mvn exec:java` 실행. 빌드는 `mvn clean package`.
