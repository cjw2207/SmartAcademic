# Socket 프로토콜 (개발용)

Java DataInputStream/DataOutputStream 기반 UTF 명령 프레임. 비밀번호는 길이(int) + UTF-8 바이트로 전송함.
- LOGIN: username, password → 성공 여부 및 account id/name/role
- HAS_ACCOUNTS: 최초 관리자 계정 생성 여부 판단
- REGISTER: username, role, 선택적 관리자 actor, password
- CHANGE_PASSWORD: 계정 식별자, 기존 비밀번호, 새 비밀번호
- LIST_USERS: 관리자 계정 식별자

현재 프로토콜은 TLS가 없으므로 공용 네트워크 배포 전에 반드시 TLS를 추가해야 함.
