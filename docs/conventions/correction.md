# 사람 교정

교정 요청·선점·제출·결과를 바꿀 때 읽는다.

## 상태

| `correction_requests.status` | 뜻 | 화면 표시 (`CorrectionProgress`) |
| --- | --- | --- |
| `OPEN` | 누구나 맡을 수 있음 | `WAITING` (교정 대기 중) |
| `CLAIMED` + `claim_expires_at` 이후 | 맡은 시간이 지남 | `WAITING` |
| `CLAIMED` + 맡은 시간 안 | 한 사람이 교정 중 | `IN_PROGRESS` (교정 중) |
| `COMPLETED` | 교정 1건 완료 | `COMPLETED` |

- 일기를 쓰면 요청이 `OPEN`으로 함께 만들어진다. 일기 하나에 요청 하나, 요청 하나에 교정 하나다(unique 제약).
- 선점 시간은 `CORRECTION_CLAIM_DURATION`(기본 30분)이다. 같은 사람이 맡은 시간 안에 다시 맡아도 시간을 늘리지 않고 기존 만료 시각을 돌려준다.
- 한 사람은 한 번에 일기 하나만 맡는다. 다른 일기를 새로 맡으면 전에 맡던 요청은 `OPEN`으로 풀린다.
- 선점·완료 동시 요청은 `correction_requests.version` 낙관적 잠금과 `corrections.request_id` unique 제약으로 한 건만 성공한다.

## 규칙

- 내 글은 맡을 수 없고(`CORRECTION_OWN_DIARY`), 완료된 요청도 맡을 수 없다.
- 차단 관계(양방향)인 작성자의 일기나 내가 신고한 일기는 맡거나 제출할 수 없고 `DIARY_NOT_FOUND`로 응답한다.
- 제출은 지금 맡고 있는 사람만, 맡은 시간 안에 할 수 있다. 모든 문장에 정확히 한 번씩 응답해야 하고, `changed=true`면 고친 문장이 필요하다. 이유는 선택이다.
- 결과는 일기 작성자만 본다. 결과 화면 진입 시 읽음 처리 API를 호출하고, 홈의 빨간 점은 읽지 않은 교정이 있는지로 정한다.
- 작성자는 교정에 반응(고마워요)을 보낼 수 있고, 처음 보낼 때만 교정자에게 푸시 알림이 간다. 작성자와 교정자가 차단 관계(양방향)면 반응은 저장하되 알림을 보내지 않고, 교정자의 활동 목록과 홈의 확인하지 않은 반응 표시에서도 뺀다.
- 교정자가 탈퇴하면 그 교정은 삭제되고 요청은 `OPEN`으로 돌아간다. 탈퇴자가 맡고 있던 요청도 풀린다. 이 처리는 `WithdrawalService`에서 사용자 삭제 전에 한다.
- 일기를 삭제하면 요청·교정·문장별 교정이 cascade로 함께 삭제된다.
- 교정 보상(우표)은 MVP에 없다.

## AI 교정

