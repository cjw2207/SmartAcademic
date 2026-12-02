# 시스템 아키텍처

- Client → Login Server: Java Socket. LOGIN, HAS_ACCOUNTS, REGISTER, CHANGE_PASSWORD, LIST_USERS 명령 사용.
- Login Server → MySQL: JDBC. 계정/비밀번호 해시/잠금/감사 로그 관리.
- Client → Canvas LMS: HTTPS REST API 직접 호출. Canvas API 요청을 로그인 서버로 중계하지 않음.
- 학업 데이터/프로필/Canvas 연결 설정은 클라이언트 로컬 저장소에 저장.

서버는 인증 전용이며 학업 데이터나 Canvas API 프록시 역할을 하지 않음.
