# Deary Server Git 작업 자동화 운영

`AGENTS.md`는 매 작업의 실행 순서와 권한 경계를 정하고, `docs/conventions/`는 주제별 팀 규칙을 담는다. `.agents/skills/git/`는 이슈·커밋·푸시·PR의 **별도 단계**를 맡는다. `CLAUDE.md`는 `@AGENTS.md`로 같은 안내를 가져오므로 Codex와 Claude가 같은 절차를 따른다. 새 대화에서는 현재 Git·GitHub 상태를 확인해 중단된 단계부터 이어가고, 작업과 관계없는 문서는 읽지 않는다.

## 작업별 실행 경계

| 단계 | 에이전트가 처리할 일 | 사람이 확인할 지점 |
| --- | --- | --- |
| 이슈·브랜치 준비 | 기존 항목을 재사용하고 필요할 때만 이슈 생성과 연결 브랜치 checkout | 구현으로 이어갈지 결정 |
| 구현·검증 | 관련 코드·규칙 확인, 필요한 변경과 검증 수행 | 변경 내용과 검증 결과 확인 |
| 커밋 계획 | 비밀정보 검사, 작은 커밋별 파일·메시지 제시 | 계획 수정, 로컬 커밋 또는 푸시 선택 |
| 커밋 실행 | 승인 뒤 변경이 없으면 계획한 단위만 로컬 커밋 | 커밋만 요청했다면 푸시 여부 결정 |
| 푸시 | 직전 계획이 있으면 승인된 커밋을 만든 뒤, 없으면 기존 로컬 커밋만 현재 작업 브랜치에 일반 푸시 | PR 제출 여부 결정 |
| PR | 기존 PR 재사용 또는 `develop` 대상 PR 생성·갱신, CI 상태 확인 | 리뷰·머지 판단, 서버 톡방 알림 |
| 배포 | `deploy` 대상 PR과 CI 상태 확인 | 운영 반영 결정과 `deploy` 머지 |

각 단계는 실제 상태를 조회한 뒤 한 번만 수행한다. 기존 이슈·연결 브랜치·열린 PR이 있으면 중복 생성하지 않는다. 한 요청에 여러 단계가 포함되어도 가장 앞의 미완료 단계만 수행한다. 다만 커밋 계획을 확인한 다음 요청의 "푸시해줘"는 계획 승인·커밋·푸시를 하나의 연속 단계로 처리한다.

단계별 트리거와 실행 방법은 [deary-issue](../.agents/skills/git/deary-issue/SKILL.md), [deary-commit](../.agents/skills/git/deary-commit/SKILL.md), [deary-push](../.agents/skills/git/deary-push/SKILL.md), [deary-pr](../.agents/skills/git/deary-pr/SKILL.md)를 원본으로 삼는다. 이슈·브랜치·커밋·PR의 이름과 형식은 [git-convention.md](conventions/git-convention.md)에만 정의한다.

## GitHub 자동화

| 파일 | 동작 |
| --- | --- |
| `.github/workflows/auto-label.yml` | 이슈·PR 제목의 `[prefix]` 또는 `prefix:`·`prefix(Class):`로 작업 유형 라벨을, 작성자 GitHub 아이디로 팀원 라벨을 붙인다. 제목이 바뀌면 관리 대상 라벨을 다시 맞춘다. |
| `.github/workflows/pr-check.yml` | `develop`·`deploy` 대상 PR에서 JDK 21로 `./gradlew build`를 실행한다. Testcontainers 테스트가 GitHub 러너의 Docker에서 함께 돈다. |
| `.github/workflows/onpod-deploy.yml` | `deploy` 브랜치에 push(머지)되면 onpod 앱 `deary-api`를 서버에서 빌드해 배포한다(`onpod app update --build`). `deary-api`는 자동 확장(autoscale) 1대 앱이라 새 컨테이너가 준비된 뒤 옛 컨테이너를 내리는 무중단 교체다. 환경변수는 유지되고, 빌드가 실패하면 기존 버전이 계속 서비스된다. 주소는 https://deary-server.onpod.ai 다. |
| `.coderabbit.yaml` | `develop`·`deploy` 대상의 Draft가 아닌 PR을 한국어로 자동 리뷰한다. Markdown과 `docs/`는 리뷰 대상에서 제외한다. |
| `.github/dependabot.yml` | 매주 월요일 09:00(KST)에 Gradle 의존성과 GitHub Actions 버전 업데이트 PR을 기본 브랜치(`develop`)로 연다. minor·patch는 생태계별로 한 PR에 묶고, major는 개별 PR로 연다. 보안 업데이트는 일정과 관계없이 바로 연다. |

