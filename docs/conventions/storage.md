# 사진 저장소 (Supabase Storage)

사진 업로드·조회·삭제를 다룰 때 읽는다.

## 흐름

1. 앱이 업로드 URL 발급 API를 호출하면 서버가 저장 경로를 정하고 Supabase Storage의 서명된 업로드 URL을 받아 `path`, `uploadUrl`로 돌려준다.
2. 앱은 `uploadUrl`로 파일을 직접 올린다(`PUT`, 파일 본문, `Content-Type` 지정). 파일은 서버를 거치지 않는다.
3. 앱이 저장 API(프로필 저장 등)에 `path`를 보내면 서버는 그 경로가 요청한 사용자 것인지 확인한 뒤 저장한다. 그룹 AI 사진은 그룹장만 업로드 URL을 받고(`POST /uploads/groups/{groupId}/ai-image`), 저장할 때 그 그룹 폴더 경로이거나 이미 저장된 경로인지 확인한다.
4. 조회 응답에는 보기용 URL을 함께 내려준다.

## 경로와 버킷

| 용도 | 버킷 (환경변수) | 경로 | 보기 URL |
| --- | --- | --- | --- |
| 프로필 사진·내 AI 사진 | `SUPABASE_PROFILE_BUCKET` (기본 `avatars`, 공개 버킷) | `profiles/{userId}/{UUID}` | 공개 URL |
| 그룹 AI 사진 | `SUPABASE_PROFILE_BUCKET` | `groups/{groupId}/{UUID}` | 공개 URL |
| 일기 사진 | `SUPABASE_DIARY_BUCKET` (기본 `diary-images`, 비공개 버킷) | `diaries/{userId}/{UUID}` | 서명된 URL (`SUPABASE_DOWNLOAD_URL_EXPIRATION`, 기본 24시간). 여러 장은 한 번의 요청으로 서명한다. 같은 사진에는 `SUPABASE_DOWNLOAD_URL_REUSE`(기본 12시간) 동안 서버 메모리에 보관한 같은 URL을 돌려줘 앱 이미지 캐시와 CDN이 재사용하게 한다 |

- 경로는 서버가 만들고, 클라이언트가 보낸 경로는 `StoragePathPolicy`로 소유자 폴더와 형식을 확인한다. 다른 사용자 폴더나 `..`가 들어간 경로는 거절한다.
- 파일 크기·형식 제한은 Supabase 버킷 설정(허용 MIME, 최대 크기)으로 건다.
- 일기 사진은 앱이 쓸 때 고른 모양(`ROUNDED`, `SQUARE`, `CIRCLE`, `PORTRAIT`, `LANDSCAPE`, `HEART`)의 비율에 맞게 잘라 올리고, 동그라미·하트 같은 틀은 앱이 씌운다. 서버는 사진을 깎지 않고 사진마다 모양(`diary_photos.shape`)만 저장해 일기 조회 응답(`DiaryPhotoResponse.shape`)으로 돌려준다. 1:1 모양은 비율로 구별할 수 없어서다. 예전 사진과 모양을 보내지 않은 예전 앱의 사진은 null이고, 앱이 비율로 추측한다. 목록·달력의 작은 사진은 모양과 상관없다.
- 일기를 삭제하면 그 일기의 사진 파일을 삭제하고, 회원탈퇴 시 사용자 폴더(`profiles/`, `diaries/`)의 파일을 삭제한다. 그룹 폴더(`groups/`)는 그룹장이 탈퇴하거나 그룹이 삭제돼도 과거 그룹 AI 교정이 쓰므로 지우지 않는다. 삭제 실패는 로그만 남기고 탈퇴는 계속 진행한다.

## 설정과 보안

- `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`는 환경변수로만 받는다. 서비스 관리자 키는 서버에만 두고 앱·로그·응답에 내보내지 않는다.
- 설정이 비어 있으면 업로드 URL 발급은 `STORAGE_UNAVAILABLE`(503)로 응답하고, 보기 URL은 `null`이다.
- Storage 요청 실패 로그에는 URL·토큰을 남기지 않고 동작 이름과 예외 종류만 남긴다.
