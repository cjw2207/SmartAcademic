# SmartAcademic Server

인증 전용 서버임. 회원가입, 로그인, 비밀번호 변경, 관리자 사용자 목록을 처리함. JDBC/MySQL은 이 프로젝트에만 포함됨. Canvas API와 학업 데이터는 처리하지 않음.

1. MySQL에서 `../Database/schema.sql` 실행
2. `config/db.properties.example`을 `db.properties`로 복사하고 실제 DB 계정 설정
3. `config/auth.properties.example`을 `auth.properties`로 복사
4. `mvn clean package` 후 `mvn exec:java` 실행

외부 네트워크에 노출하기 전 TLS와 방화벽 정책을 적용해야 함. 현재 TCP 프로토콜은 TLS 미적용 개발용임.