- 팀원이 추가되면 `auto-label.yml`의 `authorLabels`와 저장소 라벨을 함께 추가한다.

## Dependabot PR 처리 기준

- Dependabot PR 제목·커밋은 `chore(deps): ...` 형식이며 이슈 번호가 없다. 팀 PR 제목 규칙(`[prefix] #번호 - 설명`)의 예외로 두고 별도 이슈를 만들지 않는다.
- `PR checks`의 `build`가 통과하고 변경 내역(릴리스 노트)에 호환성 문제가 없으면 머지한다. minor·patch 묶음은 빌드 통과를 기준으로, major 업데이트는 릴리스 노트의 호환성 변경을 확인한 뒤 판단한다.
- 빌드가 실패하면 그 PR은 머지하지 않고, 코드 수정이 필요하면 `fix` 이슈를 만들어 일반 작업 흐름으로 처리한다.
- Spring Boot처럼 여러 의존성 버전을 함께 관리하는 플러그인의 major 업데이트는 별도 이슈로 계획한 뒤 진행한다.
- 머지 커밋은 이슈 번호가 없으므로 제목을 `[merge] <PR 제목>`(예: `[merge] chore(deps): bump ...`)으로 쓰고, 본문은 GitHub 기본값(PR 제목)을 그대로 둔다.
- 로컬에만 있는 워크플로 파일을 실제 CI가 실행된 것으로 보고하지 않는다. 로컬 검증 결과와 CI 결과를 PR 본문에 구분해 적는다.
- 구현·로컬 검증이 끝난 PR 제출 요청은 리뷰 가능한 상태로 만들고, 미완료 작업 공유나 사용자의 Draft 요청일 때만 Draft를 사용한다.
- CI 실패나 리뷰 수정 요청은 PR 단계에서 자동으로 코드 수정·커밋·푸시하지 않고 다음 구현 요청으로 다룬다.
- 운영 배포는 `deploy` 머지를 트리거로 `onpod-deploy.yml`이 자동으로 한다. 배포 결과는 Actions 탭에서 확인하고, 문제가 생기면 `onpod app rollback deary-api`로 직전 버전으로 되돌린다. 운영 환경변수(DB·JWT·Supabase 키)는 onpod 앱에 저장돼 있고 저장소에는 두지 않는다.

## 사람이 설정해야 하는 것