- 공급자는 환경변수로 정한다(`AI_CORRECTION_PROVIDER`: `ANTHROPIC`·`OPENAI`·`GEMINI`, `AI_CORRECTION_API_KEY`, `AI_CORRECTION_MODEL`). 공급자나 키가 비어 있으면 AI 교정을 하지 않고, 예약은 설정이 들어올 때까지 남는다. 호출 코드는 `AiCorrectionClient` 하나가 공급자별 요청·응답 형식을 맞춘다.
- 예약: AI 교정이 켜져 있으면(`AI_CORRECTION` 약관 동의) 기록을 쓸 때 `ai_due_at = 작성 시각 + 기다리는 시간`. 끄면 예약을 지우고, 기다리는 시간을 바꾸면 남은 예약을 다시 계산한다. 새로 켜면 앞으로 쓸 기록부터 예약하고, 이미 쓴 기록은 "AI에게 바로 받기"로 받는다.
- `AiCorrectionScheduler`가 1분마다 예약 시각이 지났고, 교정 전이며, 사람이 맡고 있지 않은(또는 맡은 시간이 지난) 요청을 처리한다. 숨긴 기록·정지된 작성자의 기록은 건너뛴다.
- AI가 맡으면 `status = CLAIMED`, `claimed_by = null`, `claim_expires_at = 지금 + AI_CORRECTION_PROCESSING_TIMEOUT`(기본 3분)이다. 이 동안 사람이 교정하기를 누르면 사람이 교정 중일 때와 같이 `CORRECTION_ALREADY_CLAIMED`다. 맡기는 `version` 낙관적 잠금으로 한 번만 성공하고, 외부 호출은 트랜잭션 밖에서 한다. 저장할 때 이미 AI가 맡은 상태가 아니면(사람이 먼저 끝냄) 결과를 버린다.
- 응답은 모든 문장에 정확히 한 번씩 답해야 하고, 아니면 실패로 본다. 코멘트는 기록 언어로 쓴다. 사람 교정 결과 화면처럼 고친 문장과 코멘트만 남기고, 문장별 고친 이유(`reason`)는 비워 둔다. 모국어로 쓴 기록이면 모든 문장을 바꾸지 않고 코멘트만 남긴 채 교정 완료다.
- 실패하면 `AI_CORRECTION_RETRY_DELAY`(기본 1분) 뒤 다시 시도하고, `AI_CORRECTION_MAX_ATTEMPTS`(기본 3번)를 다 쓰면 사람 교정을 기다리는 상태로 돌린다(`ai_failed_at`). 푸시 토큰이 있으면 `AI_CORRECTION_FAILED` 푸시를 보내고, 없으면 홈 응답의 `aiCorrectionFailedDiaryId`로 앱을 열 때 한 번 팝업을 띄운 뒤 확인 API로 기록한다. 내 기록 상세의 `aiCorrectionFailed`가 true면 실패 안내와 다시 받기 버튼을 보여 준다.
- AI 교정(`corrections.ai = true`, `corrector_id = null`)에는 프로필 이동·신고·차단·고마워요가 없고 자동 검수도 하지 않는다. 결과의 교정자는 보는 사람과 관계없이 AI 교정 시점의 AI 이름·사진(`corrections.ai_name`·`ai_image_path`, 그룹 AI 교정이면 그룹 AI, 아니면 작성자의 AI)으로 보인다. `ai_name`이 비어 있는 예전 행만 현재 AI 프로필로 보인다. 교정 도착 푸시에는 저장한 AI 이름을 쓴다.
- 내 AI 프로필(`PUT /users/me/ai-profile`)은 다른 사람에게도 보이므로 저장한 뒤 그룹 AI처럼 이름·직접 입력 말투·사진을 자동 검수하고, 걸리면 숨기지 않고 신고함 대기(`PENDING`, `targetType = AI_PROFILE`, `targetId` = 사용자 ID)에 올린다. 사용자가 직접 신고하는 대상은 아니다. 운영자가 숨김 처리하면 AI 프로필을 기본값(Deary, 기본 사진, 기본 말투)으로 되돌리고, 과거 AI 교정에서도 그 이름(같은 사용자의 AI 교정 중 `ai_name`이 같은 것)을 Deary로 바꾸고 그 사진의 `ai_image_path`를 비운다(그룹 AI 숨김은 같은 그룹의 AI 교정 기준). 되돌리기(REOPEN)로 복구되지 않는다.
- AI 사진을 바꿔도 이전 사진 파일은 과거 AI 교정이 쓰므로 Storage에서 지우지 않고, 회원 탈퇴 때 프로필 폴더와 함께 지운다. 홈의 새 교정 표시에 AI 교정도 포함한다.
- AI에게 바로 받기(`POST /diaries/{diaryId}/ai-correction`): 내 기록이고 교정 전이며 누구도 교정 중이 아니면, AI가 바로 맡고(`ai_requested_at`) 커밋 뒤 따로 교정한다. AI 교정 설정이 꺼져 있어도 받을 수 있다. 서버가 그사이 멈추면 맡은 시간이 지난 뒤 스케줄러가 다시 처리한다.
- 하루 횟수(`AI_CORRECTION_DAILY_LIMIT`, 기본 3번)는 나만 보기 자동 교정, AI에게 바로 받기, 예약 AI 교정을 합친 작성자 기준 수다. AI 교정을 시작할 때 `ai_correction_usages`에 한 행을 남기고, 한국 시간 그날 시작한 행을 센다. 기록을 지워도 행은 남는다(교정 요청에 FK를 두지 않음).
  - 실패 후 다시 시도(`AI_CORRECTION_MAX_ATTEMPTS`)까지 한 번으로 센다. 실패해도 세고, 공급자가 한 번도 응답하지 않고 끝난 AI 교정(연결·HTTP 오류)만 뺀다(`call_count = 0`이고 `ended_at` 있음). 실패한 기록을 바로 받기로 다시 요청하면 새로 센다.
  - 동시에 요청해도 넘지 않도록 사용자 행을 잠그고 센다. 바로 받기가 넘으면 `CORRECTION_AI_DAILY_LIMIT_EXCEEDED`(400), 나만 보기 자동 교정은 교정 없이 저장하고, 예약 AI 교정은 다음 날 0시(한국 시간)로 미룬다. 남은 횟수는 보여 주지 않고 다 썼는지만(`GET /users/me/ai-correction-quota`) 알려 준다.
