# SmartAcademic 통합 프로젝트

하나의 프로젝트 안에서 Client와 Server를 분리한 구조임.

## 폴더 구성
- `Client/`: Swing 데스크톱 앱. MySQL/JDBC 의존성이 없으며 로그인·회원가입은 Socket으로 서버에 요청함. Canvas REST API는 클라이언트가 직접 호출함.
- `Server/`: 로그인·회원가입·비밀번호 변경·관리자 사용자 목록을 처리하고 JDBC로 MySQL에 접속함.
- `Database/`: DB 스키마 SQL
- `docs/`: 구조 및 프로토콜 설명

## 실행 준비
1. MySQL 8 이상 설치 후 `Database/schema.sql` 실행.
2. `Server/config/db.properties.example`을 `db.properties`로 복사하고 서버의 DB 접속 정보를 입력. 실제 비밀번호 파일은 외부에 공유하지 말 것.
3. `Server/config/auth.properties.example`을 `auth.properties`로 복사.
4. `Server` 폴더에서 `mvn clean package` 실행 후 `mvn exec:java`로 서버 실행.
5. `Client/config/auth.properties.example`을 `auth.properties`로 복사하고 서버 주소 설정.
6. `Client` 폴더에서 `mvn clean package` 후 `mvn exec:java`로 클라이언트 실행.

## 데이터 저장 위치
학업 데이터, 프로필, Canvas URL/토큰은 각 사용자 PC의 `~/.smartacademic/<계정명>/`에 로컬 저장됨. Canvas 토큰은 해당 로컬 설정 파일에 저장되므로 OS 사용자 계정과 파일 접근 권한을 보호해야 함. 따라서 로그인 계정이 같더라도 PC가 다르면 이 로컬 데이터는 자동 동기화되지 않음.

## 보안 주의
현재 Socket 프로토콜은 TLS가 적용되지 않은 학습/개발용 구현임. 공용 인터넷 배포 전에는 TLS 적용, 서버 인증서 검증, 요청 무결성 및 방화벽 정책을 추가해야 함. 서버는 외부 접속을 받도록 포트에 바인딩하므로 신뢰할 수 있는 네트워크에서만 테스트할 것. Canvas 토큰은 클라이언트 사용자 프로필 폴더에 저장되므로 해당 OS 계정 접근 권한을 보호할 것.


## 과제 관리 개선 사항
- Canvas 과제 가져오기는 기본적으로 마감일이 지난 과제를 포함한 전체 과제를 가져옴.
- 가져오기 옵션의 `마감일이 지난 과제는 불러오지 않기` 체크박스를 선택한 경우에만 지난 과제를 제외함. 기본값은 체크 해제임.
- 과제 목록에서 `전체`, `진행 중`, `마감 지남`, `완료` 상태 필터를 사용할 수 있음.
- 완료 상태는 과제의 세부 작업 진행률이 100%일 때 판정하며, 마감일이 지났다는 이유만으로 완료 처리하지 않음.


## 과목별 Canvas 콘텐츠
- 과목 관리에서 과목 행을 더블클릭하면 과목 자료실이 열립니다. 별도의 선택 과목 열기 버튼은 제공하지 않습니다.
- 자료실에서 `공지사항 보기` 또는 `강의 자료 보기`를 선택할 수 있습니다.
- 공지사항은 목록과 본문을 표시하고, 강의 자료는 목록에서 파일을 선택해 PC로 다운로드합니다.
- 해당 기능은 Canvas에 연결된 과목에서만 사용할 수 있으며, 계정의 Canvas API 토큰과 과목별 접근 권한이 필요합니다.
- 과목/과제 수정 시 Canvas 외부 ID를 유지하도록 보완했습니다.


## Canvas 강의 자료 조회 및 다운로드 보완
- Canvas 파일 목록 API(`/api/v1/courses/{course_id}/files`)를 우선 사용합니다.
- 기관별 API Scope 차이로 해당 경로가 거부되는 경우 과목 폴더 목록과 폴더별 파일 목록 API를 대체 경로로 시도합니다.
- 토큰 입력값 앞에 `Bearer `가 포함되어 있어도 중복 접두어를 제거합니다.
- 파일 다운로드는 Canvas의 HTTPS 다운로드 경로(`/files/{file_id}/download`)를 사용하고, Canvas가 반환하는 임시 서명 URL로 리다이렉트되도록 처리합니다.
- 파일 목록 및 폴더 조회가 계속 거부되면 토큰 유효성 오류와 과목 파일 접근 권한 오류를 구분해 안내합니다.