- `Deary-App` org에 CodeRabbit GitHub App을 설치하고 이 저장소 접근을 허용한다.
- `develop`·`deploy` Ruleset에 PR 필수(승인 리뷰 0명), `PR checks`의 `build` 통과 필수, 대화 해결 필수, 강제 푸시·삭제 금지를 설정하고 조직 관리자만 우회를 허용한다. 현재 설정은 [Git 규칙의 브랜치 보호](conventions/git-convention.md#브랜치-보호)에 있다.
- 저장소 Secret `ONPOD_TOKEN`에 onpod CI 키(`deary-api` 앱 전용·1년 만료)를 등록한다. 키는 `onpod ci init --app deary-api --branch deploy --set-secret`으로 만들고 등록한다. 만료되면 같은 명령으로 다시 만든다.
- 머지할 때 머지 커밋 메시지를 [Git 규칙의 PR 항목](conventions/git-convention.md#pr) 형식으로 쓰도록 팀에서 맞춘다.

## 무중단 배포

운영 앱 `deary-api`는 onpod 자동 확장(autoscale) 1대 앱이다. 배포·재시작·머신 크기 변경 때 새 컨테이너가 준비된 뒤 옛 컨테이너를 내리므로 끊기지 않는다. 옛 컨테이너는 `server.shutdown: graceful`로 받은 요청을 마저 처리하고(최대 `SHUTDOWN_TIMEOUT`, 기본 20초) 꺼진다.

교체하는 동안 옛 버전과 새 버전이 **같은 DB에서 함께** 돈다. 그래서 다음을 지킨다.

- Flyway migration은 직전 버전 코드가 계속 돌아도 깨지지 않게 쓴다. 테이블·nullable 컬럼 추가와 제약 완화는 한 번에 해도 되고, 컬럼 삭제·이름 변경·NOT NULL 추가는 코드가 먼저 안 쓰게 배포한 뒤 다음 배포에서 바꾼다.
- 스케줄러(AI 교정, 교정 안내 알림, 푸시 결과 확인)가 잠깐 두 컨테이너에서 함께 돈다. 같은 일을 두 번 해도 결과가 같거나 잠금으로 한 번만 처리되게 만든다.
- 서버 메모리에만 두는 값(그룹 코드 시도 횟수 등)은 컨테이너마다 따로 센다.
- DB 연결은 교체 중 잠깐 두 배가 된다. 컨테이너마다 `DB_POOL_SIZE`(기본 5)를 쓴다.

### 단일 팟(`deary-server`)에서 옮기는 절차 (사람이 한 번 실행)

단일 팟을 자동 확장으로 바꾸는 명령은 없어서, 새 앱을 만들고 주소를 옮긴다. 비밀값이 들어가므로 사람이 직접 실행한다.

1. 운영 환경변수 파일을 저장소 밖에 만든다(커밋 금지). **옮길 키는 아래 목록이 아니라 `onpod app env list deary-server`에 나온 키 전부다.** 목록은 빠뜨리기 쉬운 키를 확인하는 용도다.
   - 필수: `SPRING_PROFILES_ACTIVE`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, `APPLE_CLIENT_IDS`, `APPLE_TEAM_ID`, `APPLE_KEY_ID`, `APPLE_PRIVATE_KEY`, `GOOGLE_CLIENT_IDS`, `ADMIN_API_KEY`
   - 운영에서 설정했으면 함께: `AI_CORRECTION_PROVIDER`, `AI_CORRECTION_API_KEY`, `AI_CORRECTION_MODEL` 등 `AI_CORRECTION_*`, `OPENAI_API_KEY`, `MODERATION_*`, `REPORT_WEBHOOK_URL`, `REPORT_ADMIN_URL`, `SENTRY_DSN`, `SENTRY_TRACES_SAMPLE_RATE`, `SWAGGER_ENABLED`, `GROUP_INVITE_URL_BASE`, `PUSH_ENABLED`, `EXPO_ACCESS_TOKEN`, `SUPABASE_*_BUCKET`, `SUPABASE_DOWNLOAD_URL_*`, `JWT_*_EXPIRATION`, `DB_POOL_SIZE`, `SHUTDOWN_TIMEOUT`
   - 값은 onpod에서 보여 주지 않으므로 보관해 둔 값을 쓴다. `JWT_SECRET`이 다르면 기존 로그인이 모두 풀리고, `AI_CORRECTION_*`·`OPENAI_API_KEY`를 빠뜨리면 AI 교정·자동 검수가 조용히 꺼진다.
   - DB는 그때 운영 중인 DB 값을 그대로 쓴다. onpod `deary-db`로 옮기는 작업(#150)을 나중에 하면 그때 `onpod app env set deary-api ...`로 `deary-api`의 DB 값을 바꾼다.
2. 지금 운영 중인 코드(`deploy` 브랜치)로 새 앱을 임시 주소에 띄운다. 운영 반영 PR이 열려 있으면 먼저 머지·배포해 `deploy`를 최신으로 맞춘다.
   ```bash
   onpod app deploy --name deary-api --build . --build-tag deary-api:<deploy 커밋 12자리> --shape autoscale --scale 1-1 --port 8080 --slug deary-api --env-file <1의 파일>
   ```
3. 머신 크기를 지금(standard)과 맞춘다: `onpod app scale deary-api --plan standard`
4. 확인한다: `https://deary-api.onpod.ai/actuator/health`가 `UP`, `onpod app logs deary-api`에 오류가 없는지.
5. 주소를 옮긴다. 두 명령 사이 몇 초 동안 주소가 비므로 사용이 적은 시간에 연달아 실행한다.
   ```bash
   onpod app slug deary-server deary-server-old
   onpod app slug deary-api deary-server
   ```
6. 배포 키를 새 앱용으로 바꾼다: `onpod ci init --app deary-api --branch deploy --set-secret`
7. 이 문서를 바꾼 PR(`onpod-deploy.yml`이 `deary-api`를 배포)을 `develop`·`deploy`에 반영한다. 6보다 먼저 `deploy`에 머지하면 배포가 실패한다.
8. 며칠 문제가 없으면 옛 앱을 정리한다: `onpod app rm deary-server`. 그 전에 문제가 생기면 5를 거꾸로 실행해 주소를 되돌린다.