- 서비스 전체 하루 호출 수(`AI_CORRECTION_SERVICE_DAILY_CALL_LIMIT`, 기본 1000번)는 공급자가 응답한 호출(`call_count` 합)로 센다. 넘으면 그날은 AI 교정을 시작하지 않는다: 바로 받기는 `CORRECTION_AI_SERVICE_DAILY_LIMIT_EXCEEDED`(503), 나만 보기 자동 교정은 교정 없이 저장, 예약 AI 교정과 다시 시도는 다음 날 0시로 미룬다.
- AI 교정 한 번의 최대 출력 토큰은 `AI_CORRECTION_MAX_OUTPUT_TOKENS`(기본 4000)이고 세 공급자 모두에 보낸다.
- "교정이 아직 없어요" 알림(`AI_NUDGE`, `AiNudgeScheduler` 10분마다): AI 교정이 꺼져 있고 푸시 토큰이 하나라도 있는 사람의 기록이 하루 동안 교정을 못 받으면 보낸다. 사람당 한 번(`ai_correction_settings.nudge_sent_at`)이고, 하루 전~이틀 전에 쓴 기록만 봐서 오래전 기록으로 뒤늦게 보내지 않는다. 알림 data는 `type=AI_NUDGE`, `diaryId`. 앱은 [이번만]이면 AI에게 바로 받기를, [계속 받기]면 AI 교정을 켜고 그 기록의 AI에게 바로 받기를 함께 호출한다.

## 공개 범위

- `diaries.is_public`(전체 공개)과 `diary_groups`(공개한 그룹, 여러 개)로 정한다. 둘 다 없으면 나만 보기다. 업데이트 전 기록은 전체 공개다. 나만 보기도 하루 1개 제한에 포함된다. 기록 작성 요청의 `isPublic`을 비우면 전체 공개다.
- 보기 권한은 `Diary.isVisibleTo`(보는 사람의 그룹은 `DiaryVisibilityService`가 채움) 한 곳에서 정한다: 작성자이거나, 숨김·정지가 아니면서 전체 공개이거나 내가 멤버인 그룹에 공개됨. 목록 조회(`DiaryRepository`)도 같은 조건(탐색 전체 탭·사용자 공개 기록은 `d.isPublic = true`, 그룹 탭은 그 그룹)을 쓰고, 차단·내가 신고한 기록은 호출하는 쪽에서 뺀다. 탐색·공개 상세·사용자 공개 기록 목록·교정 선점·제출·신고가 이 판단을 거친다.
- 나만 보기는 사람 교정 없이 AI가 바로 교정한다(AI 교정 설정과 상관없이, 하루 횟수 안에서). 자동 검수는 하지 않고, 전체 공개로 바꿀 때 검사한다. 예약 AI 교정은 전체 공개·그룹 공개 기록, "교정이 아직 없어요" 알림은 전체 공개 기록만 대상이다.
- 공개 범위 바꾸기(`PATCH /diaries/{diaryId}/audience`, `{ isPublic, groupIds }`): 교정하던 사람이 더 볼 수 없으면 맡은 교정을 푼다. 그 사람이 선점·제출하면 `CORRECTION_AUDIENCE_CHANGED`(409)이고, 앱은 "작성자가 공개 범위를 바꿔서 교정이 취소됐어요" 팝업 뒤 이전 화면으로 간다. 나만 보기로 바꾸면 예약 AI 교정을 지우고 교정 전이면 AI가 바로 교정하며, 공개(전체·그룹)로 바꾸면 예약을 다시 계산하고 교정 요청이 다시 열린다. 나만 보기에서 공개로 바꿀 때만 자동 검수를 한다. AI가 교정 중이면 그대로 둔다.
- 이미 교정한 사람이 더 볼 수 없게 되면 내 첨삭 활동에서 `locked = true`(작성자·날짜만, 본문 앞부분·코멘트는 null)로 보인다.
