# 별볼일 API

별볼일 백엔드가 제공하는 HTTP API를 클라이언트 쪽에서 보는 문서다. 웹과 모바일 앱을 만드는 사람, 그리고 그 일을 돕는
코드 생성 도구와 AI 에이전트가 함께 읽는다고 보고 썼다.

여기 적힌 요청과 응답은 2026-11-24에 통합 테스트와 운영 서버 응답으로 확인한 것이다. 타입과 필드 목록은 OpenAPI 스펙이
가장 정확하고, 이 문서는 스펙에 드러나지 않는 것을 맡는다. 공통 응답 형식, 인증 흐름, 오류가 어떤 모양으로 오는지,
값이 빠지는 조건 같은 것들이다. 도구에 맡길 때는 이 문서와 OpenAPI JSON을 함께 넣는다.

| | |
|---|---|
| 운영 주소 | `https://api.byeolbolil.com` |
| 로컬 주소 | `http://localhost:8080` |
| OpenAPI JSON | [`https://api.byeolbolil.com/v3/api-docs`](https://api.byeolbolil.com/v3/api-docs) |
| Swagger UI | [`https://api.byeolbolil.com/swagger-ui/index.html`](https://api.byeolbolil.com/swagger-ui/index.html) |

운영 서버는 `dev` 브랜치에 push될 때마다 다시 배포되므로 위 OpenAPI JSON은 늘 지금 돌고 있는 코드의 스펙이다.
배포하는 동안 1분쯤 응답이 끊긴다.

## 목차

1. [기본 규칙](#1-기본-규칙)
2. [공통 응답 형식](#2-공통-응답-형식)
3. [오류](#3-오류)
4. [인증](#4-인증)
5. [엔드포인트 요약](#5-엔드포인트-요약)
6. [밤 추천](#6-밤-추천)
7. [관측지](#7-관측지)
8. [지명 검색](#8-지명-검색)
9. [구름 지도](#9-구름-지도)
10. [북마크](#10-북마크)
11. [회원](#11-회원)
12. [인증 엔드포인트](#12-인증-엔드포인트)
13. [알려진 한계](#13-알려진-한계)
14. [문서를 고칠 때](#14-문서를-고칠-때)
15. [좋은 밤 알림](#15-좋은-밤-알림)
16. [MCP 서버](#16-mcp-서버)
17. [방문과 도구 호출 세기](#17-방문과-도구-호출-세기)
18. [제공자의 연결 해제 알림](#18-제공자의-연결-해제-알림)
19. [밤 계획과 피드백](#19-밤-계획과-피드백)

## 1. 기본 규칙

- 모든 경로는 `/api/v1`로 시작한다.
- 요청과 응답 본문은 UTF-8 JSON이다. 본문이 있는 요청에는 `Content-Type: application/json`을 붙인다. 빠지면 415다.
- 조회 조건은 쿼리 문자열로 보낸다. `GET` 요청에 본문을 쓰는 API는 없다.
- 날짜는 `yyyy-MM-dd`, 시각은 `HH:mm`이다. 응답의 시점 값은 한국 시간 오프셋이 붙은 ISO 8601 문자열이다
  (`2026-11-24T22:00:00+09:00`). 서버는 한국 시간만 쓴다.
- 좌표의 쿼리 이름은 `lat`, `lon`이다. 응답과 북마크 본문에서는 `latitude`, `longitude`다.
- 지원하는 좌표는 한국 둘레(위도 32.904~38.696, 경도 124.504~130.996)뿐이다. 이 밖의 좌표를 받는 API는
  모두 400과 "지금은 한국 안의 위치만 볼 수 있어요."로 답한다. 한 좌표의 하늘 밝기(`/recommendations/sky`)만은
  세계 어디든 답한다. 위도 -90~90, 경도 -180~180을 벗어난 값은 이 오류가 아니라 입력 검증 400이다. 자세한 목록은 [도메인 오류 목록](#도메인-오류-목록)을 본다.
- 로그인이 필요한 API에는 `Authorization: Bearer {accessToken}` 헤더를 붙인다.
- 호출 횟수 제한은 없다. 다만 서버가 메모리 1GB짜리 한 대라서, 화면 하나에 필요한 만큼만 부른다.
- 웹 브라우저에서 직접 부를 수 있는 출처는 `https://www.byeolbolil.com`, `https://api.byeolbolil.com`,
  `http://localhost:3000`, `http://localhost:8080`이다. 옛 도메인 `byeolbolil.xyz`의 두 주소도 아직 받는다. 네이티브 앱은 CORS와 상관없다.

## 2. 공통 응답 형식

Swagger 경로를 뺀 모든 응답은 같은 봉투에 담겨 온다.

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": { "memberId": 1, "nickname": "별지기" }
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `success` | boolean | 성공이면 `true` |
| `status` | number | HTTP 상태 코드와 같은 값 |
| `message` | string | 사람이 읽는 문장. 성공일 때는 늘 위 문구다 |
| `data` | any | 엔드포인트마다 다른 본문. 없으면 키 자체가 빠진다 |

클라이언트는 `data`만 꺼내 쓰면 된다. 목록을 주는 API는 `data`가 배열이다.

돌려줄 것이 없는 성공(로그아웃, 북마크 삭제)은 `data` 없이 온다.

```json
{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다." }
```

성공은 200이다. 계획 만들기, 계획의 피드백 남기기, 의견 보내기만 201이다([19장](#19-밤-계획과-피드백)). 204는 쓰지 않는다.

OpenAPI 스펙에는 이 봉투가 나오지 않는다. 스펙의 응답 스키마는 `data` 안쪽만 그린다. 스펙으로 클라이언트 코드를
생성했다면 응답에서 봉투를 벗겨 `data`를 넘겨주는 단계를 한 곳에 둔다. 오류 응답의 모양도 스펙에는 없으므로
이 문서의 [3장](#3-오류)을 따른다.

`data` 안에서 값이 없는 필드는 키가 빠지기도 하고 `null`로 오기도 한다. 어느 쪽인지는 필드 표에 적어 두었고,
클라이언트는 두 경우를 같은 것으로 다루면 된다.

## 3. 오류

오류도 같은 봉투에 담기고 `success`가 `false`다. 모양은 세 가지다.

도메인 오류는 `message`만 있다.

```json
{ "success": false, "status": 409, "message": "이미 가입한 이메일입니다." }
```

입력 검증 실패는 400이고 `data`에 이름별 사유가 담긴다.

```json
{
  "success": false,
  "status": 400,
  "message": "유효성 검사에 실패하였습니다.",
  "data": {
    "radius": "반경은 10km 이상이어야 합니다."
  }
}
```

`data`의 키는 보통 요청 필드나 쿼리 이름이다. 경로 변수의 형식이 틀리면 그 변수 이름이 키가 된다
(`bookmarkId`, `date`). 여러 값을 함께 보는 검증은 필드 이름이 아닌 키로 온다.

| 키 | 뜻 |
|---|---|
| `originComplete` | 밤 추천에서 `lat`과 `lon` 가운데 하나만 보냈다 |
| `spotValid` | `SPOT` 북마크에 `spotId`가 없다 |
| `customValid` | `CUSTOM` 북마크에 좌표가 없다 |

형식을 바꾸지 못한 값의 사유는 "입력 형식이 올바르지 않습니다."다.

경로나 메서드가 틀린 경우처럼 프레임워크가 걸러 낸 오류는 `message`가 영어일 수 있다.

```json
{ "success": false, "status": 405, "message": "Method 'POST' is not supported." }
```

컨트롤러에 닿기 전에 필터나 서버에서 난 오류도 같은 봉투에 담기고, 그 상태 코드를 그대로 쓴다. `message`는 상태별로 정해 둔
문구("잘못된 요청입니다.", "서버 오류가 발생했습니다." 등)이고 예외 문구는 싣지 않는다. 로그인이 필요 없는 API에서 이런 오류가
401로 바뀌어 나가지 않는다.

### 상태 코드

| 상태 | 뜻 | 클라이언트가 할 일 |
|---|---|---|
| 400 | 입력이 틀렸다 | `data`가 있으면 필드별로, 없으면 `message`를 보여 준다 |
| 401 | 토큰이 없거나 통하지 않는다. 로그인에서는 이메일이나 비밀번호가 틀렸다 | [4.3](#43-401을-받았을-때)을 따른다 |
| 403 | 로그인은 했지만 내 것이 아니다 | 재발급하지 않는다 |
| 404 | 경로나 대상이 없다 | |
| 405, 415 | 메서드나 `Content-Type`이 틀렸다 | 클라이언트 코드의 버그다 |
| 409 | 이미 있는 것과 겹친다 | 이미 가입된 이메일, 이미 저장한 명소 |
| 429 | 지명 검색 요청이 몰렸다. 의견 보내기에서는 한 시간 상한을 넘겼다 | 지명 검색은 1초쯤 뒤에 다시 보낸다 |
| 500 | 서버 오류 | `message`에 내부 예외 문구가 실릴 수 있으니 그대로 보여 주지 않는다 |
| 503 | 날씨 예보나 지명 데이터를 받지 못했다 | 잠시 뒤 다시 시도한다 |

### 오류를 구분하는 법

오류 응답에는 기계가 읽는 코드가 없다. 상태 코드와 어느 요청이었는지로 구분하고, `message`는 화면에 보여 주는
용도로만 쓴다. `message` 문자열에 조건을 걸지 않는다. 문구를 따로 정하지 않은 검증 사유는 요청의
`Accept-Language`에 따라 언어가 바뀐다. 같은 요청에 `ko-KR`이면 "공백일 수 없습니다", `en-US`면
"must not be blank"가 온다. 한국어 문구를 받으려면 `Accept-Language: ko-KR`을 보낸다.

### 도메인 오류 목록

| 상태 | `message` | 나오는 곳 |
|---|---|---|
| 400 | 오늘 밤부터 7일 안의 밤만 볼 수 있어요. | 날짜별 밤 추천 |
| 400 | 지금은 한국 안의 위치만 볼 수 있어요. | 지원 범위(한국 둘레) 밖의 좌표를 보낸 API. 한 위치의 이번 주 밤, 달력, 좌표의 지역 이름, `CUSTOM` 북마크 추가, 좌표에 후기 남기기, 후기 고치기(옮길 때). 밤 추천, 밤마다 등급의 출발지와 천문 현상의 위치는 막지 않고 보내지 않은 것으로 본다 |
| 400 | 명소 ID나 위도와 경도를 보내야 합니다. | 한 장소의 이번 주 밤 |
| 400 | 이 위치는 하늘 밝기 자료가 없어요. | 한 좌표의 하늘 밝기. 세계 자료가 없는 곳(위도 80도 이북, 70도 이남, 조각이 없는 바다) |
| 400 | 북마크 종류와 보낸 값이 맞지 않습니다. | 북마크 추가. `CUSTOM`에 `address`가 없을 때 |
| 400 | 요청 본문을 읽을 수 없습니다. | 본문이 JSON이 아니거나 enum에 없는 값을 보냈을 때 |
| 400 | 요청 파라미터를 읽을 수 없습니다. 값은 UTF-8로 퍼센트 인코딩해야 합니다. | 모든 API. 쿼리의 퍼센트 인코딩이 UTF-8로 풀리지 않을 때(예: `%BF%C0`). API가 읽지 않는 이름이어도, 로그인이 필요한 API에 토큰 없이 와도 401보다 먼저 이 400이다 |
| 400 | 인증 코드가 맞지 않습니다. | 회원가입 |
| 400 | 인증 코드를 다시 받아 주세요. | 회원가입. 코드가 없거나 지났거나 다섯 번 틀렸을 때 |
| 400 | 닉네임은 2~16자의 한글, 영문, 숫자, 밑줄로 쓰고 낱말 사이에는 공백을 하나만 둘 수 있습니다. | 회원가입, 닉네임 수정, 닉네임 중복 검사 |
| 400 | 아직 오지 않은 밤에는 후기를 남길 수 없습니다. | 관측 후기 남기기, 좌표에 후기 남기기 |
| 400 | 후기는 열린 관측지에만 남길 수 있습니다. | 관측 후기. 체험 시설이나 목록에서 뺀 명소일 때 |
| 400 | 명소 후기의 위치는 바꿀 수 없습니다. | 후기 고치기. 명소 후기에 `latitude`, `longitude`, `locationPublic`을 보냈을 때 |
| 400 | spotId나 lat, lon 가운데 하나로 중심을 정해 주세요. | 근처 후기 |
| 400 | spotIds는 명소 번호를 쉼표로 구분해 1개에서 50개까지 보내 주세요. | 명소별 최근 사진 |
| 400 | 지원하지 않는 푸시 서비스입니다. | 푸시 구독 등록. `endpoint`가 FCM, Mozilla, Apple, WNS의 `https` 주소가 아닐 때 |
| 400 | 구독 키가 올바르지 않습니다. | 푸시 구독 등록. `p256dh`가 P-256 공개키가 아니거나 `auth`가 16바이트가 아닐 때 |
| 400 | 알림 기준은 GOOD이나 STRONG이어야 합니다. | 알림 설정 바꾸기 |
| 400 | 사진은 JPEG, 영상은 MP4나 MOV만 올릴 수 있어요. | 사진 업로드 주소 받기 |
| 400 | 사진은 한 장 3MB, 영상은 50MB까지 올릴 수 있어요. | 사진 업로드 주소 받기. 작은 사진이 512KB를 넘을 때도 |
| 400 | 영상은 30초까지 올릴 수 있어요. | 사진 업로드 주소 받기. 영상에 `durationSeconds`가 없을 때도 |
| 400 | 후기 하나에 사진과 영상은 합쳐서 20개까지예요. | 사진 업로드 주소 받기 |
| 400 | 파일이 아직 올라가지 않았어요. | 올렸다고 알리기. 다시 알릴 수 있다 |
| 400 | 올린 파일의 크기나 형식이 맞지 않아요. 다시 올려 주세요. | 올렸다고 알리기. 그 자리는 지워진다 |
| 400 | 내가 올린 사진은 신고할 수 없어요. | 신고 |
| 400 | 장비는 20개까지 저장할 수 있어요. | 장비 묶음 만들기 |
| 401 | 인증이 필요합니다. | 로그인이 필요한 모든 API |
| 401 | 이메일이나 비밀번호가 맞지 않습니다. | 로그인 |
| 401 | Refresh Token이 올바르지 않습니다. | 재발급 |
| 403 | 다른 사람의 북마크입니다. | 북마크 수정, 삭제 |
| 403 | 관리자만 할 수 있습니다. | 닉네임 초기화, 가려진 사진 관리, 이용 집계 |
| 403 | 다른 사람의 구독입니다. | 푸시 구독 지우기 |
| 403 | 다른 사람이 올린 사진이에요. | 올렸다고 알리기, 사진 지우기 |
| 403 | 다른 사람의 장비예요. | 장비 묶음 고치기와 지우기, 사진 업로드 주소 받기 |
| 403 | 다른 사람의 후기입니다. | 후기 ID로 고치기와 지우기, 후기 ID로 사진 업로드 주소 받기 |
| 404 | 요청한 경로를 찾을 수 없습니다. | 없는 경로 |
| 404 | 없는 북마크입니다. | 북마크 수정, 삭제 |
| 404 | 없는 명소입니다. | 북마크 추가, 한 장소의 이번 주 밤, 관측 후기. 목록에서 뺀 명소도 같다 |
| 404 | 그날 밤에 남긴 후기가 없습니다. | 관측 후기 지우기, 사진 업로드 주소 받기 |
| 404 | 없는 후기입니다. | 후기 하나, 후기 ID로 고치기와 지우기, 후기 ID로 사진 업로드 주소 받기 |
| 404 | 없는 사진이나 영상이에요. | 올렸다고 알리기, 사진 지우기, 신고(이미 가려졌거나 아직 올리는 중일 때도) |
| 404 | 없는 장비예요. | 장비 묶음 고치기와 지우기, 사진 업로드 주소 받기 |
| 404 | 없는 회원입니다. | 토큰의 회원이 지워졌을 때 |
| 409 | 이미 가입한 이메일입니다. | 회원가입 |
| 409 | 이미 쓰는 닉네임입니다. | 회원가입, 닉네임 수정 |
| 409 | 이미 북마크한 명소입니다. | 북마크 추가. 같은 명소, 또는 50m 안에 이미 저장한 `CUSTOM` |
| 409 | 이미 신고한 사진이에요. | 신고 |
| 429 | 지명 검색 요청이 많습니다. 잠시 뒤에 다시 시도해 주세요. | 지명 검색 |
| 429 | 인증 코드는 1분에 한 번 받을 수 있습니다. | 가입 인증 코드 받기 |
| 429 | 오늘은 인증 코드를 더 받을 수 없습니다. 내일 다시 시도해 주세요. | 가입 인증 코드 받기, 비밀번호 재설정 코드 받기 |
| 429 | 로그인을 여러 번 실패했습니다. 15분 뒤에 다시 시도해 주세요. | 로그인 |
| 429 | 사진은 하루 60장까지 올릴 수 있어요. | 사진 업로드 주소 받기 |
| 429 | 영상은 하루 5개까지 올릴 수 있어요. | 사진 업로드 주소 받기 |
| 429 | 좌표 후기는 하루 10개까지 남길 수 있습니다. | 좌표에 후기 남기기 |
| 503 | 날씨 예보를 불러오지 못했어요. 잠시 뒤에 다시 시도해 주세요. | 예보를 쓰는 API |
| 503 | 인증 메일을 보내지 못했습니다. 잠시 뒤에 다시 시도해 주세요. | 가입 인증 코드 받기 |
| 503 | 지명 검색을 지금 쓸 수 없습니다. 잠시 뒤에 다시 시도해 주세요. | 지명 검색 |
| 503 | 지금은 알림을 보낼 수 없습니다. | 푸시 공개키, 구독 등록과 지우기. 서버에 VAPID 키가 없을 때 |
| 503 | 지금은 사진을 올릴 수 없어요. | 사진 업로드 주소 받기. 서버에 저장소 설정이 없을 때 |
| 503 | 하늘 밝기를 불러오지 못했어요. 잠시 뒤에 다시 시도해 주세요. | 한 좌표의 하늘 밝기. 한국 밖 자료를 받지 못했거나 서버가 1분에 받는 양을 넘겼을 때 |
| 400 | 오늘 밤부터 7일 안의 밤만 정할 수 있어요. | 계획 만들기와 고치기 |
| 400 | 명소 ID나 위도, 경도, 이름 가운데 한 가지로 장소를 정해 주세요. | 계획 만들기와 고치기. 두 가지를 함께 보냈거나 좌표의 셋 가운데 빠진 것이 있을 때 |
| 400 | 그날 밤이 시작된 뒤에 남길 수 있어요. | 계획의 피드백 남기기. 계획한 날 18:00 전 |
| 400 | 다녀왔다면 앱과 같았는지 골라 주세요. | 계획의 피드백 남기기 |
| 400 | 앱과 달랐던 점을 하나 이상 골라 주세요. | 계획의 피드백 남기기 |
| 400 | 가지 않은 까닭을 골라 주세요. | 계획의 피드백 남기기 |
| 400 | 다녀왔는지와 고른 답이 맞지 않아요. | 계획의 피드백 남기기. 다녀왔는데 `missedReason`을, 가지 않았는데 `matched`나 `reasons`를, 같았는데 `reasons`를 보냈을 때 |
| 403 | 다른 사람의 계획이에요. | 계획 하나, 고치기, 취소, 피드백 |
| 403 | 관리자만 할 수 있습니다. | 피드백 목록 |
| 404 | 없는 계획이에요. | 계획 하나, 고치기, 취소, 피드백. 취소한 계획도 같다 |
| 409 | 이날 밤에는 이미 계획이 있어요. | 계획 만들기, 날짜 바꾸기 |
| 409 | 이 계획의 피드백은 이미 남겼어요. | 계획의 피드백 남기기 |
| 429 | 의견을 너무 자주 보냈어요. 잠시 뒤에 다시 시도해 주세요. | 의견 보내기 |

## 4. 인증

### 4.1 토큰

| | 액세스 토큰 | 리프레시 토큰 |
|---|---|---|
| 수명 | 15분 | 14일 |
| 받는 곳 | 응답 본문의 `data.accessToken` | 응답의 `Set-Cookie` 헤더, 쿠키 이름 `refresh_token` |
| 보내는 곳 | `Authorization: Bearer {토큰}` | 쿠키. 또는 `Authorization-Refresh: Bearer {토큰}` 헤더 |
| 쓰는 곳 | 로그인이 필요한 모든 API | `POST /api/v1/auth/reissue`, `POST /api/v1/auth/logout` |

둘 다 JWT지만 서로 바꿔 쓸 수 없다. 리프레시 토큰을 `Authorization` 헤더에 넣으면 401이다.

리프레시 토큰 쿠키는 이렇게 내려간다.

```
Set-Cookie: refresh_token=eyJ...; Path=/; Max-Age=1209600; Secure; HttpOnly; SameSite=None
```

- 웹은 요청에 쿠키를 싣도록 설정한다(`fetch`의 `credentials: "include"`, axios의 `withCredentials: true`).
  `HttpOnly`라 스크립트에서 값을 읽을 수 없고, 읽을 필요도 없다.
- 네이티브 앱은 둘 가운데 하나를 고른다. HTTP 클라이언트의 쿠키 저장소를 켜 두면 웹과 똑같이 동작한다.
  쿠키 저장소를 쓰지 않으려면 `Set-Cookie` 헤더에서 `refresh_token` 값을 꺼내 안전한 저장소에 두고,
  재발급과 로그아웃 때 `Authorization-Refresh: Bearer {값}` 헤더로 보낸다. 쿠키와 헤더가 함께 오면 쿠키를 쓴다.
- `Secure` 쿠키라 로컬 서버를 `http`로 띄우면 브라우저에 따라 저장되지 않을 수 있다.

### 4.2 흐름

1. `POST /api/v1/auth/register` 또는 `POST /api/v1/auth/login`으로 두 토큰을 받는다.
2. 액세스 토큰을 `Authorization` 헤더에 넣어 API를 부른다.
3. 액세스 토큰이 끝나면 `POST /api/v1/auth/reissue`로 두 토큰을 새로 받는다.
4. `POST /api/v1/auth/logout`으로 리프레시 토큰을 없앤다. 액세스 토큰은 클라이언트가 지운다.

리프레시 토큰은 한 번 쓰면 폐기되고 새것이 온다. 폐기된 토큰으로 다시 재발급하면 401이다. 그래서 재발급은 한 번에
하나만 보내야 한다. 여러 요청이 동시에 401을 받았다면 첫 요청만 재발급을 보내고 나머지는 그 결과를 기다렸다가
새 액세스 토큰으로 다시 보낸다.

로그아웃해도 이미 받은 액세스 토큰은 남은 수명(길어야 15분) 동안 통한다.

### 4.3 401을 받았을 때

- 로그인이 필요한 API가 401이면 재발급을 한 번 하고 원래 요청을 다시 보낸다.
- 재발급이 401이면 로그인이 풀린 것이다. 저장한 토큰을 지우고 로그인 화면으로 보낸다.
- `POST /api/v1/auth/login`의 401은 이메일이나 비밀번호가 틀렸다는 뜻이다. 재발급하지 않는다.
- 토큰이 없을 때, 깨졌을 때, 만료됐을 때의 401은 서로 구분되지 않는다. 모두 "인증이 필요합니다."다.

### 4.4 로그인이 선택인 API

밤 추천은 로그인하지 않아도 쓸 수 있고, 로그인하면 내 장소까지 함께 본다. 이런 API는 만료되거나 깨진 토큰이 붙어
와도 401을 주지 않고 로그인하지 않은 요청으로 처리한다. 응답은 200인데 내 장소만 빠진다.

로그인한 상태에서 이 API를 부를 때는 액세스 토큰의 만료 시각(JWT의 `exp`)을 먼저 보고, 지났거나 곧 지나면
재발급한 뒤에 부른다.

### 4.5 소셜 로그인

카카오, 구글, 네이버 로그인은 브라우저 리다이렉트로만 동작한다.

1. 브라우저를 `https://api.byeolbolil.com/oauth2/authorization/{kakao|google|naver}`로 보낸다.
2. 로그인에 성공하면 서버가 `refresh_token` 쿠키를 심고 `https://www.byeolbolil.com/oauth/callback`으로 돌려보낸다.
   방금 가입한 사람이면 `?welcome=1`이 붙는다.
3. 그 페이지에서 `POST /api/v1/auth/reissue`를 불러 액세스 토큰을 받는다.

소셜 가입은 제공자가 준 이름을 닉네임으로 쓰지 않는다. `별지기4821`처럼 "별지기"와 숫자 네 자리로 된, 아무도 쓰지 않는
기본 닉네임으로 가입한다. `welcome=1`을 받으면 첫 화면에서 닉네임을 정하게 한다(`PATCH /api/v1/members/me`).

로그인에 실패하면 `https://www.byeolbolil.com/login?error=oauth`로 돌려보낸다.

돌아가는 주소가 웹 프론트로 고정돼 있어 네이티브 앱에서는 쓸 수 없다. 앱에서 소셜 로그인을 하려면 서버에 앱용
흐름을 추가해야 한다. 소셜 로그인으로만 가입한 회원은 비밀번호가 없어 이메일 로그인이 되지 않는다.

## 5. 엔드포인트 요약

인증 열의 "필요"는 액세스 토큰이 있어야 한다는 뜻이고, "선택"은 [4.4](#44-로그인이-선택인-api)의 방식이다.

| 메서드 | 경로 | 인증 | 설명 |
|---|---|---|---|
| GET | `/api/v1/recommendations/tonight` | 선택 | 오늘 밤 장소별 추천 |
| GET | `/api/v1/recommendations/nights/{date}` | 선택 | 날짜별 밤 추천 |
| GET | `/api/v1/recommendations/nights` | 선택 | 7일의 밤마다 가장 좋은 등급 |
| GET | `/api/v1/recommendations/week` | 없음 | 한 위치의 이번 주 밤 |
| GET | `/api/v1/recommendations/week/mine` | 선택 | 저장한 장소들의 이번 주 밤 |
| GET | `/api/v1/recommendations/sky` | 없음 | 한 좌표의 하늘 밝기 |
| GET | `/api/v1/recommendations/darker` | 없음 | 한 좌표보다 어두운 가까운 곳 (실험) |
| GET | `/api/v1/recommendations/moon` | 없음 | 한 좌표의 6주 달력 |
| GET | `/api/v1/recommendations/events` | 없음 | 다가오는 유성우와 월식 |
| GET | `/api/v1/spots` | 없음 | 관측지와 천문대 목록 |
| GET | `/api/v1/spots/{spotId}/reports` | 선택 | 명소의 관측 후기 |
| GET | `/api/v1/members/{memberId}/profile` | 없음 | 회원의 달, 다녀온 밤, 사진 수와 후기 한 쪽 |
| PUT | `/api/v1/spots/{spotId}/reports/{nightDate}` | 필요 | 관측 후기 남기기와 고쳐 쓰기 |
| DELETE | `/api/v1/spots/{spotId}/reports/{nightDate}` | 필요 | 내 관측 후기 지우기 |
| POST | `/api/v1/spots/{spotId}/reports/{nightDate}/media` | 필요 | 후기에 붙일 사진이나 영상의 업로드 주소 받기 |
| POST | `/api/v1/reports` | 필요 | 좌표에 후기 남기기 |
| GET | `/api/v1/reports/{reportId}` | 선택 | 후기 하나 |
| PUT | `/api/v1/reports/{reportId}` | 필요 | 내 후기 고치기 |
| DELETE | `/api/v1/reports/{reportId}` | 필요 | 내 후기 지우기 |
| POST | `/api/v1/reports/{reportId}/media` | 필요 | 후기 ID로 사진이나 영상의 업로드 주소 받기 |
| GET | `/api/v1/reports/nearby` | 선택 | 근처 후기 |
| GET | `/api/v1/reports/recent` | 선택 | 전국 최근 후기 |
| GET | `/api/v1/reports/photos/summary` | 없음 | 여러 명소의 최근 사진과 수 |
| GET | `/api/v1/reports/map` | 없음 | 지도의 후기 레이어 |
| POST | `/api/v1/media/{mediaId}/complete` | 필요 | 올렸다고 알리기 |
| DELETE | `/api/v1/media/{mediaId}` | 필요 | 내 사진이나 영상 지우기 |
| POST | `/api/v1/media/{mediaId}/flags` | 필요 | 사진이나 영상 신고 |
| GET | `/api/v1/geocode/search` | 없음 | 이름으로 장소 찾기 |
| GET | `/api/v1/geocode/reverse` | 없음 | 좌표의 지역 이름 |
| GET | `/api/v1/clouds/nights/{date}` | 없음 | 하룻밤의 구름 격자 |
| GET | `/api/v1/bookmarks` | 필요 | 내 북마크 목록 |
| POST | `/api/v1/bookmarks` | 필요 | 북마크 추가 |
| PATCH | `/api/v1/bookmarks/{bookmarkId}` | 필요 | 북마크 이름과 메모 수정 |
| PUT | `/api/v1/bookmarks/{bookmarkId}/alert` | 필요 | 그 장소의 좋은 밤 알림 켜고 끄기 |
| DELETE | `/api/v1/bookmarks/{bookmarkId}` | 필요 | 북마크 삭제 |
| GET | `/api/v1/members/me` | 필요 | 내 정보 |
| PATCH | `/api/v1/members/me` | 필요 | 닉네임 수정 |
| PATCH | `/api/v1/members/me/password` | 필요 | 비밀번호 변경 (이메일 회원) |
| DELETE | `/api/v1/members/me` | 필요 | 탈퇴 (이메일 회원) |
| POST | `/api/v1/members/me/withdrawal-ticket` | 필요 | 탈퇴 주소 받기 (소셜 회원) |
| GET | `/api/v1/members/me/gear-sets` | 필요 | 내 장비 묶음 |
| POST | `/api/v1/members/me/gear-sets` | 필요 | 장비 묶음 만들기 |
| PUT | `/api/v1/members/me/gear-sets/{gearSetId}` | 필요 | 장비 묶음 고치기 |
| DELETE | `/api/v1/members/me/gear-sets/{gearSetId}` | 필요 | 장비 묶음 지우기 |
| GET | `/api/v1/members/exists/email` | 없음 | 이메일 중복 검사 |
| GET | `/api/v1/members/exists/nickname` | 선택 | 닉네임 중복 검사 |
| POST | `/api/v1/admin/members/{memberId}/nickname/reset` | 관리자 | 닉네임 초기화 |
| GET | `/api/v1/admin/media/hidden` | 관리자 | 신고로 가려진 사진과 영상 |
| POST | `/api/v1/admin/media/{mediaId}/restore` | 관리자 | 가려진 것 되살리기 |
| DELETE | `/api/v1/admin/media/{mediaId}` | 관리자 | 사진이나 영상 지우기 |
| GET | `/api/v1/admin/usage` | 관리자 | 날마다의 방문과 MCP 도구 호출 수 |
| POST | `/api/v1/visits` | 없음 | 바깥 링크(`?ref=mcp` 등)로 들어온 방문 세기 |
| POST | `/api/v1/events` | 없음 | 화면 안에서 일어난 일(장소 열기, 길 안내 등) 세기 |
| POST | `/api/v1/auth/email-code` | 없음 | 가입 인증 코드 받기 |
| POST | `/api/v1/auth/register` | 없음 | 회원가입 |
| POST | `/api/v1/auth/login` | 없음 | 로그인 |
| POST | `/api/v1/auth/password-reset/code` | 없음 | 비밀번호 재설정 코드 받기 |
| POST | `/api/v1/auth/password-reset` | 없음 | 비밀번호 재설정 |
| POST | `/api/v1/auth/reissue` | 리프레시 토큰 | 토큰 재발급 |
| POST | `/api/v1/auth/logout` | 리프레시 토큰 | 로그아웃 |
| GET | `/api/v1/push/key` | 없음 | 푸시 구독에 쓰는 VAPID 공개키 |
| PUT | `/api/v1/push/subscriptions` | 필요 | 이 기기의 푸시 구독 등록 |
| DELETE | `/api/v1/push/subscriptions` | 필요 | 이 기기의 푸시 구독 지우기 |
| GET | `/api/v1/alerts/settings` | 필요 | 좋은 밤 알림 설정 |
| PUT | `/api/v1/alerts/settings` | 필요 | 좋은 밤 알림 설정 바꾸기 |
| POST | `/api/v1/plans` | 필요 | 밤 계획 만들기 |
| GET | `/api/v1/plans` | 필요 | 다가오는 계획과 피드백을 기다리는 계획 |
| GET | `/api/v1/plans/{planId}` | 필요 | 계획 하나와 더 좋은 밤, 더 좋은 곳 |
| PATCH | `/api/v1/plans/{planId}` | 필요 | 계획의 날짜, 장소, 출발지 바꾸기 |
| DELETE | `/api/v1/plans/{planId}` | 필요 | 계획 취소 |
| POST | `/api/v1/plans/{planId}/feedback` | 필요 | 계획한 밤의 피드백 남기기 |
| POST | `/api/v1/plans/{planId}/feedback/skip` | 필요 | 이 계획의 피드백을 묻지 않게 하기 |
| POST | `/api/v1/feedback` | 없음 | 의견 보내기 |
| GET | `/api/v1/admin/feedback` | 관리자 | 받은 피드백과 의견 |

## 6. 밤 추천

서비스의 중심 API다. 하룻밤을 놓고 장소마다 언제 얼마나 맑은지 평가해 좋은 순서로 돌려준다.

```
GET /api/v1/recommendations/tonight
GET /api/v1/recommendations/nights/{date}
```

`{date}`는 밤이 시작하는 날짜(`yyyy-MM-dd`)다. 오늘 밤부터 7일 안의 날짜만 받는다. 벗어나면 400이다.

"오늘 밤"은 새벽 4시에 바뀐다. 새벽 4시 전에 `tonight`을 부르면 전날 저녁에 시작한 밤이 오고, 응답의 `date`도
전날 날짜다.

후보는 명소 가운데 밤에 자유롭게 갈 수 있는 관측지(`kind`가 `OPEN_SITE`인 곳) 전부다. 천문대와 과학관은
후보가 아니다. 액세스 토큰을 붙이면 내 북마크도 후보에 들어가고, 북마크로 저장한 곳은 종류를 가리지 않고 평가한다.

### 쿼리

모두 선택이다.

| 이름 | 타입 | 기본값 | 설명 |
|---|---|---|---|
| `lat`, `lon` | number | 없음 | 출발지. 둘을 함께 보내야 한다. 보내면 이동 시간을 어림해 `travel`을 채운다. 순서에는 넣지 않는다 |
| `minClearHours` | integer, 1~8 | 3 | 맑은 시간이 이만큼 이어지면 `STRONG`으로 본다. 추천 시간 밖에 구름 낀 시간이 많으면 등급을 낮추고 `notes`에 `CLOUDY_REST`를 붙인다 |
| `preferBefore` | `HH:mm` | `02:00` | 이 시각 전의 맑은 시간을 우선한다. 정오 전의 값은 다음 날 새벽으로 읽는다 |
| `maxTravelMinutes` | integer, 0 이상 | 없음 | 이동 시간이 이보다 긴 장소를 뺀다. 이동 시간이 어림값이라 한도의 6분의 1만큼은 넘어도 남긴다(120이면 140분까지). 출발지를 보냈을 때만 쓰인다 |
| `detail` | boolean | `true` | `false`면 날짜와 상관없는 명소 소개(`description`, `guide`, `caution`, `links`, `points`, `videos`, `amenities`)를 빼고 보낸다. `viewpoint`와 그 밤의 평가는 그대로다. 여러 밤을 미리 받아 둘 때 같은 소개를 밤마다 받지 않으려고 쓴다. 소개를 뺀 응답은 전체 응답의 약 3분의 1 크기다(gzip 기준). 밤마다의 등급(`/nights`)에서는 쓰이지 않는다 |

### 응답 `data`

| 필드 | 타입 | 설명 |
|---|---|---|
| `date` | string | 밤이 시작하는 날짜 |
| `criteria.minClearHours` | integer | 적용한 기준 |
| `criteria.preferBefore` | string | 적용한 기준 (`HH:mm`) |
| `criteria.maxTravelMinutes` | integer 또는 null | 보내지 않았으면 `null` |
| `candidateCount` | integer | 후보 장소 수. 그 밤에 길이 막혀 있는 명소(겨울에 통제되는 고갯길 등)는 후보에서 빠진다. 직접 저장한 장소는 통제 기간에도 후보다 |
| `evaluatedCount` | integer | 예보를 받아 평가한 수. `candidateCount`보다 작으면 일부 장소의 예보를 받지 못한 것이다 |
| `excludedByTravelCount` | integer | 이동 시간 한도로 뺀 수 |
| `places` | array | 추천 순서대로. 첫 번째가 가장 좋은 곳이다 |
| `closedPlaces` | array | 그 밤에 길이 막혀 후보에서 뺀 명소. 늘 오고, 없으면 빈 배열이다. 아래 표 |

`places`의 길이는 `evaluatedCount`에서 `excludedByTravelCount`를 뺀 값이다. 등급이 `NO`인 장소도 목록에 들어 있다.
예보를 전혀 받지 못하면 오류가 아니라 `evaluatedCount`가 0이고 `places`가 빈 배열인 200이 온다.

`closedPlaces`는 지도에 막힌 명소를 따로 그리라고 싣는다. 예보를 받지 않으므로 등급과 시간 칸이 없다. 이동 시간 한도를
넘는 곳은 빠지고, 이동 시간이 짧은 순서다(출발지가 없으면 명소 순서). `candidateCount`와 다른 개수 필드에는 들어가지 않는다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `spotId`, `name`, `address`, `latitude`, `longitude` | | 명소 |
| `closedFrom`, `closedUntil` | string | 길이 막히는 첫날과 마지막 날(`yyyy-MM-dd`, 둘 다 그날을 포함) |
| `notice` | object | 올겨울 통제를 알린 공지 `{ title, url }`. 지자체 발표나 국립공원공단 통제 안내를 찾은 곳에만 온다. 예년 날짜로 잡은 기간이면 빠진다. 웹은 이 값이 있으면 통제를 경고창으로 크게 알린다 |
| `travel` | object | `places[].travel`과 같다. 출발지를 보내지 않았으면 빠진다 |

`places`의 항목은 이렇다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `type` | string | `SPOT` 기본 추천 명소, `BOOKMARK` 내 장소 |
| `id` | integer | `type`이 `SPOT`이면 명소 ID, `BOOKMARK`면 북마크 ID. 두 ID는 서로 다른 번호 체계다 |
| `spotId` | integer | 명소이거나 명소를 저장한 북마크일 때 그 명소의 ID. 직접 찍은 위치의 북마크면 빠진다 |
| `name`, `address` | string | |
| `latitude`, `longitude` | number | 명소는 `viewpoint`의 좌표다 |
| `viewpoint` | string | 실제로 차를 대고 보는 지점의 이름. 명소가 아니거나 값이 없으면 빠진다 |
| `description` | string | 어떤 곳인지 한두 문장. 명소가 아니면 빠진다 |
| `guide` | string | 가는 법과 주차. 명소가 아니면 빠진다 |
| `caution` | string | 계절 폐쇄, 조명, 통제 같은 주의 사항. 없으면 빠진다 |
| `links` | array | 참고 링크. 항목은 `title`, `url`, `imageUrl`이다. 7장 관측지의 `links`와 같다. 명소가 아니거나 링크가 없으면 빠진다 |
| `points` | array | 이 명소 안에서 서서 보는 자리들. 항목은 `name`, `access`(어떻게 가는지와 어떤 자리인지), `latitude`, `longitude`다. 첫 항목이 차를 대는 곳이고 나머지는 거기서 차로 조금 가거나 30분 안쪽으로 걸어가는 곳이다. 좌표는 아는 자리에만 있다. 자리가 하나뿐인 명소에서는 빠진다 |
| `videos` | array | 이 명소에서 별을 본 유튜브 영상. 항목은 `title`(영상 제목), `channel`(올린 채널), `url`(여는 주소), `thumbnailUrl`(320×180 미리보기 그림), `shortForm`(쇼츠인지)이다. 골라 둔 순서대로 최대 4개가 오고, 영상을 찾지 못한 명소와 시설에서는 빠진다 |
| `tags` | string[] | 명소의 성격 태그 코드. 글자순이고 늘 온다. 태그가 없으면 빈 배열이다. 코드와 화면 문구는 [명소 태그](#명소-태그)에 있다 |
| `amenities` | object | 화장실, 주차, 밤샘. 7장 관측지의 `amenities`와 같다. 하나도 확인하지 못한 명소와 직접 찍은 내 장소에서는 빠진다 |
| `level` | string | 추천 등급. 아래 표 |
| `pattern` | string | 그 밤의 날씨 흐름. 아래 표 |
| `notes` | string[] | 주의할 점. 없으면 빈 배열 |
| `bestWindow` | object | 추천 시간대. 맑은 시간이 없으면 빠진다 |
| `bestWindow.start`, `.end` | string | 시작과 끝 시각 |
| `bestWindow.hours` | integer | 길이(시간) |
| `travel` | object | 출발지를 보내지 않았으면 빠진다 |
| `travel.distanceKm` | number | 직선거리 |
| `travel.minutes` | integer | 차로 걸리는 시간 어림. 직선거리의 1.3배를 시속 60km로 간다고 본 값이라 실제 길 안내와 다르다 |
| `skyBrightness` | number | 하늘 전체에서 평균한 인공 밝기가 자연 밤하늘의 몇 배인지. 0에 가까울수록 어둡다. 불빛 자료가 없는 좌표(한국 둘레 밖)에서는 빠진다 |
| `skyClass` | string | 하늘 밝기로 나눈 등급. 아래 표. `skyBrightness`가 없으면 같이 빠진다 |
| `skyRank` | integer | 하늘 밝기가 남한 땅에서 몇 번째 칸으로 어두운지(1~100). 1이면 가장 어두운 1% 안이고, 21이면 "국내 상위 21%"다. 등급이 미국 국립공원 기준이라 한국은 거의 아래 두 칸에 몰려서, 국내에서 어느 정도인지를 따로 준다. `skyBrightness`가 없거나 좌표가 남한 밖(자료 범위에 드는 일본, 북한 땅)이면 빠진다 |
| `skyGrade` | string | 장소의 하늘을 국내 순위로 나눈 세 단계. 지도와 목록에서 장소를 고르는 데 쓴다. 아래 표. `skyRank`가 없으면 같이 빠진다 |
| `moonBrightness` | number | 보름달을 1로 본 그 밤의 달 밝기 |
| `moon.illuminatedFraction` | number | 달에서 밝게 보이는 면의 비율. 삭 0, 보름 1. 그 밤 자정의 값이다 |
| `moon.waxing` | boolean | 차오르는 중이면 `true`, 기우는 중이면 `false`. 북반구에서는 차오르는 달의 오른쪽이 밝다 |
| `moon.rise`, `moon.set` | string | 그날 정오부터 다음 날 정오 사이에 달이 뜨고 지는 시각. 분 단위다. 그 사이에 뜨거나 지지 않으면 빠진다 |
| `milkyWay` | object | 이 장소에서 은하수 중심이 보이는 시간. 그 밤에 뜨지 않으면 빠진다. [은하수와 천문 현상](#은하수와-천문-현상) |
| `events` | array | 그 밤을 보라고 권하는 유성우와 월식, 이 장소에서 보이는 구간. 현상이 없는 밤이면 빠진다. [은하수와 천문 현상](#은하수와-천문-현상) |
| `forecastSource` | string | `OPEN_METEO` 또는 `MET_NORWAY` |
| `forecastIssuedAt` | string | 예보가 만들어진 시각. 모르면 빠진다 |
| `hours` | array | 해가 진 뒤부터 뜨기 전까지의 한 시간 칸 |

`hours`의 항목은 이렇다. 한 칸은 `time`부터 한 시간이다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `time` | string | 칸이 시작하는 시각 |
| `dark` | boolean | 태양이 지평선 아래 12°보다 낮은 시간인지 |
| `clear` | boolean | 어둡고 구름이 30% 이하인지 |
| `cloudCover` | integer | 총운량(%) |
| `cloudCoverLow`, `cloudCoverMid`, `cloudCoverHigh` | integer | 높이별 운량(%) |
| `relativeHumidity` | integer | 상대습도(%) |
| `moonUp` | boolean | 달이 떠 있는지 |
| `score` | integer | 0~100. 어둡지 않은 칸은 0이다 |

예보는 지금 시각부터만 받으므로, 밤중에 `tonight`을 부르면 `hours`는 지금 시각의 칸부터 시작한다.
`MET_NORWAY`로 받은 장소는 이틀 반쯤 뒤의 밤부터 `hours`가 비어 평가에서 빠질 수 있다.

### 값의 뜻

화면에 쓰는 문구는 클라이언트가 정한다. 아래는 웹에서 쓰는 문구다.

| `level` | 문구 |
|---|---|
| `STRONG` | 별 보기 아주 좋아요 |
| `GOOD` | 별 보기 좋아요 |
| `MAYBE` | 별 보기 아쉬워요 |
| `NO` | 별 보기 어려워요 |

| `pattern` | 문구 |
|---|---|
| `CLEAR_ALL_NIGHT` | 밤새 맑아요 |
| `CLEAR_EARLY` | 초저녁이 가장 맑아요 |
| `CLEARS_LATE` | 늦은 밤에 개요 |
| `CLEARS_AGAIN` | 흐렸다가 다시 개요 |
| `BRIEF_CLEAR` | 잠깐 맑은 틈이 있어요 |
| `CLOUDY_ALL_NIGHT` | 밤새 흐려요 |

| `notes` | 뜻 |
|---|---|
| `CLOUDY_REST` | 추천 시간 밖에 구름 낀 시간이 많아서 등급을 낮췄다. 어두운 시간의 절반도 맑지 않거나 추천 시간의 앞뒤가 모두 구름이면 `GOOD`까지, 둘 다면 `MAYBE`까지다 |
| `CLEARS_LATE` | 추천 시간이 모두 선호 시각 뒤다 |
| `BRIGHT_MOON` | 달이 밝다 |
| `CITY_LIGHTS` | 도시 불빛이 강하다. 은하수가 보이지 않을 만큼 하늘이 밝거나 서 있는 곳 둘레가 밝아서 등급을 낮췄다 |
| `LIGHTS_IN_VIEW` | 아래쪽 마을이나 도시의 불빛이 산에 가리지 않고 직접 보인다. 등급은 그대로다. 미리 계산해 둔 명소에서만 온다 |
| `DEW` | 이슬이 맺힐 만큼 습하다 |

| `skyClass` | `skyBrightness` | 뜻 |
|---|---|---|
| `NATURAL` | 0.33 미만 | 은하수가 무늬까지 또렷하다 |
| `DARK` | 0.33 이상 2 미만 | 은하수가 잘 보인다. 지평선 여러 방향에 불빛 돔이 보인다 |
| `RURAL` | 2 이상 10 미만 | 은하수가 머리 위에서는 보이지만 흐리고, 지평선 쪽은 불빛에 묻힌다 |
| `SUBURBAN` | 10 이상 50 미만 | 은하수가 보이지 않는다. 밝은 별과 별자리는 보인다 |
| `URBAN` | 50 이상 | 눈이 어둠에 적응하지 못할 만큼 밝다. 밝은 별만 보인다 |

뜻은 각 구간에 묶인 Bortle 등급의 설명이다([SCORING.md](./SCORING.md) "광해"). enum 이름은 처음 붙인 그대로이고 장소의
종류를 뜻하지 않는다. 화면에는 보이는 것으로 이름을 붙인다.

한국의 추천 후보지는 1.5(영양)에서 9.5 사이이고 서울 한복판이 68쯤이다. 한국 본토는 거의 `DARK`와 `RURAL`에 들어서,
국내에서 어느 정도인지는 `skyRank`로 본다.

| `skyGrade` | 정하는 법 | 웹 문구 |
|---|---|---|
| `DARKEST` | `skyRank` 20 이하 | 국내 상위 20% 어두운 하늘 |
| `DARKER` | `skyRank` 21~40 | 국내 상위 20~40% 어두운 하늘 |
| `OTHER` | `skyRank` 41 이상, 또는 둘레 1km가 가로등과 건물로 밝은 곳(`notes`의 `CITY_LIGHTS`와 같은 기준) | 그 밖의 곳 |

경계는 별볼일의 정책이다([SCORING.md](./SCORING.md) "광해"). 명소에서 지형 너머로 직접 보이는 먼 불빛의 지수가 2 이상이면 한 단계 내린다. 그래서 `skyRank`가 28이어도 `skyGrade`가 `OTHER`일 수 있다(철원 백마고지 전적지).
국내에서 어느 정도인지만 말하므로 은하수가 보이는지는 `skyClass`로 본다. 밤마다 바뀌지 않고 등급과 점수에는 쓰지 않는다.

값 목록은 늘어날 수 있다. 모르는 값이 와도 앱이 죽지 않게 기본 처리를 둔다.

등급과 점수를 어떻게 매기는지는 [SCORING.md](./SCORING.md)에 있다.

### 예시

```
GET /api/v1/recommendations/tonight?lat=37.5563&lon=126.9236&maxTravelMinutes=180
```

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "date": "2026-11-25",
    "criteria": { "minClearHours": 3, "preferBefore": "02:00", "maxTravelMinutes": 180 },
    "candidateCount": 24,
    "evaluatedCount": 24,
    "excludedByTravelCount": 18,
    "places": [
      {
        "type": "SPOT",
        "id": 13,
        "spotId": 13,
        "name": "제천 덕주산성",
        "address": "충청북도 제천시 한수면 미륵송계로 1405",
        "latitude": 36.86206,
        "longitude": 128.09643,
        "viewpoint": "덕주산성 앞 주차장",
        "description": "월악산 자락 도로변에 성문이 남아 있는 산성이에요. 성문 위로 뜨는 은하수 사진으로 알려져 있고, 사방이 산이라 주변 불빛이 거의 들어오지 않아요.",
        "guide": "성문 앞 도로변 주차장에 대요.",
        "caution": "월악산국립공원 구역이에요. 밤에는 탐방로로 들어가지 말고 성문 주변에서 보세요. 은하수는 5월이 지나야 성 위로 올라와요.",
        "links": [
          {
            "title": "뚜벅이들을 위한 은하수지도: 덕주산성",
            "url": "https://gall.dcinside.com/board/view/?id=dcbest&no=6620"
          }
        ],
        "amenities": {
          "parking": "성문 앞 도로변 주차장",
          "overnight": "NO_CAMPING_COOKING",
          "checkedOn": "2026-11-29"
        },
        "level": "GOOD",
        "pattern": "CLEAR_ALL_NIGHT",
        "notes": ["BRIGHT_MOON", "DEW"],
        "bestWindow": {
          "start": "2026-11-25T19:00:00+09:00",
          "end": "2026-11-26T06:00:00+09:00",
          "hours": 11
        },
        "travel": { "distanceKm": 129.4, "minutes": 168 },
        "skyBrightness": 3.99,
        "skyClass": "RURAL",
        "skyRank": 34,
        "moonBrightness": 0.74,
        "moon": {
          "illuminatedFraction": 0.98,
          "waxing": false,
          "rise": "2026-11-25T17:26:00+09:00",
          "set": "2026-11-26T09:08:00+09:00"
        },
        "forecastSource": "OPEN_METEO",
        "forecastIssuedAt": "2026-11-25T09:00:00+09:00",
        "hours": [
          {
            "time": "2026-11-25T19:00:00+09:00",
            "dark": true,
            "clear": true,
            "cloudCover": 0,
            "cloudCoverLow": 0,
            "cloudCoverMid": 0,
            "cloudCoverHigh": 0,
            "relativeHumidity": 78,
            "moonUp": true,
            "score": 68
          }
        ]
      }
    ]
  }
}
```

`places`와 `hours`는 하나씩만 남기고 줄였다. 실제로는 이 요청에 장소 6곳, 장소마다 시간 칸 12개가 왔다.

### 응답 시간

예보를 처음 받는 장소가 많으면 몇 초 걸린다. 운영 서버에서 캐시가 비었을 때 7.7초, 캐시가 있을 때 0.6초였다.
기상 모델이 6시간마다 새로 돌고, 그때마다 예보를 다시 받는다. 요청 제한 시간은 15초 넘게 잡고, 기다리는 동안
보여 줄 화면을 둔다.

### 예보 출처 표기

두 예보 자료 모두 CC BY 4.0이라 추천을 보여 주는 화면에 출처를 적어야 한다. `forecastSource`가 `OPEN_METEO`면
Open-Meteo(`https://open-meteo.com/`), `MET_NORWAY`면 MET Norway다. 웹은 출처 이름에 링크를 걸고 옆에
"CC BY 4.0"을 적는다. 장소마다 출처가 다를 수 있으므로 장소별 값을 본다.

### 밤마다 가장 좋은 등급

```
GET /api/v1/recommendations/nights
```

오늘 밤부터 7일의 밤마다, 후보 가운데 가장 좋은 등급과 별 보기 좋은 곳의 수를 돌려준다. 밤을 고르는 버튼에 그 밤이
얼마나 좋은지, 갈 만한 곳이 몇 곳인지 미리 보여 주려고 만들었다. 밤을 하나씩 불러 보지 않아도 어느 밤이 좋은지 알 수 있다.

쿼리와 후보는 밤 추천과 같다. 출발지와 `maxTravelMinutes`를 보내면 한도 안의 장소만 보고, 액세스 토큰을 붙이면 내
북마크도 본다. 그래서 같은 쿼리로 `/nights/{date}`를 부르면 `places`의 첫 장소가 여기서 받은 `level`과 같은 등급이다.
`NightSummaryApiTest`가 이 일치를 확인한다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `startDate` | string | 오늘 밤의 날짜. 새벽 4시 전에는 전날이다 |
| `criteria` | object | 밤 추천의 `criteria`와 같다 |
| `nights` | array | `startDate`부터 날짜순으로 항상 7개 |
| `nights[].date` | string | 밤이 시작하는 날짜 |
| `nights[].level` | string | 그 밤의 후보 가운데 가장 좋은 등급. 평가한 장소가 없으면 빠진다 |
| `nights[].goodCount` | integer | 그 밤에 `STRONG`이나 `GOOD`인 후보의 수. 같은 쿼리의 `/nights/{date}`에서 그 등급인 장소의 수와 같다. `level`이 빠지면 같이 빠진다 |
| `nights[].events` | array | 그 밤을 보라고 권하는 유성우와 월식. 자리를 정하지 않은 값이라 `visible`, `moonless`가 없다. 현상이 없는 밤이면 빠진다 |

`level`이 빠지는 경우는 셋이다. 예보가 그 밤까지 닿지 않을 때, 예보를 받지 못했을 때, 이동 시간 한도 안에 후보가
하나도 없을 때다. 어느 경우에도 오류가 아니라 200이 온다. 화면에서는 그 밤의 표시를 비워 둔다.

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "startDate": "2026-11-09",
    "criteria": { "minClearHours": 3, "preferBefore": "02:00", "maxTravelMinutes": null },
    "nights": [
      { "date": "2026-11-09", "level": "STRONG", "goodCount": 1 },
      { "date": "2026-11-10", "level": "NO", "goodCount": 0 },
      { "date": "2026-11-11", "level": "STRONG", "goodCount": 1 },
      { "date": "2026-11-12", "level": "NO", "goodCount": 0 },
      { "date": "2026-11-13", "level": "NO", "goodCount": 0 },
      { "date": "2026-11-14", "level": "STRONG", "goodCount": 1 },
      { "date": "2026-11-15", "level": "STRONG", "goodCount": 1 }
    ]
  }
}
```

`NightSummaryApiTest`가 고정한 예보로 받은 응답이다.

후보 전부의 일주일을 평가하므로 밤 추천 한 번보다 계산이 많다. 예보는 밤 추천과 같은 캐시를 쓴다. 밤 추천과
동시에 불러도 되지만, 화면은 밤 추천을 먼저 그리고 이 응답은 도착하는 대로 덧붙이는 편이 낫다.

### 한 장소의 이번 주

```
GET /api/v1/recommendations/week?spotId={명소 ID}
GET /api/v1/recommendations/week?lat={위도}&lon={경도}
GET /api/v1/recommendations/week/mine
```

밤 추천이 "그 밤에 어디가 좋은가"라면 이쪽은 "그 장소는 이번 주 언제가 좋은가"다. 한 장소의 예보 하나로 오늘
밤부터 7일을 밤마다 평가한다. 평가 방식과 값의 뜻은 밤 추천과 같고, 이동 시간은 보지 않는다.

- `/week`는 명소 하나나 좌표로 고른 한 위치를 본다. 인증이 필요 없다. `spotId`나 `lat`, `lon` 가운데 하나를
  보낸다. 둘 다 보내면 400이고(`data.spotOrLocation`), 둘 다 없으면 400이다.
- `spotId`로 물으면 밤 추천의 후보와 같게 평가한다. 명소에 계산해 둔 직접 보이는 불빛(`LIGHTS_IN_VIEW`)이
  들어가고, 길이 막혀 있는 밤(겨울 통제)은 `nights`에서 빠진다. 같은 자리를 좌표로 물으면 둘 다 들어가지 않는다.
  천문대 같은 체험 시설도 볼 수 있다. 없는 명소나 목록에서 뺀 명소면 404다.
- `/week/mine`은 저장한 장소 전부를 한 번에 본다. 로그인이 선택인 API라서([4.4](#44-로그인이-선택인-api))
  로그인하지 않았으면 `places`가 빈 배열로 온다.

| 쿼리 | 타입 | 설명 |
|---|---|---|
| `spotId` | integer | `/week`에서 볼 명소. 좌표와 함께 보내지 않는다 |
| `lat`, `lon` | number | `/week`에서 볼 위치. `/week/mine`에서는 쓰지 않는다 |
| `minClearHours` | integer, 1~8 | 밤 추천과 같다. 기본 3 |
| `preferBefore` | `HH:mm` | 밤 추천과 같다. 기본 `02:00` |

| 필드 | 타입 | 설명 |
|---|---|---|
| `startDate` | string | 오늘 밤의 날짜. 새벽 4시 전에는 전날이다 |
| `dates` | string[] | `startDate`부터 7일. 표의 열을 그릴 때 쓴다 |
| `criteria` | object | `minClearHours`, `preferBefore` |
| `places` | array | `/week`는 그 장소 하나, `/week/mine`은 저장한 장소들 |

`places`의 항목은 다음과 같다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `type`, `id`, `spotId`, `name`, `address` | | 좌표로 물은 위치에서는 빠진다. `spotId`로 물으면 `type`은 `SPOT`, `id`와 `spotId`는 명소 ID다. `/week/mine`에서는 `type`이 `BOOKMARK`, `id`가 북마크 ID이고, `spotId`는 명소를 저장한 북마크에만 있다 |
| `kind` | string | `spotId`로 물었을 때만 온다. `OPEN_SITE`(열린 관측지) 또는 `FACILITY`(천문대, 과학관) |
| `closedFrom`, `closedUntil` | string | `spotId`로 물었을 때, 올겨울 길이 막히는 기간이 있는 명소에만 온다(`yyyy-MM-dd`, 둘 다 그날을 포함). 이 기간의 밤은 `nights`에 없다 |
| `closureNotice` | object | `spotId`로 물었을 때, 올겨울 통제를 알린 공지를 찾은 명소에만 온다. 모양은 밤 추천 `closedPlaces[].notice`와 같다 |
| `latitude`, `longitude` | number | |
| `tags` | string[] | 명소의 성격 태그 코드. 늘 온다. 좌표로 물은 위치와 직접 찍은 내 장소처럼 명소가 아니면 빈 배열이다 |
| `skyBrightness`, `skyClass`, `skyRank`, `skyGrade` | | 밤 추천과 같다 |
| `forecastSource`, `forecastIssuedAt` | string | 밤 추천과 같다. 예보를 받지 못한 장소에서는 빠진다 |
| `nights` | array | 날짜순의 밤. 예보가 닿지 않는 밤과 길이 막혀 있는 밤은 빠져서 7개보다 적을 수 있다. 예보를 받지 못한 장소는 빈 배열이다 |

`nights`의 항목은 `date`와, 밤 추천의 장소 항목에 있는 `level`, `pattern`, `notes`, `bestWindow`, `moonBrightness`,
`moon`, `milkyWay`, `events`, `hours`다. 뜻과 빠지는 조건도 같다.

```
GET /api/v1/recommendations/week?lat=37.62633&lon=128.73942
```

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "startDate": "2026-11-09",
    "dates": ["2026-11-09", "2026-11-10", "2026-11-11", "2026-11-12", "2026-11-13", "2026-11-14", "2026-11-15"],
    "criteria": { "minClearHours": 3, "preferBefore": "02:00" },
    "places": [
      {
        "latitude": 37.62633,
        "longitude": 128.73942,
        "skyBrightness": 3.11,
        "skyClass": "RURAL",
        "skyRank": 22,
        "forecastSource": "OPEN_METEO",
        "forecastIssuedAt": "2026-11-23T15:00:00+09:00",
        "nights": [
          {
            "date": "2026-11-09",
            "level": "STRONG",
            "pattern": "CLEAR_ALL_NIGHT",
            "notes": [],
            "bestWindow": {
              "start": "2026-11-09T19:00:00+09:00",
              "end": "2026-11-10T06:00:00+09:00",
              "hours": 11
            },
            "moonBrightness": 0.0,
            "moon": {
              "illuminatedFraction": 0.0,
              "waxing": true,
              "rise": "2026-11-10T07:54:00+09:00",
              "set": "2026-11-09T16:52:00+09:00"
            },
            "hours": [
              {
                "time": "2026-11-09T18:00:00+09:00",
                "dark": false,
                "clear": false,
                "cloudCover": 0,
                "cloudCoverLow": 0,
                "cloudCoverMid": 0,
                "cloudCoverHigh": 0,
                "relativeHumidity": 60,
                "moonUp": false,
                "score": 0
              }
            ]
          },
          {
            "date": "2026-11-10",
            "level": "NO",
            "pattern": "CLOUDY_ALL_NIGHT",
            "notes": [],
            "moonBrightness": 0.0,
            "moon": {
              "illuminatedFraction": 0.02,
              "waxing": true,
              "rise": "2026-11-11T08:55:00+09:00",
              "set": "2026-11-10T17:28:00+09:00"
            },
            "hours": []
          }
        ]
      }
    ]
  }
}
```

`WeekOutlookApiTest`가 고정한 예보로 받은 응답이다. `nights`는 둘만 남기고 `hours`는 하나만 남기거나 비웠다.
실제로는 밤 7개, 밤마다 시간 칸 13개가 온다. `forecastIssuedAt`이 밤보다 뒤인 것은 테스트의 모델 실행 시각이
고정값이기 때문이다.

먼 날의 예보는 가까운 날보다 자주 바뀐다. 응답에는 신뢰도 값이 없으므로, 화면에서 뒤쪽 밤은 달라질 수 있다고
알린다. 예보 출처는 이 화면에도 적는다.

### 한 좌표의 하늘 밝기

```
GET /api/v1/recommendations/sky?lat=37.62633&lon=128.73942
```

지도에서 고른 자리가 얼마나 어두운지 보여 줄 때 쓴다. 예보를 받지 않는다. `lat`, `lon`은 필수이고, 빠지거나
범위를 벗어나면 400이다.

좌표를 받는 API 가운데 이것만 한국 밖에도 답한다. 지원 범위(한국 둘레) 안은 서버 메모리의 한국 격자를 읽어서 가볍고,
밖은 경위도 10도씩 자른 세계 자료 조각을 서버가 그때 받아 읽는다. 최근에 읽은 조각 셋은 메모리에 두므로 한 지역을
둘러보는 동안은 빠르지만, 처음 읽는 조각은 받는 만큼 더 걸린다.

```json
{
  "latitude": 37.62633,
  "longitude": 128.73942,
  "skyBrightness": 3.11,
  "skyClass": "RURAL",
  "skyRank": 22,
  "litSurroundings": false,
  "lightsInView": { "median": 0.14, "max": 0.37, "view": "NONE" },
  "supported": true
}
```

위는 `data`의 내용이다. 한국 밖이면 `skyRank`가 그 나라 안의 순위가 되고 `skyRankCountry`가 붙는다.
`"skyRank": 12, "skyRankCountry": "일본"`이면 화면에는 "일본 상위 12%"로 적는다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `latitude`, `longitude` | number | 요청한 좌표 |
| `skyBrightness`, `skyClass` | number, string | 밤 추천과 같다 |
| `skyRank` | integer | 하늘 밝기가 그 나라 땅에서 몇 번째 칸으로 어두운지(1~100). 1이면 가장 어두운 1% 안이다. 남한 안이면 밤 추천과 같은 국내 순위다. 남한 밖이면 그 나라의 땅을 같은 방법으로 백 칸으로 나눈 표로 센다(격자 안에 드는 일본과 북한 땅도 그렇다). 바다, 남극, 칸이 100개도 안 되는 작은 나라(모나코, 바티칸 등)면 빠진다 |
| `skyRankCountry` | string | `skyRank`를 센 나라의 한국어 이름(예: "일본", "프랑스령 기아나"). 남한 안의 국내 순위면 빠진다. 그래서 `skyRank`만 있으면 국내 순위, 둘 다 있으면 그 나라 안의 순위, 둘 다 없으면 순위가 없는 곳이다 |
| `litSurroundings` | boolean | 둘레 1km가 가로등과 건물 불빛으로 밝은지. `true`면 밤 추천에서 맑아도 "별 보기 아쉬워요"까지만 준다 |
| `lightsInView` | object | 좌표가 든 약 300m 칸에서 지형 너머로 직접 보이는 먼 불빛. 남한 땅에서만 오고, 바다, 남한 밖(격자 안의 북한과 일본 땅 포함), 독도에서는 빠진다. 아래 표 |
| `supported` | boolean | 지원 범위 안인지. `true`면 같은 좌표로 이번 주 밤, 달력, 지역 이름을 물을 수 있다. `false`면 하늘 밝기만 있고, 그 API들은 지원 범위 밖 400으로 답한다 |

세계 자료가 없는 곳(위도 80도 이북과 70도 이남, 조각이 없는 바다)은 400 "이 위치는 하늘 밝기 자료가 없어요."다.
한국 밖 조각을 받지 못했거나 서버가 1분에 받는 조각 수(30개)를 넘기면 503이고, 잠시 뒤 다시 부르면 된다.

`lightsInView`는 명소의 직접 보이는 불빛(`LIGHTS_IN_VIEW` 주의 사항의 근거)과 같은 식이지만 전국을 빠르게 계산한 어림값이다.
칸 안에서도 몇십 m 옮기면 크게 달라지므로 그 자리의 경치를 짐작하는 데만 쓴다. 밤 평가, 등급, `skyGrade`, 이번 주 밤,
계획과 알림 어디에도 들어가지 않는다. 더 어두운 가까운 곳만 `DIRECT`인 칸을 답에서 뺀다. 명소는 여전히 명소마다 정밀하게 계산한
값으로 평가하므로 명소 자리의 `lightsInView`와 밤 추천의 `LIGHTS_IN_VIEW`가 어긋날 수 있다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `median` | number | 칸 안 100m 칸 값(최대 9개)의 중앙값. 단위가 없는 지수이고, 0.2 아래면 거의 보이지 않고 2 이상이면 시내 불빛이 바로 보이는 정도다. 10 아래는 소수 둘째 자리, 10 이상은 유효숫자 두 자리로 준다(예: 0.74, 4.69, 120). 0.01보다 작은 값은 0.01이다 |
| `max` | number | 칸 안 100m 칸 값의 최댓값. 반올림은 `median`과 같다 |
| `view` | string | `DIRECT`(`median`이 2 이상), `PARTIAL`(`median`은 2 아래지만 `max`가 2 이상. 칸 안 어떤 자리에서는 불빛이 바로 보인다), `NONE`(그 밖) |

### 더 어두운 가까운 곳 (실험)

```
GET /api/v1/recommendations/darker?lat=37.5665&lon=126.978
```

고른 자리보다 뚜렷하게 어두우면서 차로 닿을 수 있는 곳을 가까운 순서로 준다. 찾는 범위의 1/10, 1/4, 1/2, 전체를
직선거리 구간으로 나눠 구간마다 그 안에서 가장 어두운 곳을 하나씩 고르므로 많아야 네 곳이고, 뒤로 갈수록 멀고 어둡다.
먼 시내 불빛이 바로 보이는 칸(`/sky`의 `lightsInView.view`가 `DIRECT`)은 답에서 빠진다.
범위가 기본값 100km이면 구간은 10, 25, 50, 100km다. 예보를 받지 않고 서버 메모리의 격자만 읽는다.

| 파라미터 | 필수 | 설명 |
|---|---|---|
| `lat`, `lon` | 예 | 기준 좌표 |
| `radiusKm` | 아니오 | 찾는 범위(km, 직선거리). 10~200의 정수, 빠지면 100 |

빠지거나 범위를 벗어난 값은 400이다.

사람이 가 보고 고른 명소가 아니라 OpenStreetMap의 도로, 주차장, 전망대에서 찾은 자리다. 갓길이 있는지, 하늘이
트였는지, 사유지인지는 알 수 없으니 화면에서 실험 기능으로 표시하고 로드뷰로 확인할 길을 함께 준다.

```json
{
  "latitude": 37.5665,
  "longitude": 126.978,
  "radiusKm": 100,
  "skyBrightness": 66.94,
  "skyClass": "URBAN",
  "places": [
    {
      "latitude": 37.652686,
      "longitude": 126.962809,
      "distanceKm": 9.7,
      "travelMinutes": 13,
      "withinKm": 10,
      "skyBrightness": 43.37,
      "skyClass": "SUBURBAN",
      "skyRank": 98,
      "parking": true,
      "viewpoint": false,
      "smallRoad": true
    },
    {
      "latitude": 38.231169,
      "longitude": 127.670687,
      "distanceKm": 95.7,
      "travelMinutes": 124,
      "withinKm": 100,
      "skyBrightness": 2.42,
      "skyClass": "RURAL",
      "skyRank": 14,
      "parking": true,
      "viewpoint": false,
      "smallRoad": true
    }
  ]
}
```

위는 `data`의 내용이고 `places`의 가운데 두 곳은 줄였다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `latitude`, `longitude` | number | 요청한 좌표 |
| `radiusKm` | integer | 찾은 범위. 요청에 없으면 100 |
| `skyBrightness`, `skyClass` | number, string | 요청한 좌표의 하늘. 밤 추천과 같다 |
| `places` | array | 가까운 구간의 답부터. 더 어두운 곳이 없으면 빈 배열이다 |
| `places[].latitude`, `longitude` | number | 그 자리. 주차장이 있으면 주차장, 없으면 도로 위의 한 점이다 |
| `places[].distanceKm` | number | 요청한 좌표에서의 직선거리 |
| `places[].travelMinutes` | integer | 직선거리로 어림한 이동 시간. 밤 추천의 `travelMinutes`와 같은 어림이다 |
| `places[].withinKm` | integer | 어느 구간의 답인지. 범위의 1/10, 1/4, 1/2, 전체를 반올림한 값 가운데 하나다(범위가 30이면 3, 8, 15, 30) |
| `places[].skyBrightness`, `skyClass`, `skyRank` | number, string, integer | 그 자리의 하늘. 밤 추천과 같다 |
| `places[].parking` | boolean | 가까이에 주차장이 있는지 |
| `places[].viewpoint` | boolean | 가까이에 전망대가 있는지 |
| `places[].smallRoad` | boolean | 작은 도로가 지나는지. `false`면 큰 도로뿐이라 지나는 차가 잦을 수 있다 |

- 앞 구간의 답(첫 구간은 요청한 좌표)보다 0.1 mag/arcsec² 넘게 어둡지 않은 구간은 빠진다. 이미 어두운 곳에서 찾으면
  두세 곳만 오거나 빈 배열이 온다.
- 후보는 요청한 좌표와 길로 이어진 곳이다. 제주에서 찾으면 제주 안에서만, 뭍에서 찾으면 다리가 놓인 섬까지만 나온다.
  둘레 5km에 길이 없으면(바다 한가운데) 빈 배열이다.
- 둘레 1km가 밝은 곳(`litSurroundings`가 `true`일 곳)은 나오지 않는다.
- 찾은 곳의 밤은 그 좌표로 `GET /api/v1/recommendations/week`를 불러서 본다. 내 장소로 담는 것도 좌표 북마크 그대로다.
- 로드뷰와 길찾기는 클라이언트가 좌표로 주소를 만든다. 카카오맵의 `https://map.kakao.com/link/roadview/{위도},{경도}`와
  `https://map.kakao.com/link/to/{이름},{위도},{경도}`가 키 없이 열린다([카카오맵 지도 URL 안내](https://apis.map.kakao.com/web/guide/)).
- 자료가 있는 범위(한국 둘레) 밖이면 400이다(지원 범위 밖).
- 도로 자료는 OpenStreetMap이다. 이 결과를 보여 주는 화면에 "© OpenStreetMap contributors"가 있어야 한다. 지도에 이미
  이 표기가 있으면 따로 더 적지 않아도 된다.

### 한 좌표의 달력

```
GET /api/v1/recommendations/moon?lat=37.5665&lon=126.978
```

오늘 밤부터 6주(42밤) 동안 밤마다 달 모양, 뜨고 지는 시각, 달 없이 어두운 시간을 준다. 예보를 보지 않고 해와 달의
위치만 계산하므로 예보가 닿지 않는 날의 계획에 쓴다. 날씨와 하늘 밝기는 들어 있지 않다. `lat`, `lon`은 필수이고, 빠지거나
범위를 벗어나면 400이다. 오늘 밤은 밤 추천과 같이 새벽 4시 전이면 전날이다.

```json
{
  "latitude": 37.5665,
  "longitude": 126.978,
  "startDate": "2026-11-09",
  "nights": [
    {
      "date": "2026-11-09",
      "moon": {
        "illuminatedFraction": 0.0,
        "waxing": true,
        "rise": "2026-11-10T08:01:00+09:00",
        "set": "2026-11-09T16:59:00+09:00"
      },
      "dark": { "start": "2026-11-09T18:25:00+09:00", "end": "2026-11-10T06:07:00+09:00" },
      "moonless": [{ "start": "2026-11-09T18:25:00+09:00", "end": "2026-11-10T06:07:00+09:00" }],
      "moonlessMinutes": 702
    }
  ]
}
```

위는 `data`의 내용이고, 실제로는 밤이 42개 온다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `startDate` | string | 첫 밤의 날짜 |
| `milkyWayNextDate` | string 또는 null | 오늘 밤부터 처음으로 은하수 중심이 보이는 밤. 오늘 밤에 보이면 `startDate`와 같다. 겨울에 "언제부터 다시 보이는지"를 적는 데 쓴다. 한 해 안에 보이지 않는 자리면 `null` |
| `nights[].date` | string | 밤이 시작하는 날짜 |
| `nights[].moon` | object | 밤 추천의 `moon`과 같다 |
| `nights[].dark` | object | 하늘이 어두운 구간(태양 고도 -12° 이하). 밤 추천에서 `dark`가 `true`인 칸과 같은 기준이다. 그만큼 어두워지지 않는 곳과 날이면 빠진다 |
| `nights[].moonless` | array | `dark` 가운데 달이 지평선 아래에 있는 구간. 시간순이다. 달이 밤새 떠 있으면 빈 배열이고, 달이 밤중에 잠깐 떴다 지면 둘이다 |
| `nights[].moonlessMinutes` | integer | `moonless` 구간 길이의 합(분). 응답에 적힌 시각으로 셈한 값이다 |
| `nights[].milkyWay` | object | 밤 추천의 `milkyWay`와 같다. 그 밤에 뜨지 않으면 빠진다 |
| `nights[].events` | array | 밤 추천의 `events`와 같다. 현상이 없는 밤이면 빠진다 |

`moonless`의 끝이 달이 뜨고 지는 때이면 `moon.rise`, `moon.set`과 같은 시각이 온다. 가는 초승달도 떠 있으면 있는
것으로 센다. 달이 얼마나 밝은지는 `moon.illuminatedFraction`으로 따로 보여 준다.

### 은하수와 천문 현상

밤 추천, 이번 주, 달력이 같은 모양으로 싣는 두 항목이다. 날씨는 보지 않고 해, 달, 별의 위치만 계산한다. 등급과
점수에는 넣지 않는다. 은하수가 뜨지 않는 밤도 별 보기에는 좋은 밤이기 때문이다. 숫자의 근거는 `docs/SCORING.md`의
"은하수와 천문 현상"에 있다.

`milkyWay`는 은하수 중심(궁수자리 A*)이 보이는 시간이다. 하늘이 완전히 어둡고(태양 고도 -18° 아래) 중심이 고도 10°
위에 있는 구간이다. 한국에서는 대략 2월 새벽부터 10월 초저녁까지 보이고, 11월부터 1월까지는 빠진다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `milkyWay.visible` | array | 보이는 구간. 항목은 `start`, `end`이고 분 단위다. 시간순이고 하나 이상이다 |
| `milkyWay.moonless` | array | `visible` 가운데 달이 지평선 아래에 있는 구간. 그동안 달이 내내 떠 있으면 빈 배열이다 |

`events`의 항목은 천문 현상 하나다. 싣는 것은 한국천문연구원이 해마다 내는 "주목할 천문현상"의 유성우와 월식이고,
보라고 권하는 밤도 천문연이 권한 밤이다. 목록은 해마다 손으로 옮겨 적으므로 다음 해의 현상은 천문연 발표(12월 말)
뒤에 생긴다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `id` | string | 현상마다 다른 이름. 예: `2026-geminids` |
| `type` | string | `METEOR_SHOWER` 유성우, `LUNAR_ECLIPSE` 월식 |
| `name` | string | 화면에 적는 이름. 예: `쌍둥이자리 유성우` |
| `peak` | string | 유성우는 극대 예상 시각, 월식은 가장 깊이 가려지는 시각. 분 단위다 |
| `zhr` | integer | 유성우만. 이상적인 조건(복사점이 천정에 있고 맨눈 한계등급 6.5)에서 한 시간에 보일 유성의 수로, IMO 달력의 값이다. 실제로 보이는 수는 이보다 훨씬 적으니 "시간당 몇 개"로 바꿔 적지 않는다 |
| `eclipseKind` | string | 월식만. `TOTAL`, `PARTIAL`, `PENUMBRAL` |
| `start`, `end` | string | 월식만. 반영월식은 반영식, 그 밖에는 부분식의 시작과 끝 |
| `visible` | array | 자리를 아는 응답에만. 유성우는 하늘이 완전히 어둡고 복사점이 고도 10° 위에 있는 구간, 월식은 월식 가운데 달이 떠 있는 구간이다. 그 자리에서 보이지 않으면 빈 배열이다 |
| `moonless` | array | 자리를 아는 응답의 유성우에만. `visible` 가운데 달이 지평선 아래에 있는 구간 |

```json
"milkyWay": {
  "visible": [{ "start": "2026-07-14T21:43:00+09:00", "end": "2026-07-15T01:57:00+09:00" }],
  "moonless": [{ "start": "2026-07-14T21:43:00+09:00", "end": "2026-07-15T01:57:00+09:00" }]
},
"events": [
  {
    "id": "2026-geminids",
    "type": "METEOR_SHOWER",
    "name": "쌍둥이자리 유성우",
    "peak": "2026-12-14T23:00:00+09:00",
    "zhr": 150,
    "visible": [{ "start": "2026-12-14T19:32:00+09:00", "end": "2026-12-15T06:05:00+09:00" }],
    "moonless": [{ "start": "2026-12-14T21:52:00+09:00", "end": "2026-12-15T06:05:00+09:00" }]
  }
]
```

서울에서 본 값이고, 두 항목은 서로 다른 밤의 것이다. `SkyEventsApiTest`가 이 값을 고정한다.

### 다가오는 천문 현상

```
GET /api/v1/recommendations/events?lat=37.5665&lon=126.978
```

오늘 밤부터 다가오는 유성우와 월식을 보라고 권하는 밤의 날짜순으로 준다. 예보를 보지 않아서 예보가 닿지 않는 날의
현상도 미리 알 수 있다. 목록 화면에 "곧 유성우가 온다"를 알리고, 누르면 그 밤을 여는 데 쓴다. `lat`, `lon`은 선택이고,
둘 다 보내야 그 자리에서 보이는 구간과 그 밤의 달이 들어간다. 하나만 보내면 보내지 않은 것으로 본다. 범위를 벗어나면 400이다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `startDate` | string | 오늘 밤의 날짜. 새벽 4시 전에는 전날이다 |
| `latitude`, `longitude` | number | 요청한 위치. 보내지 않았으면 빠진다 |
| `events` | array | 날짜순. 지난 현상은 없고, 목록이 끝났으면 빈 배열이다 |
| `events[].night` | string | 보라고 권하는 밤이 시작하는 날짜 |
| `events[].withinForecast` | boolean | 그 밤이 오늘 밤부터 7일 안에 드는지. `true`면 `/nights/{night}`로 그 밤의 추천을 열 수 있고, `false`면 달력의 그 날짜를 연다 |
| `events[].event` | object | 위 표의 현상. 위치를 보냈으면 `visible`과 유성우의 `moonless`가 들어 있다 |
| `events[].moon` | object | 위치를 보냈을 때만. 그 자리에서 본 그 밤의 달로, 밤 추천의 `moon`과 같다 |
| `events[].source` | string | 값을 옮겨 온 자료 |

```json
{
  "startDate": "2026-12-08",
  "latitude": 37.5665,
  "longitude": 126.978,
  "events": [
    {
      "night": "2026-12-14",
      "withinForecast": true,
      "event": {
        "id": "2026-geminids",
        "type": "METEOR_SHOWER",
        "name": "쌍둥이자리 유성우",
        "peak": "2026-12-14T23:00:00+09:00",
        "zhr": 150,
        "visible": [{ "start": "2026-12-14T19:32:00+09:00", "end": "2026-12-15T06:05:00+09:00" }],
        "moonless": [{ "start": "2026-12-14T21:52:00+09:00", "end": "2026-12-15T06:05:00+09:00" }]
      },
      "moon": {
        "illuminatedFraction": 0.25,
        "waxing": true,
        "rise": "2026-12-15T11:36:00+09:00",
        "set": "2026-12-14T21:52:00+09:00"
      },
      "source": "한국천문연구원 2026년도 주목할 천문현상(12월 14일 밤부터 15일 새벽) https://www.kasi.re.kr/... / IMO Meteor Shower Calendar 2026 ..."
    }
  ]
}
```

위는 `data`의 내용이다.

## 7. 관측지

```
GET /api/v1/spots
```

명소는 두 종류다. `OPEN_SITE`는 밤에 자유롭게 가서 맨눈으로 보는 관측지이고 밤 추천의 후보가 된다.
`FACILITY`는 운영 시간에 프로그램으로 망원경을 보는 천문대와 과학관이고 밤 추천에는 나오지 않는다.

| 쿼리 | 타입 | 설명 |
|---|---|---|
| `lat`, `lon` | number | 중심 좌표. 둘 다 빼면 전체 명소가 온다 |
| `radius` | integer, 10~500 | 반경(km). 좌표만 보내고 빼면 20km로 찾는다 |
| `kind` | string | `OPEN_SITE` 또는 `FACILITY`. 빼면 둘 다 온다. 모르는 값이면 400이다 |

`data`는 배열이고, 조건에 맞는 명소가 없으면 빈 배열이다. 좌표를 보내면 가까운 순으로 온다. 페이지 나눔은 없다.
명소는 41곳이고 관측지가 24곳, 천문대와 과학관이 17곳이다. 목록에서 뺀 곳은 오지 않는다.
미시령 옛길, 벗고개, 운여해변은 차를 대는 자리를 지도에서 특정하지 못해 좌표가 대략의 위치다. `guide`에 그렇게
적혀 있고, 자리를 설명한 글이 `links`의 첫 번째에 있다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `id` | integer | 명소 ID. 북마크의 `spotId`, 밤 추천의 `spotId`와 같은 번호다 |
| `title` | string | 이름 |
| `kind` | string | `OPEN_SITE` 또는 `FACILITY` |
| `viewpoint` | string | 실제로 차를 대고 보는 지점의 이름. 좌표가 가리키는 곳이다. `FACILITY`에서는 빠진다 |
| `address` | string | 번지를 확인하지 못한 곳은 동리까지만 적고 괄호 안에 지점을 적었다 |
| `latitude`, `longitude` | number | `OPEN_SITE`는 `viewpoint`의 좌표, `FACILITY`는 건물의 좌표다 |
| `description` | string | 어떤 곳인지 한두 문장 |
| `guide` | string | 가는 법과 주차. `FACILITY`에서는 운영 시간과 예약 방법이다 |
| `caution` | string | 계절 폐쇄, 조명, 통제 같은 주의 사항. 없으면 빠진다 |
| `links` | array | 참고 링크. 항목은 `title`(그 글의 제목), `url`, `imageUrl`(그 글의 대표 이미지, 없으면 빠진다)이다. 가는 길과 서는 자리를 더 자세히 적은 기사, 관광 안내, 후기이고 `FACILITY`에서는 공식 페이지다. 적어 둔 순서대로 오고, 없으면 빠진다 |
| `points` | array | 이 명소 안에서 서서 보는 자리들. 항목은 `name`, `access`(어떻게 가는지와 어떤 자리인지), `latitude`, `longitude`다. 첫 항목이 차를 대는 곳이고 나머지는 거기서 차로 조금 가거나 30분 안쪽으로 걸어가는 곳이다. 좌표는 아는 자리에만 있다. 자리가 하나뿐인 명소에서는 빠진다 |
| `videos` | array | 이 명소에서 별을 본 유튜브 영상. 항목은 `title`(영상 제목), `channel`(올린 채널), `url`(여는 주소), `thumbnailUrl`(320×180 미리보기 그림), `shortForm`(쇼츠인지)이다. 골라 둔 순서대로 최대 4개가 오고, 영상을 찾지 못한 명소와 시설에서는 빠진다 |
| `tags` | string[] | 명소의 성격 태그 코드. 글자순이고 늘 온다. 태그가 없으면 빈 배열이다. 코드와 화면 문구는 [명소 태그](#명소-태그)에 있다 |
| `bortleScale` | integer | 지금은 모든 명소에서 빠져 있다. 하늘이 얼마나 어두운지는 밤 추천의 `skyBrightness`를 본다 |
| `amenities` | object | 화장실, 주차, 밤샘. 확인한 항목만 있고, 셋 다 확인하지 못한 명소와 `FACILITY`에서는 객체째 빠진다 |
| `amenities.restroom` | string | `AVAILABLE` 있음, `LOCKED_AT_NIGHT` 밤에는 잠김, `NONE` 없음. 확인하지 못했으면 빠진다. `AVAILABLE`은 있다는 근거가 있다는 뜻이고 밤 개방까지 확인한 것은 아니다 |
| `amenities.parking` | string | 주차 규모와 요금을 적은 짧은 글(예: `40면쯤, 무료`). 확인하지 못했으면 빠진다 |
| `amenities.overnight` | string | `CAR_CAMPING_OK` 차박 가능, `NO_CAMPING_COOKING` 야영과 취사 금지. 확인하지 못했으면 빠진다. 국립공원, 도립공원, 군립공원 안의 명소는 자연공원법에 따라 지정된 장소 밖의 야영과 취사가 금지라 `NO_CAMPING_COOKING`이다. 공원 밖이라도 지자체나 관리 주체가 야영(차박)과 취사를 모두 금지한다고 알린 곳도 같은 값이다. 차박 금지만 확인된 곳은 빠진다 |
| `amenities.checkedOn` | string | 세 항목을 마지막으로 확인한 날(`yyyy-MM-dd`). 화장실 개방과 주차 요금은 바뀌는 값이라 화면에서 이 날짜를 함께 보여 줄 수 있다 |
| `thumbnailImage` | string | 사진 주소. 지금은 모든 명소에서 빠져 있다 |

```
GET /api/v1/spots?kind=OPEN_SITE
```

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": [
    {
      "id": 1,
      "title": "강릉 안반데기",
      "kind": "OPEN_SITE",
      "viewpoint": "멍에전망대 주차장",
      "address": "강원특별자치도 강릉시 왕산면 대기리 (멍에전망대)",
      "latitude": 37.62633,
      "longitude": 128.73942,
      "description": "해발 1,100m 고랭지 배추밭 위의 고원이에요. 맨눈으로 은하수가 보이는 곳으로 가장 널리 알려져 있어요.",
      "guide": "멍에전망대 주차장에 대요. 40면쯤이라 주말에는 모자라요. 무료이고 주차장에 화장실이 있어요. 올라가는 산길이 좁고 가팔라요.",
      "caution": "농로에는 주차와 차박이 금지예요. 주민들이 배추를 실어 내는 길이라 주차장만 써 주세요. 텐트와 취사도 안 돼요.",
      "links": [
        {
          "title": "해발 1,100m에서 맨눈으로 은하수 보는 겨울 명소",
          "url": "https://www.ardentnews.co.kr/news/articleView.html?idxno=10300",
          "imageUrl": "https://cdn.ardentnews.co.kr/news/thumbnail/202601/10300_45700_5624_v150.jpg"
        },
        {
          "title": "겨울 차박족으로 몸살 앓는 별의 성지 안반데기",
          "url": "https://v.daum.net/v/Q16NWPhVPS",
          "imageUrl": "https://img1.daumcdn.net/thumb/S800x400/?fname=https://t1.daumcdn.net/news/202311/19/traveltoktok/20231119091009254hsms.jpg"
        }
      ],
      "videos": [
        {
          "title": "4K) 안반데기 3월 은하수 타임랩스",
          "channel": "Han",
          "url": "https://www.youtube.com/watch?v=xEfv8BDCpgw",
          "thumbnailUrl": "https://i.ytimg.com/vi/xEfv8BDCpgw/mqdefault.jpg",
          "shortForm": false
        }
      ],
      "amenities": {
        "restroom": "AVAILABLE",
        "parking": "40면쯤, 무료",
        "overnight": "NO_CAMPING_COOKING",
        "checkedOn": "2026-11-25"
      }
    }
  ]
}
```

`data`는 하나만 남기고 줄였다. `description`, `guide`, `caution`은 화면에 그대로 보여 주는 문장이다.
`links`는 남의 글이라 언제든 사라질 수 있다. 새 창으로 열고, 링크가 없는 곳도 있다는 것을 전제로 그린다.
`imageUrl`은 그 글이 대표 이미지(og:image)로 내건 주소이고 남의 서버에 있는 파일이다. 링크의 미리보기로만 쓰고,
리퍼러를 보내지 않고 부르며(`referrerpolicy="no-referrer"`), 받지 못하면 이미지 없이 그린다.

`videos`는 그곳에서 별을 본 유튜브 영상이다(위 예시는 셋 가운데 하나만 남겼다). 제목과 채널 이름은 유튜브가 알려 준
그대로이고, 영상은 `url`을 새 창으로 열어 유튜브에서 보게 한다. `thumbnailUrl`은 유튜브의 그림 서버(`i.ytimg.com`)에
있다. 영상이 지워지면 이 주소는 오류 대신 120×90의 빈 그림을 돌려주므로, 받은 그림의 너비가 120 이하이면 그 영상은
그리지 않는다.

같은 장소의 이름이 여기서는 `title`, 밤 추천과 북마크에서는 `name`이다.

#### 명소 태그

`tags`는 화면에서 명소를 골라 볼 때 쓰는 성격 표시이고, 코드로 온다. 명소 목록(`/spots`), 밤 추천(`/tonight`,
`/nights/{date}`)과 이번 주(`/week`, `/week/mine`)의 장소에 있고, 늘 오며 해당하는 것이 없으면 빈 배열이다.
`/week`와 `/week/mine`에서는 직접 찍은 위치와 내 장소에도 오는데 이때는 빈 배열이다. 모르는 코드가 오면 건너뛰고 그린다.

| 코드 | 화면 문구 | 뜻 |
|---|---|---|
| `DATE` | 데이트 | 연인과 가는 곳으로 소개한 글이 있다 |
| `PHOTO` | 사진 | 나무, 탑, 다리처럼 별과 함께 찍는 대상이 있다 |
| `NIGHT_VIEW` | 야경 | 도시나 항구, 다리의 불빛이 함께 보인다 |
| `CAMPING` | 캠핑장 | 그 자리나 바로 옆에 공식 야영장이 있다. 노지 차박이 된다는 뜻이 아니다. 차박과 취사는 `amenities.overnight`를 본다 |
| `SEA` | 바다 | 바닷가에 있어 바다가 보인다 |
| `EASY_ACCESS` | 수도권 가까움 | 서울시청에서 차로 120분 안이고 주차 뒤 걷는 길이 15분 안쪽이다 |

### 관측 후기

다녀온 사람이 그 밤이 어땠는지 고르는 것으로 남기고, 원하면 그 밤에 찍은 사진과 영상을 20개까지 붙이며 글을 함께
적는다([사진과 영상 붙이기](#사진과-영상-붙이기)). 후기는 명소 하나나 좌표 하나에 붙는다. 명소 후기는 열린
관측지(`OPEN_SITE`)에만 남길 수 있고, 한 사람이 한 명소의 한 밤에 하나를 남긴다. 좌표 후기는
[좌표 후기와 근처 후기](#좌표-후기와-근처-후기)에 적었다. 밤은 그 밤이 시작한 날짜로 부르고, 아직 오지 않은 밤만 막는다.
지난 밤은 날짜 제한이 없다(2026-11-29까지는 7일 전 밤까지였다).
새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이라, 11월 29일 새벽 2시에 남기는 어젯밤은 `2026-11-28`이다.

| `outcome` | 화면 문구 |
|---|---|
| `CLEAR` | 잘 보였어요 |
| `PARTLY` | 그럭저럭 보였어요 |
| `CLOUDED` | 구름에 가렸어요 |
| `NO_ACCESS` | 들어가지 못했어요 |

| `conditions`의 값 | 화면 문구 |
|---|---|
| `STREETLIGHTS` | 가로등이 켜져 있었어요 |
| `MANY_CARS` | 차가 많았어요 |
| `ICY_ROAD` | 길이 얼었어요 |
| `RESTROOM_LOCKED` | 화장실이 잠겨 있었어요 |

후기 객체는 다음과 같다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `reportId` | integer | 같은 밤에 고쳐 써도 바뀌지 않는다. 지웠다가 다시 남기면 새 번호다 |
| `nightDate` | string | 밤이 시작한 날짜(`YYYY-MM-DD`) |
| `createdAt` | string | 처음 남긴 시각(UTC). 고쳐 써도 바뀌지 않는다. 다녀온 밤(`nightDate`)과 올린 날을 따로 보일 때 쓴다 |
| `spotId` | integer \| null | 후기를 남긴 명소. 좌표 후기는 `null`이다. 프로필에 실린 좌표 후기와, 명소의 `recent`에 든 명소 바로 옆의 좌표 후기가 그렇다 |
| `spotName` | string \| null | 그 명소의 이름. `spotId`가 `null`이면 `null` |
| `memberId` | integer | 남긴 사람의 회원 번호. [프로필](#회원의-프로필)을 여는 데 쓴다 |
| `nickname` | string | 남긴 사람의 지금 닉네임. 닉네임을 바꾸면 지난 후기에도 새 닉네임이 보인다 |
| `moon` | string | 남긴 사람의 달 단계. `NEW`, `CRESCENT`, `HALF`, `GIBBOUS`, `FULL` 가운데 하나다([회원의 프로필](#회원의-프로필)) |
| `outcome` | string | 위의 넷 가운데 하나 |
| `conditions` | array | 위의 값들. 표의 순서로 오고, 없으면 빈 배열이다 |
| `text` | string \| null | 사진과 함께 적은 글. `recent`에서는 보이는 사진이 하나 이상 있고 가려진 사진이 없을 때만 오고, 아니면 `null`이다. `mine`과 남기기의 응답에는 늘 온다 |
| `media` | array | 붙은 사진과 영상 객체. 올린 순서대로. `recent`에는 보이는 것만, `mine`과 남기기의 응답에는 가려진 것도 온다. 올리는 중인 것은 어디에도 없다 |

#### 남기기와 고쳐 쓰기

```
PUT /api/v1/spots/{spotId}/reports/{nightDate}
```

```json
{ "outcome": "PARTLY", "conditions": ["STREETLIGHTS", "ICY_ROAD"], "text": "주차장 왼쪽 끝이 가장 어두웠어요" }
```

`conditions`와 `text`는 빼도 된다. `text`는 2000자까지이고 앞뒤 공백을 떼며, 빼거나 비우면 글이 없어진다(고쳐 쓸 때도
그렇다). 붙은 사진은 고쳐 써도 그대로다. 같은 값을 두 번 보내면 한 번으로 친다. 같은 밤에 이미 남겼으면 보낸 값으로 통째로 바꾼다.
같은 요청을 동시에 여러 번 보내도(재시도, 두 기기) 모두 성공하고 후기는 하나만 남는다.
성공하면 `data`에 후기 객체가 온다.

| 상태 | 경우 |
|---|---|
| 400 | `outcome`이 없다. `outcome`이나 `conditions`에 없는 값을 보냈다. 날짜 형식이 틀렸다. `text`가 2000자를 넘는다 |
| 400 | 날짜가 오늘 밤보다 뒤다 |
| 400 | 체험 시설이나 목록에서 뺀 명소다 |
| 401 | 로그인하지 않았다 |
| 404 | 없는 명소다 |

#### 지우기

```
DELETE /api/v1/spots/{spotId}/reports/{nightDate}
```

그 밤에 내가 남긴 후기를 지운다. 성공하면 `data` 없이 200이다. 그 밤에 내가 남긴
후기가 없으면 404다. 남의 후기는 가리킬 방법이 없으므로 지울 수 없다. 붙은 사진과 영상, 그 신고도 함께 지워진다.
탈퇴하면 그 회원의 후기, 사진과 영상, 장비 묶음, 그 회원이 한 신고가 모두 지워진다.

#### 명소의 후기

```
GET /api/v1/spots/{spotId}/reports
```

로그인하지 않아도 볼 수 있다. 로그인하면 내가 이 명소에 남긴 후기가 `mine`에 함께 온다([4.4](#44-로그인이-선택인-api)의 방식).

| 필드 | 타입 | 설명 |
|---|---|---|
| `spotId` | integer | |
| `total` | integer | 이 명소에 남은 후기의 수 |
| `counts` | object | `outcome`별 후기 수. 네 값이 늘 들어 있다 |
| `recent` | array | 최근 후기 객체. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터 20개까지 |
| `mine` | array | 내가 남긴 후기 객체. 늦은 밤부터. 로그인하지 않았으면 빈 배열 |

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "spotId": 1,
    "total": 3,
    "counts": { "CLEAR": 2, "PARTLY": 0, "CLOUDED": 0, "NO_ACCESS": 1 },
    "recent": [
      {
        "reportId": 14, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z", "spotId": 1, "spotName": "강릉 안반데기", "memberId": 7, "nickname": "별지기", "moon": "HALF", "outcome": "CLEAR", "conditions": [],
        "text": "주차장 왼쪽 끝이 가장 어두웠어요",
        "media": [
          {
            "mediaId": 41,
            "kind": "PHOTO",
            "url": "https://img.byeolbolil.com/reports/14/0f6c2d1e-5b7a-4c1e-9d0b-6f1f6a1f2c3d.jpg",
            "thumbUrl": "https://img.byeolbolil.com/reports/14/0f6c2d1e-5b7a-4c1e-9d0b-6f1f6a1f2c3d-s.jpg",
            "contentType": "image/jpeg",
            "width": 2048,
            "height": 1365,
            "durationSeconds": null,
            "shot": { "camera": "SONY ILCE-7M4", "lens": "FE 14mm F1.8 GM", "iso": 3200,
                      "exposureSeconds": 15.0, "fNumber": 1.8, "focalLengthMm": 14.0 },
            "gear": { "name": "A7M4 + 14mm", "body": "Sony A7M4", "lens": "14mm f/1.8", "extras": "삼각대" },
            "hidden": false
          }
        ]
      },
      { "reportId": 13, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z", "spotId": 1, "spotName": "강릉 안반데기", "memberId": 9, "nickname": "지나가는 사람", "moon": "CRESCENT", "outcome": "CLEAR", "conditions": ["STREETLIGHTS"], "text": null, "media": [] },
      { "reportId": 12, "nightDate": "2026-11-25", "createdAt": "2026-11-26T12:00:00Z", "spotId": 1, "spotName": "강릉 안반데기", "memberId": 7, "nickname": "별지기", "moon": "HALF", "outcome": "NO_ACCESS", "conditions": ["ICY_ROAD"], "text": null, "media": [] }
    ],
    "mine": []
  }
}
```

없는 명소는 404, 체험 시설이나 목록에서 뺀 명소는 400이다. 이 목록에는 그 명소의 후기만 온다. 근처의 다른 후기는
[근처 후기](#근처-후기)로 따로 받는다.

명소 바로 옆의 좌표 후기도 이 명소의 후기로 센다(2026-12-03부터). 위치를 공개했고 신고로 거두지 않은 좌표 후기
가운데, 정확한 자리에서 명소 좌표나 명소의 서는 자리(`points`)까지 가장 가까운 거리가 300m 안인 것이다. 두 명소가 다
300m 안이면 더 가까운 명소 하나에만 든다. 이런 후기는 `total`, `counts`, `recent`에 들고, `recent`에서는
`spotId`와 `spotName`이 `null`이다(저장된 후기는 좌표 후기 그대로라서다). `mine`에는 들지 않는다. `mine`은 이 명소의
주소(`PUT`, `DELETE /api/v1/spots/{spotId}/reports/{nightDate}`)로 고치고 지우는 후기이고, 바로 옆의 좌표 후기는
`/api/v1/reports/{reportId}`로 고치고 지운다. 위치를 공개하지 않은 좌표 후기는 바로 옆이어도 세지 않는다. 명소 이름이
붙으면 그 명소의 300m 안이라는 것이 드러나서다. 이유는 `docs/decisions.md` 2026-12-03 "명소 바로 옆의 좌표 후기"에 있다.

#### 좌표 후기와 근처 후기

지도에서 고른 자리처럼 명소가 아닌 곳에도 후기를 남긴다. 좌표 후기는 "정확한 위치 공개"(`locationPublic`)를 고르고
기본은 끔이다. 끄면 남에게는 지역 이름(`areaName`, 예: "강릉시 왕산면")과 대략의 거리만 보이고 좌표는 응답 어디에도
실리지 않는다. 근처 찾기, 거리, 지도 레이어는 공개하지 않은 후기를 그 좌표가 든 0.02도 칸(약 2km)의 가운데에 있는
것으로 보고 잰다. 정확한 좌표로 반경을 거르면 중심을 옮겨 가며 물어 자리를 좁혀 낼 수 있어서다. 명소 후기의 자리는
명소 좌표이고 늘 보인다. 결정의 이유는 `docs/decisions.md` 2026-11-29 "근처 후기와 좌표 후기"에 있다.

자리가 함께 있는 후기 객체(아래 API가 모두 쓴다)는 위의 후기 객체에 다음을 더한 것이다. 명소 이름은 `spotName` 대신
`spotTitle`로 온다. 작성자의 `memberId`와 `moon`은 위의 후기 객체와 같아서, 근처와 전국 목록에서도 닉네임 옆에 달을
붙이고 프로필을 열 수 있다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `createdAt` | string | 처음 남긴 시각(UTC). 고쳐 써도 바뀌지 않는다 |
| `memberId` | integer | 남긴 사람의 회원 번호. [프로필](#회원의-프로필)을 여는 데 쓴다 |
| `moon` | string | 남긴 사람의 달 단계([회원의 프로필](#회원의-프로필)) |
| `spotId`, `spotTitle` | integer, string \| null | 명소 후기면 그 명소. 좌표 후기는 `null`이다. 명소 바로 옆이라 그 명소의 `here`에 든 좌표 후기도 `null`이고, 고치고 지우는 것도 좌표 후기와 같다 |
| `areaName` | string \| null | 좌표 후기의 지역 이름(행정구역만). 남길 때 찾고, 지명 서버가 답하지 않거나 바쁘거나 행정구역을 모르는 곳이면 `null`로 저장한 뒤 고칠 때 다시 찾는다. 명소 후기는 `null` |
| `locationPublic` | boolean | 남에게 정확한 자리가 보이는지. 명소 후기는 늘 `true`. 붙은 사진이 신고로 가려진 좌표 후기는 공개로 남겼어도 `false`다(내 후기에서도) |
| `latitude`, `longitude` | number \| null | 자리. `locationPublic`이 `false`인 남의 후기에서는 `null`. 내 후기에는 늘 온다 |
| `distanceKm` | integer \| null | 중심에서 대략의 거리. 1km 단위로 올리고 가장 가까워도 1이다. 근처 후기의 `nearby`에만 오고 나머지는 `null` |
| `mine` | boolean | 내가 남긴 후기인지 |

`text`와 `media`는 위와 같아서, 남의 후기에는 보이는 사진이 있을 때만 글이 오고 내 후기에는 다 온다.

##### 좌표에 후기 남기기

```
POST /api/v1/reports
```

```json
{ "latitude": 37.6227, "longitude": 128.7392, "nightDate": "2026-11-28", "outcome": "CLEAR",
  "conditions": ["MANY_CARS"], "text": "길가 공터에 차를 댔어요", "locationPublic": false }
```

`latitude`, `longitude`, `nightDate`, `outcome`은 필수다. `locationPublic`을 빼면 `false`다. 같은 사람이 같은 밤에
1km 안에 남긴 좌표 후기가 있으면 새로 만들지 않고, 가장 가까운 그 후기를 새 자리와 보낸 값으로 통째로 바꾼다
(`reportId`가 그대로다). 같은 요청이 동시에 와도 하나만 남는다. 성공하면 `data`에 자리가 함께 있는 후기 객체가 온다.
새로 만드는 좌표 후기는 한 사람이 한국 시간 하루(자정부터)에 10개까지다. 고쳐 쓰는 것은 세지 않고, 지운 후기도 센다.

| 상태 | 경우 |
|---|---|
| 400 | 좌표, `nightDate`, `outcome`이 없거나 범위 밖이다. 한국 밖의 좌표다. 아직 오지 않은 밤이다 |
| 401 | 로그인하지 않았다 |
| 429 | 오늘 새로 남길 수 있는 10개를 넘었다 |

##### 후기 하나

```
GET /api/v1/reports/{reportId}
```

로그인하지 않아도 볼 수 있다. 지도에서 "위치 보기"로 옮겨 갈 자리를 받을 때 쓴다. 없으면 404다.

##### 명소별 최근 사진

```
GET /api/v1/reports/photos/summary?spotIds=1,2,3
```

후보 목록의 줄에 작은 사진을 붙이고 장소 화면 맨 위에 실제 사진을 보이려고, 여러 명소의 사진을 한 번에 받는다.
로그인하지 않아도 된다. 밤 추천 응답에는 싣지 않았고 따로 불러야 한다(docs/decisions.md 2026-11-30).

| 쿼리 | 타입 | 설명 |
|---|---|---|
| `spotIds` | string | 명소 ID를 쉼표로 구분. 중복을 뺀 수가 1~50개. 빠졌거나 비었거나 양의 정수가 아닌 값이 있거나 50개를 넘으면 400 |

`data.spots`는 사진이 있는 명소만 보낸 순서대로 담는다. 사진이 하나도 없는 명소와 없는 명소 번호는 그냥 빠진다(404가
아니다). 센 것과 보내는 것은 남에게 보이는 사진, 곧 올리기가 끝났고 신고로 가려지지 않은 사진이며 영상은 뺀다.
명소 후기와 그 명소 바로 옆의 좌표 후기([명소의 후기](#명소의-후기)와 같은 기준)에 붙은 사진이다. 다른 좌표 후기의
사진은 들어 있지 않다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `spotId` | integer | 명소 ID |
| `photoCount` | integer | 남에게 보이는 사진 수 |
| `latest` | array | 다녀온 밤이 늦은 사진부터 최대 5개. 같은 밤이면 나중에 올린 것이 먼저 |

`latest`의 사진 객체는 아래와 같다. `url`과 `thumbUrl`은 후기의 사진 객체와 같은 주소다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `mediaId`, `reportId` | integer | 사진과 붙은 후기의 ID |
| `url`, `thumbUrl` | string | 본 파일(긴 변 2048px)과 작은 사진(긴 변 480px) |
| `width`, `height` | integer | 본 파일의 가로, 세로 픽셀 |
| `nickname` | string | 올린 사람 |
| `nightDate` | string | 다녀온 밤. `yyyy-MM-dd` |

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "spots": [
      {
        "spotId": 1,
        "photoCount": 12,
        "latest": [
          {
            "mediaId": 31, "reportId": 14,
            "url": "https://img.byeolbolil.com/reports/14/0f6c2d1e-5b7a-4c1e-9d0b-6f1f6a1f2c3d.jpg",
            "thumbUrl": "https://img.byeolbolil.com/reports/14/0f6c2d1e-5b7a-4c1e-9d0b-6f1f6a1f2c3d-s.jpg",
            "width": 2048, "height": 1365, "nickname": "별지기", "nightDate": "2026-11-27"
          }
        ]
      }
    ]
  }
}
```

##### 고치기와 지우기

```
PUT /api/v1/reports/{reportId}
DELETE /api/v1/reports/{reportId}
```

```json
{ "outcome": "CLEAR", "conditions": [], "text": null, "locationPublic": true, "latitude": 37.6231, "longitude": 128.7388 }
```

`outcome`, `conditions`, `text`는 명소 후기의 고쳐 쓰기처럼 통째로 바꾼다. `locationPublic`과
`latitude`, `longitude`는 보낸 것만 바꾸고, 위도와 경도는 함께 보낸다. 사진의 GPS로 자리를 맞출 때 이걸로 옮긴다.
옮기면 지역 이름을 새로 찾고, 한국 밖으로는 옮길 수 없다(400). 명소 후기도 이 주소로 고르는 것과 글을 고치고 지울 수
있지만, 위치와 공개 여부를 보내면 400이다. 남의 후기는 403, 없는 후기는 404다. 지우면 붙은 사진과 영상도 지워진다.

##### 근처 후기

```
GET /api/v1/reports/nearby?spotId=1
GET /api/v1/reports/nearby?lat=37.62&lon=128.74&radiusKm=5&page=0
```

| 쿼리 | 타입 | 설명 |
|---|---|---|
| `spotId` | integer | 중심으로 삼을 명소. 주면 `lat`, `lon`은 쓰지 않는다 |
| `lat`, `lon` | number | 중심 좌표. `spotId`가 없으면 둘 다 필수 |
| `radiusKm` | integer | 반경. 1~30, 빼면 5 |
| `page` | integer | `nearby`의 쪽 번호. 0부터, 빼면 0 |

로그인하지 않아도 볼 수 있다. 다른 장소의 현장 사정이 이 장소 이야기로 읽히지 않도록 명소를 중심으로 물으면 그 명소의
후기는 `here`에 따로 오고 `nearby`에서는 빠진다. 명소 바로 옆의 좌표 후기([명소의 후기](#명소의-후기)와 같은 기준)도
`here`에 오고 `nearby`에서 빠진다. 이 후기는 `spotId`가 `null`이고 정확한 좌표가 온다(위치를 공개한 후기만 들기 때문이다).
`here`는 명소의 후기 `recent`와 같은 후기들이다. 좌표로 물으면 지금처럼 모두 `nearby`에 온다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `latitude`, `longitude` | number | 중심. `spotId`로 물으면 명소 좌표 |
| `radiusKm` | integer | 쓴 반경 |
| `spotId` | integer \| null | 중심 명소 |
| `here` | array | 중심 명소의 후기와 그 명소 바로 옆의 좌표 후기. 늦은 밤부터 20개까지. 쪽과 상관없이 같고, 좌표로 물었으면 빈 배열 |
| `nearby` | array | 반경 안의 다른 후기. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터 한 쪽에 20개 |
| `page`, `hasNext` | integer, boolean | `nearby`의 쪽 번호와 다음 쪽이 있는지 |

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "latitude": 37.62633, "longitude": 128.73942, "radiusKm": 5, "spotId": 1,
    "here": [
      { "reportId": 13, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z", "memberId": 9, "nickname": "지나가는 사람", "moon": "CRESCENT",
        "outcome": "CLEAR", "conditions": [], "text": null, "media": [],
        "spotId": 1, "spotTitle": "강릉 안반데기", "areaName": null, "locationPublic": true,
        "latitude": 37.62633, "longitude": 128.73942, "distanceKm": null, "mine": false }
    ],
    "nearby": [
      { "reportId": 21, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z", "memberId": 7, "nickname": "별지기", "moon": "HALF",
        "outcome": "CLEAR", "conditions": [], "text": null, "media": [],
        "spotId": null, "spotTitle": null, "areaName": "강릉시 왕산면", "locationPublic": false,
        "latitude": null, "longitude": null, "distanceKm": 3, "mine": false }
    ],
    "page": 0, "hasNext": false
  }
}
```

중심이 없으면 400, 반경이나 쪽 번호가 범위 밖이면 400, 없는 명소는 404다.

##### 전국 최근 후기

```
GET /api/v1/reports/recent?page=0
```

모든 후기를 처음 남긴 시각이 늦은 것부터 한 쪽에 20개씩 준다. 다녀온 밤의 순서가 아니다. `data`는 `page`, `hasNext`,
`reports`(자리가 함께 있는 후기 객체, `distanceKm`은 `null`)다. 로그인하지 않아도 볼 수 있다.

##### 지도의 후기 레이어

```
GET /api/v1/reports/map
```

후기가 있는 자리와 수를 한 번에 준다. 멀리서 수로 묶는 것은 클라이언트가 한다. 로그인이 필요 없다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `points` | array | 정확한 자리가 보이는 후기. 명소 후기는 명소마다, 위치를 공개한 좌표 후기는 좌표마다 하나. 명소 바로 옆의 좌표 후기([명소의 후기](#명소의-후기)와 같은 기준)는 따로 점을 두지 않고 그 명소의 항목에 센다. 명소 후기가 없던 명소면 명소 좌표에 항목이 새로 생긴다. 항목은 `spotId`, `spotTitle`(좌표 후기면 `null`), `latitude`, `longitude`(명소 항목은 명소 좌표), `count` |
| `areas` | array | 위치를 공개하지 않았거나 신고로 위치를 거둔 좌표 후기. 지역 이름과 0.1도 칸(약 11km)이 같은 것마다 하나이고(같은 이름의 동이 여러 도시에 있어서다), 이름을 모르는 후기는 0.02도 칸마다 하나. 항목은 `areaName`(모르면 `null`), `latitude`, `longitude`(그 지역 후기들이 든 칸 가운데의 평균), `count` |

```json
{
  "points": [
    { "spotId": 1, "spotTitle": "강릉 안반데기", "latitude": 37.62633, "longitude": 128.73942, "count": 2 },
    { "spotId": null, "spotTitle": null, "latitude": 37.645, "longitude": 128.73942, "count": 1 }
  ],
  "areas": [
    { "areaName": "강릉시 왕산면", "latitude": 37.57, "longitude": 128.62, "count": 2 }
  ]
}
```

#### 회원의 프로필

```
GET /api/v1/members/{memberId}/profile?page=0&size=20
```

후기의 닉네임을 누르면 여는 화면이 쓴다. 로그인하지 않아도 볼 수 있다. 순위나 점수는 없고, 달 모양 하나로만 많이
다녀온 사람을 알아본다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `memberId` | integer | |
| `nickname` | string | 지금 닉네임 |
| `moon` | string | 달 단계. 아래 표 |
| `nights` | integer | 다녀온 밤의 수. 같은 밤에 여러 곳에 남겨도 한 밤이다. 7일이 지난 후기도 센다 |
| `photos` | integer | 남에게 보이는 사진의 수. 가려진 것, 올리는 중인 것, 영상은 세지 않는다 |
| `page`, `size` | integer | 이 쪽의 번호(0부터)와 크기 |
| `hasNext` | boolean | 다음 쪽이 있는지 |
| `reports` | array | 그 사람의 후기 객체. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터. 남에게 보이는 모습이다(`text`와 `media`의 규칙은 `recent`와 같다). 좌표 후기도 오고, 그때는 `spotId`와 `spotName`이 `null`이다 |

| `moon` | 다녀온 밤 |
|---|---|
| `NEW` | 0 |
| `CRESCENT` | 1~4 |
| `HALF` | 5~14 |
| `GIBBOUS` | 15~29 |
| `FULL` | 30 이상 |

`size`는 1~50이고 기본 20이다. 범위를 벗어난 `size`와 음수이거나 10000을 넘는 `page`는 오류 없이 기본값이나 가장자리 값으로 읽는다(넘는 쪽은 빈 목록이다).
다음 쪽은 같은 주소에 `page`만 올려 부른다. 합계는 부를 때마다 다시 세어 오므로 쪽마다 같은 값이다.
`memberId`는 후기 객체에 실려 오는 값을 그대로 쓴다. 없거나 탈퇴한 회원, 후기를 한 번도 남기지 않은 회원은 404다(후기 작성자만 프로필이 있다). 탈퇴하면 후기와 사진이 모두
지워지므로 프로필도 함께 사라진다.

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "memberId": 7, "nickname": "별지기", "moon": "HALF", "nights": 8, "photos": 12,
    "page": 0, "size": 20, "hasNext": false,
    "reports": [
      { "reportId": 14, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z", "spotId": 1, "spotName": "강릉 안반데기", "memberId": 7,
        "nickname": "별지기", "moon": "HALF", "outcome": "CLEAR", "conditions": [], "text": null, "media": [] }
    ]
  }
}
```

#### 사진과 영상 붙이기

그 밤의 후기를 먼저 남긴 사람이 그 후기에 붙인다. 후기 없이 사진만 올리지는 않는다. 서버는 파일을 받지 않는다.
업로드 주소를 받아 클라이언트가 저장소(Cloudflare R2)에 바로 올리고, 다 올린 뒤 서버에 알린다.

1. `POST /api/v1/spots/{spotId}/reports/{nightDate}/media`로 업로드 주소 둘을 받는다. 좌표 후기는
   `POST /api/v1/reports/{reportId}/media`로 받는다. 이 주소는 명소 후기에도 쓸 수 있고, 남의 후기면 403이다.
2. `uploadUrl`에 본 파일을, `thumbUploadUrl`에 작은 사진을 `PUT` 한다. 헤더는 `Content-Type` 하나만 붙인다.
   본 파일은 응답의 `contentType`, 작은 사진은 `image/jpeg`이다. 크기와 형식이 서명에 들어 있어서, 알려 준 것과
   다른 파일은 저장소가 403으로 거절한다. 주소는 15분 뒤 만료된다.
3. `POST /api/v1/media/{mediaId}/complete`로 알린다. 서버가 두 파일의 크기와 형식을 확인하고 후기에 붙인다.

알리지 않은 자리는 하루 뒤 파일과 함께 지워진다. 올리다 그만둘 때는 `DELETE /api/v1/media/{mediaId}`로 바로
지우면 후기의 자리가 비워진다. 하루 개수는 돌아오지 않는다. 지운 뒤 남은 업로드 주소로 올린 파일은 주소가 끝나고
한 시간 안에 서버가 지운다.

| 규칙 | 값 |
|---|---|
| 개수 | 후기 하나에 사진과 영상을 합쳐 20개. 올리는 중인 것도 센다 |
| 하루 | 한 사람이 한국 시간 자정부터 받은 업로드 주소로 센다. 사진 60장, 영상 다섯 개. 지운 것도 센다 |
| 사진 | `image/jpeg`, 3MB까지. 클라이언트가 긴 변 2048px로 줄여 다시 저장한다. 다시 저장하면서 위치 정보가 빠진다 |
| 작은 사진 | `image/jpeg`, 512KB까지. 사진은 긴 변 480px로 줄인 것, 영상은 클라이언트가 뜬 첫 화면 |
| 영상 | `video/mp4`나 `video/quicktime`, 50MB, 30초까지. 서버는 변환하지 않고 받은 파일을 그대로 둔다. 클라이언트가 올리기 전에 파일 안의 촬영 위치(`udta/©xyz`, `loci`, `XMP_`, `meta`의 `com.apple.quicktime.location.*` 값)를 지운다 |

요청 본문:

| 필드 | 타입 | 설명 |
|---|---|---|
| `kind` | string | 필수. `PHOTO`나 `VIDEO` |
| `contentType` | string | 필수. 본 파일의 형식 |
| `size` | integer | 필수. 본 파일의 바이트 수 |
| `thumbSize` | integer | 필수. 작은 사진의 바이트 수 |
| `width`, `height` | integer | 필수. 본 파일의 픽셀 |
| `durationSeconds` | number | 영상이면 필수. 30.5초까지는 반올림 오차로 본다 |
| `shot` | object | 선택. 사진 파일에서 읽은 촬영 정보. `camera`, `lens`(각 40자까지), `iso`, `exposureSeconds`(초), `fNumber`, `focalLengthMm`. 모르는 칸은 뺀다. 위치는 받지 않는다 |
| `gearSetId` | integer | 선택. 고른 장비 묶음. 그 묶음의 지금 값이 사진에 옮겨 적힌다 |

```json
{
  "kind": "PHOTO", "contentType": "image/jpeg", "size": 1843200, "thumbSize": 61440, "width": 2048, "height": 1365,
  "shot": { "camera": "SONY ILCE-7M4", "lens": "FE 14mm F1.8 GM", "iso": 3200, "exposureSeconds": 15, "fNumber": 1.8, "focalLengthMm": 14 },
  "gearSetId": 3
}
```

응답 `data`:

| 필드 | 타입 | 설명 |
|---|---|---|
| `mediaId` | integer | 완료를 알릴 때 쓴다 |
| `uploadUrl` | string | 본 파일을 `PUT` 할 주소 |
| `contentType` | string | 본 파일을 올릴 때 보낼 `Content-Type` |
| `thumbUploadUrl` | string | 작은 사진을 `PUT` 할 주소 |
| `expiresAt` | string | 두 주소가 만료되는 시각(UTC) |

`complete`는 붙은 사진이나 영상 객체를 돌려준다. 이미 붙었으면 그대로 돌려준다. 파일이 아직 없으면 400이고 자리는 남아
다시 알릴 수 있다. 올라간 크기나 형식이 다르면 400이고 자리와 파일이 지워진다.

사진이나 영상 객체:

| 필드 | 타입 | 설명 |
|---|---|---|
| `mediaId` | integer | |
| `kind` | string | `PHOTO`나 `VIDEO` |
| `url` | string | 본 파일의 공개 주소 |
| `thumbUrl` | string | 작은 사진의 공개 주소. 영상이면 첫 화면 |
| `contentType` | string | 본 파일의 형식 |
| `width`, `height` | integer | 본 파일의 픽셀 |
| `durationSeconds` | number \| null | 영상의 길이. 사진이면 `null` |
| `shot` | object \| null | 촬영 정보. 사진 파일에 없었으면 `null`. 안의 칸도 모르면 `null` |
| `gear` | object \| null | 올릴 때 고른 장비 묶음의 그때 값(`name`, `body`, `lens`, `extras`). 묶음을 고치거나 지워도 바뀌지 않는다. 고르지 않았으면 `null` |
| `hidden` | boolean | 신고가 쌓여 가려졌는지. `mine`에서만 `true`일 수 있다 |

#### 신고

```
POST /api/v1/media/{mediaId}/flags
```

```json
{ "reason": "AD" }
```

| `reason` | 화면 문구 |
|---|---|
| `UNRELATED` | 관계없는 사진 |
| `AD` | 광고 |
| `ABUSE` | 욕설 |
| `OFFENSIVE` | 불쾌한 사진 |
| `PRIVATE_LOCATION` | 사유지나 개인 위치 |

내용 자체가 부적절할 때만 받는다. 장비나 글이 실제와 다르다는 것으로는 받지 않는다. 한 사람이 한 장에 한 번, 남이 올린
것만 신고한다. 세 건이 쌓이면 가려져 `recent`에서 빠지고, 그 후기의 글도 남에게 보이지 않는다. 글은 따로 신고하지 않고
사진과 함께 신고된 것으로 본다. 좌표 후기라면 정확한 위치도 남에게서 거둬 공개하지 않은 후기처럼 지역 이름과 대략의
거리만 보인다. 관리자가 그 후기의 가려진 사진을 모두 되살리면 돌아온다. 사진이 없는 좌표 후기는 신고할 수 없다.
성공하면 `data` 없이 200이다.

#### 가려진 사진 (관리자)

관리자 화면은 따로 없고 이 API를 직접 부른다. 관리자가 아니면 403이다.

- `GET /api/v1/admin/media/hidden`: 가려진 것을 늦게 올린 것부터 준다. 항목마다 `media`(위의 객체), `reportId`,
  `spotId`, `spotName`(좌표 후기면 둘 다 `null`), `areaName`(좌표 후기의 지역 이름), `nightDate`, `memberId`,
  `nickname`, `text`, `flags`(사유별 신고 수)가 온다.
- `POST /api/v1/admin/media/{mediaId}/restore`: 다시 보이게 하고 쌓인 신고를 비운다.
- `DELETE /api/v1/admin/media/{mediaId}`: 자리와 파일을 지운다.

## 8. 지명 검색

이름으로 좌표를 찾거나 좌표가 어느 지역인지 알아낸다. 웹은 지도의 검색창, 출발 위치 정하기, 지도에서 고른 위치에
이름 붙이기에 쓴다. 한국 안만 찾는다. 로그인이 필요 없다.

### 이름으로 찾기

```
GET /api/v1/geocode/search?q=화악산
```

| 쿼리 | 타입 | 설명 |
|---|---|---|
| `q` | string, 2~50자 | 찾을 이름. 필수 |

`data`는 배열이고 최대 8개다. 찾은 곳이 없으면 빈 배열이다. 이름뿐 아니라 지번이나 도로명 주소로도 찾을 수 있다.

서버는 두 곳에 묻는다. OpenStreetMap은 시, 군, 읍면동과 산을 잘 알고, 카카오 로컬은 전망대, 주차장, 공원 같은 국내
장소와 주소를 잘 안다. 순서는 OpenStreetMap의 지역과 산 세 곳까지, 카카오가 찾은 주소 두 곳까지, 카카오의 목적지
(관광지, 공원, 역, 주차장), OpenStreetMap의 남은 지역과 산, 카카오의 나머지(숙소, 가게), OpenStreetMap의 나머지(역,
정류장, 도로, 학교)다. 같은 이름이 1km 안에 여럿이면 앞의 하나만 온다. 한쪽이 답하지 않으면 다른 쪽의 결과만 오고,
둘 다 답하지 않을 때만 503이다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `name` | string | 이름. 주소로 찾은 결과는 정리된 전체 주소가 이름이다 |
| `address` | string | 같은 이름을 구분하는 행정구역. 모르면 빈 문자열이다 |
| `latitude`, `longitude` | number | |
| `source` | string | 결과의 출처. `OSM`(OpenStreetMap) 또는 `KAKAO`(카카오 로컬). 목록에 출처를 적는 데 쓴다 |

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": [
    { "name": "화악산", "address": "경기도 가평군 북면", "latitude": 37.9946674, "longitude": 127.5034314, "source": "OSM" },
    { "name": "화악산 출입로", "address": "경기 가평군 북면 화악리", "latitude": 37.9918266, "longitude": 127.5239149, "source": "KAKAO" }
  ]
}
```

입력하는 도중에 불러도 된다. 다만 글자마다 부르지 말고 입력이 0.3초쯤 멈췄을 때 부른다. OpenStreetMap의 결과는
서버가 하루 동안 기억하고, 카카오의 결과는 기억하지 않고 매번 새로 받는다.

결과를 보여 주는 화면에는 출처를 적는다. `OSM`이 섞여 있으면 "© OpenStreetMap contributors", `KAKAO`가 섞여 있으면
카카오에서 온 결과라는 것을 적는다.

### 좌표의 지역 이름

```
GET /api/v1/geocode/reverse?lat=37.623&lon=128.739
```

| 쿼리 | 타입 | 설명 |
|---|---|---|
| `lat`, `lon` | number | 둘 다 필수 |

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": { "name": "강릉시 왕산면" }
}
```

`name`은 가장 작은 행정구역 둘이다. 바다 한가운데처럼 10km 안에 아무것도 없으면 `name`이 빠지고 `data`는 빈
객체다. 서버는 좌표를 소수 셋째 자리(100m쯤)로 줄여서 찾는다.

### 오류

| 상태 | 경우 |
|---|---|
| 400 | `q`가 없거나 2자보다 짧거나 50자보다 길다. `lat`, `lon`이 없거나 범위를 벗어났다 |
| 429 | 서버가 지명 데이터 소스에 보내는 요청이 한도에 닿았다. 1초쯤 뒤에 다시 보낸다 |
| 503 | 지명 데이터 소스가 답하지 않는다 |

검색이 실패해도 추천과 지도는 그대로 쓸 수 있어야 한다. 검색창에만 실패를 알리고 나머지 화면은 막지 않는다.

### 출처 표기

지명 데이터는 OpenStreetMap이고 [Photon](https://photon.komoot.io/)으로 찾는다. OpenStreetMap은 ODbL이라
검색 결과를 보여 주는 화면에 "© OpenStreetMap contributors"를 적어야 한다. OpenStreetMap 기반 지도를 함께
보여 주고 있어 지도에 이미 이 표기가 있으면 따로 더 적지 않아도 된다.

## 9. 구름 지도

지도에 구름이 어디에 끼는지 그리는 데 쓰는 격자 예보다. 한국과 주변 바다(위도 32.6°~39.0°, 경도 124.2°~131.0°)를
0.4° 간격으로 나눈 17줄 18칸, 306점의 시간별 총운량을 준다. 로그인이 필요 없다.

```
GET /api/v1/clouds/nights/{date}
```

`{date}`는 밤이 시작하는 날짜(`yyyy-MM-dd`)다. 밤 추천 응답의 `date`를 그대로 넣으면 된다. 그날 저녁 5시부터
다음 날 아침 8시 전까지 한 시간 간격으로 최대 15개가 온다. 예보가 닿지 않는 날짜면 오류가 아니라 `hours`가
빈 배열이다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `date` | string | 요청한 날짜 |
| `source` | string | 예보 출처. 지금은 `OPEN_METEO`뿐이다 |
| `issuedAt` | string | 예보 모델이 계산을 시작한 시각(UTC). 확인하지 못했으면 빠진다 |
| `grid.south`, `grid.west` | number | 남서쪽 모서리 격자점의 위도와 경도 |
| `grid.step` | number | 줄과 칸 사이의 간격(도) |
| `grid.rows`, `grid.columns` | integer | 줄(남→북)과 칸(서→동)의 수 |
| `hours[].time` | string | 이 시각부터 1시간. 밤 추천의 `hours[].time`과 같은 형식이다 |
| `hours[].cloudCover` | integer[] | 총운량(%). 길이는 `rows × columns`이고 남쪽 줄부터, 줄 안에서는 서쪽부터 적는다 |

`cloudCover[i]`의 좌표는 위도 `south + step × floor(i / columns)`, 경도 `west + step × (i % columns)`다.

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "date": "2026-11-24",
    "source": "OPEN_METEO",
    "issuedAt": "2026-11-23T06:00:00Z",
    "grid": { "south": 32.6, "west": 124.2, "step": 0.4, "rows": 17, "columns": 18 },
    "hours": [
      { "time": "2026-11-24T17:00:00+09:00", "cloudCover": [96, 2, 9] }
    ]
  }
}
```

`hours`는 하나만 남기고 `cloudCover`도 앞의 셋만 남겼다. 실제로는 시각마다 306개가 온다.

쓸 때 알아 둘 것:

- 격자 간격이 약 40km다. 구름의 모양이 아니라 어느 쪽이 흐린지, 밤사이 구름대가 어디로 가는지를 보는 용도다.
  그릴 때는 점 사이를 선형으로 잇기만 한다. 이웃 점과 평균을 내 고르게 하면 구름대의 경계가 한 칸씩 번져서
  맑은 곳까지 구름이 덮인 것처럼 보인다.
- 장소의 판정에는 쓰지 않는다. 장소가 맑은지는 밤 추천 응답의 그 장소 값으로 본다. 두 값은 같은 모델에서
  나오지만 뽑은 지점이 달라 어긋날 수 있다.
- 서버는 모델이 새로 돌 때(6시간마다)만 격자를 다시 받는다. 그 사이에는 여러 번 불러도 같은 값이다.
- 웹 메르카토르 지도에 그림으로 얹을 때는 그림의 세로축을 위도가 아니라 메르카토르 y에 비례하게 그려야 한다.
- 받지 못하면 503이다. 구름 그림 없이도 지도와 추천은 쓸 수 있어야 한다.
- 출처 표기는 밤 추천과 같다([6장](#예보-출처-표기)). Open-Meteo, CC BY 4.0이다.

## 10. 북마크

화면에서는 "내 장소"라고 부른다. 모두 액세스 토큰이 필요하다. 두 가지가 있다.

- `SPOT`: 서비스에 등록된 명소를 저장한 것. 좌표와 주소는 명소의 값을 따른다.
- `CUSTOM`: 직접 찍은 위치. 좌표와 주소를 저장할 때 보낸다.

### 북마크 객체

| 필드 | 타입 | 설명 |
|---|---|---|
| `bookmarkId` | integer | |
| `type` | string | `SPOT` 또는 `CUSTOM` |
| `spotId` | integer 또는 null | `CUSTOM`이면 `null` |
| `name` | string | 사용자가 붙인 이름 |
| `latitude`, `longitude` | number | |
| `address` | string | |
| `memo` | string 또는 null | |
| `alertEnabled` | boolean | 이 장소에 좋은 밤 알림을 보내는지. 저장하면 `true`로 시작한다 |

### 목록

```
GET /api/v1/bookmarks
```

`data`는 북마크 객체의 배열이다. 없으면 빈 배열이다.

### 추가

```
POST /api/v1/bookmarks
```

| 필드 | 타입 | `SPOT` | `CUSTOM` | 설명 |
|---|---|---|---|---|
| `type` | string | 필수 | 필수 | |
| `name` | string | 필수 | 필수 | 50자까지. 명소 이름을 자동으로 채워 주지 않는다 |
| `spotId` | integer | 필수 | 쓰지 않음 | |
| `latitude`, `longitude` | number | 쓰지 않음 | 필수 | |
| `address` | string | 쓰지 않음 | 필수 | |
| `memo` | string | 선택 | 선택 | 500자까지 |

```json
{ "type": "SPOT", "spotId": 1, "name": "안반데기" }
```

```json
{
  "type": "CUSTOM",
  "name": "우리집 옥상",
  "latitude": 37.55,
  "longitude": 126.91,
  "address": "서울 마포구",
  "memo": "남쪽이 트여 있다"
}
```

성공하면 `data`에 만들어진 북마크 객체가 온다.

| 상태 | 경우 |
|---|---|
| 400 | `type`이나 `name`이 없다. `SPOT`에 `spotId`가 없다(`spotValid`). `CUSTOM`에 좌표가 없다(`customValid`) |
| 400 | `CUSTOM`에 `address`가 없다. 이때는 `data` 없이 "북마크 종류와 보낸 값이 맞지 않습니다."만 온다 |
| 400 | `type`이 `SPOT`, `CUSTOM`이 아니다 |
| 404 | `spotId`의 명소가 없다 |
| 409 | 이미 저장한 명소다 |
| 409 | `CUSTOM`인데 내 `CUSTOM` 북마크가 50m 안에 이미 있다. 이름과 주소가 달라도 같은 곳으로 본다. 메시지는 명소와 같은 "이미 북마크한 명소입니다."다. 명소를 저장한 `SPOT` 북마크와는 비교하지 않는다 |

### 수정

```
PATCH /api/v1/bookmarks/{bookmarkId}
```

```json
{ "name": "옥상", "memo": "난간 조심" }
```

이름과 메모만 바꿀 수 있다. `name`은 필수다. `memo`를 빼고 보내면 메모가 지워진다. 그러니 메모를 그대로 두려면
기존 값을 함께 보낸다. 성공하면 `data`에 바뀐 북마크 객체가 온다.

남의 북마크면 403, 없는 북마크면 404다.

### 알림 켜고 끄기

```
PUT /api/v1/bookmarks/{bookmarkId}/alert
```

```json
{ "enabled": false }
```

이 장소를 좋은 밤 알림의 평가에 넣을지 정한다(15장). 저장하면 켜진 채로 시작하므로, 저장하지 않은 곳에서 알림을
켜려면 저장만 하면 된다. 계정의 알림 설정이 꺼져 있으면 이 값과 상관없이 알림이 가지 않는다. 성공하면 `data`에 바뀐
북마크 객체가 온다.

`enabled`가 없으면 400, 남의 북마크면 403, 없는 북마크면 404다.

### 삭제

```
DELETE /api/v1/bookmarks/{bookmarkId}
```

성공하면 `data` 없이 200이다. 남의 북마크면 403, 없는 북마크면 404다.

## 11. 회원

### 내 정보

```
GET /api/v1/members/me
```

액세스 토큰이 필요하다.

```json
{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다.", "data": { "memberId": 1, "nickname": "별지기", "authProvider": "KAKAO", "email": "star@example.com" } }
```

`authProvider`는 가입 방식이다. `LOCAL`(이메일), `KAKAO`, `NAVER`, `GOOGLE` 가운데 하나이고, 탈퇴 방법을 고를 때 쓴다.
`email`은 가입한 이메일이다. 소셜 회원은 제공자가 넘겨준 주소이고, 제공자가 주지 않았으면 이 칸이 없다. 내 정보 화면에
어느 계정으로 가입했는지 보여 주는 데 쓴다. 관리자의 닉네임 초기화처럼 남의 정보를 돌려주는 응답에는 싣지 않는다.

### 닉네임 수정

```
PATCH /api/v1/members/me
```

액세스 토큰이 필요하다. 응답은 내 정보와 같은 모양이다.

```json
{ "nickname": "밤하늘 산책" }
```

- 앞뒤 공백을 떼고 2~16자다. 한글, 영문, 숫자, 밑줄과 낱말 사이의 공백 하나만 받는다. 저장되는 값은 앞뒤 공백을 뗀 것이다.
- 자모로 풀어 온 한글(NFD)은 음절로 모아서 센다.
- 다른 회원이 쓰는 닉네임은 받지 않는다. 대소문자는 가리지 않아서 `Star`가 있으면 `star`도 409다.
  자기 닉네임의 대소문자만 바꾸는 것은 된다.
- 규칙에 어긋나거나 `nickname`이 빠지면 400, 겹치면 409이고 둘 다 `data` 없이 메시지만 온다. 닉네임은 바뀌지 않는다.

```json
{ "success": false, "status": 400, "message": "닉네임은 2~16자의 한글, 영문, 숫자, 밑줄로 쓰고 낱말 사이에는 공백을 하나만 둘 수 있습니다." }
{ "success": false, "status": 409, "message": "이미 쓰는 닉네임입니다." }
```

규칙과 겹침은 정할 때만 본다. 이 규칙이 생기기 전에 가입해서 규칙에 어긋나거나 다른 회원과 겹치는 닉네임은 그대로 두고,
`GET /api/v1/members/me`도 그 값을 준다. 한 번 바꾼 닉네임은 다시 로그인해도 돌아가지 않는다.
액세스 토큰에는 닉네임이 없으므로 바꾼 뒤 토큰을 다시 받을 필요가 없다.

선정적이거나 광고인 닉네임은 운영자가 알리지 않고 기본 닉네임으로 되돌릴 수 있다. 앱은 닉네임을 정하는 화면에 이를 알린다.

### 비밀번호 변경

```
PATCH /api/v1/members/me/password
```

```json
{ "currentPassword": "starry-night1!", "newPassword": "milky-way2@" }
```

이메일 회원이 지금 비밀번호를 확인하고 바꾼다. 성공하면 로그인과 같은 응답(새 `accessToken`과 리프레시 토큰 쿠키)이 온다.
다른 기기의 로그인은 모두 끊기고 이 기기만 이어진다. 받은 액세스 토큰으로 바꿔 끼운다.

- 지금 비밀번호가 틀리면 400 "비밀번호가 맞지 않습니다."다. 401이 아닌 것은 401이 토큰 재발급으로 이어지기 때문이다.
- 새 비밀번호는 회원가입과 같은 규칙이고, 어긋나면 400이며 `data.newPassword`에 사유가 담긴다.
- 소셜 회원은 비밀번호가 없어 400이다.

### 탈퇴

회원과 저장한 장소를 지운다. 되돌릴 수 없다. 가입 방식에 따라 부르는 API가 다르다.

이메일 회원은 비밀번호를 다시 넣어 바로 탈퇴한다.

```
DELETE /api/v1/members/me
```

```json
{ "password": "starry-night1!" }
```

성공하면 `data` 없이 200이고, 요청에 실린 리프레시 토큰을 지우고 쿠키를 비운다. 비밀번호가 틀리거나 빠지면 400이다.
401이 아닌 것은 401이 토큰 재발급으로 이어지기 때문이다. 소셜 회원이 부르면 400이다.

```json
{ "success": false, "status": 400, "message": "비밀번호가 맞지 않습니다." }
```

소셜 회원은 가입한 제공자에 한 번 더 로그인해서 탈퇴한다. 먼저 탈퇴 주소를 받는다.

```
POST /api/v1/members/me/withdrawal-ticket
```

```json
{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다.", "data": { "authorizationUrl": "/oauth2/authorization/kakao?withdraw=5f0c6c3e-0b1d-4a57-9d36-3c0b1f1f2a10" } }
```

`authorizationUrl`은 API 서버 기준 경로다. 브라우저를 API 서버 주소에 이 경로를 붙인 곳으로 보낸다. 제공자 로그인을
마치면 서버가 회원과 저장한 장소를 지우고, 제공자에 앱 연결을 끊어 달라고 한 뒤, 리프레시 토큰 쿠키를 비우고 웹 프론트로
돌려보낸다.

| 돌아오는 주소 | 뜻 |
|---|---|
| `/?withdrawn=1` | 탈퇴했다. 메모리의 액세스 토큰을 버리고 로그아웃 상태로 보여 준다 |
| `/?withdrawal=failed` | 탈퇴하지 않았다. 제공자 로그인을 취소했거나, 가입한 계정이 아닌 다른 계정으로 로그인했거나, 주소가 만료됐다. 로그인 상태는 그대로다 |

- 주소는 5분 동안 한 번 쓸 수 있다. 실패했으면 주소를 다시 받는다.
- 주소 없이 제공자 로그인만 해서는 탈퇴되지 않는다. 다른 사이트가 탈퇴 경로로 이끌어도 계정이 지워지지 않게 하려는 것이다.
- 제공자 연결 끊기가 실패해도 탈퇴는 된다. 남은 연결은 회원이 제공자의 연결된 서비스 설정에서 끊을 수 있다.
- 이메일 회원이 부르면 400이다.

다른 기기에 남은 로그인도 바로 끊긴다. 그 기기는 다음에 재발급할 때 401을 받는다. 만료되지 않은 액세스 토큰으로 내 정보를
부르면 404다.

소셜 회원이 앱이 아니라 카카오나 네이버의 설정에서 연결을 끊으면 바로 지우지 않고 30일 동안 둔다. 그동안 모든 기기의
로그인이 끊기고(재발급 401), 후기와 사진, 공개 프로필이 남에게 보이지 않는다. 같은 계정으로 다시 로그인하면 그대로 이어지고,
30일이 지나면 위의 탈퇴와 같은 것을 지운다. 자세한 것은 [18장](#18-제공자의-연결-해제-알림)에 있다.

### 장비 묶음

사진을 올릴 때 고르는 내 장비 묶음이다. "S24 Ultra 맨손", "A7M4 + 14mm f/1.8 + 삼각대" 같은 것을 한 사람이 20개까지
저장한다. 사진에는 고른 때의 값이 옮겨 적히므로, 묶음을 고치거나 지워도 이미 올린 사진의 장비 표시는 그대로다.

```
GET    /api/v1/members/me/gear-sets
POST   /api/v1/members/me/gear-sets
PUT    /api/v1/members/me/gear-sets/{gearSetId}
DELETE /api/v1/members/me/gear-sets/{gearSetId}
```

```json
{ "name": "A7M4 + 14mm", "body": "Sony A7M4", "lens": "14mm f/1.8", "extras": "삼각대" }
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `gearSetId` | integer | 응답에만 온다 |
| `name` | string | 필수. 묶음 이름 |
| `body` | string \| null | 본체. 폰 기종이나 카메라 |
| `lens` | string \| null | 렌즈 |
| `extras` | string \| null | 그 밖의 장비. 삼각대, 적도의, 필터 같은 것 |

칸마다 40자까지이고 앞뒤 공백을 떼며, 빈 칸은 `null`이 된다. 목록은 만든 순서대로 온다. `PUT`은 네 칸을 통째로
바꾼다. 장비 이름은 사진과 함께 남에게 보이고 신고 대상이 된다. 이름이 비었거나 칸이 40자를 넘으면 400, 이미 20개면
400, 남의 묶음은 403, 없는 묶음은 404다.

### 닉네임 중복 검사

```
GET /api/v1/members/exists/nickname?nickname=별지기
```

로그인 없이 부를 수 있다. `data.validated`가 `true`면 쓸 수 있는 닉네임이고, `false`면 다른 회원이 쓰고 있다.
앞뒤 공백을 떼고, 대소문자를 가리지 않고 본다. 로그인한 채로 부르면 자기 닉네임은 `true`다. 규칙에 어긋나면
닉네임 수정과 같은 400이다. 가입이나 수정 요청도 같은 검사를 하므로, 이 API는 입력하는 동안 미리 알려 주는 용도다.

### 닉네임 초기화 (관리자)

```
POST /api/v1/admin/members/{memberId}/nickname/reset
```

그 회원의 닉네임을 아무도 쓰지 않는 기본 닉네임(`별지기4821` 꼴)으로 바꾸고, 바뀐 회원 정보를 내 정보와 같은 모양으로
돌려준다. 액세스 토큰의 역할은 늘 `USER`라서 관리자인지는 DB의 회원 역할(`member.role = 'ADMIN'`)로 본다. 관리자가
아니면 403, 없는 회원이면 404다.

### 이메일 중복 검사

```
GET /api/v1/members/exists/email?email=user@example.com
```

로그인 없이 부른다. `data.validated`가 `true`면 쓸 수 있는 이메일이고, `false`면 이미 가입된 이메일이다.
자체 가입 회원의 이메일만 본다. 소셜 로그인 회원이 쓰는 이메일로도 자체 가입할 수 있고, 두 계정은 따로다.
경로의 `exists`와 뜻이 반대라는 점에 주의한다. 이메일 형식은 검사하지 않는다. `email`이 빠지면 400이다.

## 12. 인증 엔드포인트

### 가입 인증 코드 받기

```
POST /api/v1/auth/email-code
```

```json
{ "email": "user@example.com" }
```

그 이메일로 여섯 자리 인증 코드를 보낸다. 성공하면 `data` 없이 200이다. 코드는 10분 동안 쓸 수 있고, 다시 받으면
앞의 코드는 못 쓴다. 이메일의 대소문자는 가리지 않는다.

| 상태 | 언제 |
|---|---|
| 400 | 이메일 형식이 아닐 때 (`data.email`에 사유) |
| 409 | 이미 가입된 이메일일 때. 메일을 보내지 않는다 |
| 429 | 같은 이메일로 1분 안에 다시 받거나, 그날 다섯 번을 넘겼을 때 |
| 503 | 메일을 보내지 못했거나 서비스의 하루 발송량을 넘겼을 때. 바로 다시 받을 수 있다 |

### 회원가입

```
POST /api/v1/auth/register
```

| 필드 | 설명 |
|---|---|
| `email` | 이메일 형식 |
| `password` | 8자 이상. 영문자, 숫자, 특수문자(`!@#$%^&*`)가 하나씩은 있어야 한다 |
| `nickname` | 닉네임 수정과 같은 규칙. 다른 회원과 겹치면 안 된다 |
| `emailCode` | 그 이메일로 받은 여섯 자리 인증 코드 |
| `agreedToTerms` | 만 14세 이상이고 이용약관(`/terms`)과 개인정보처리방침(`/privacy`)에 동의했으면 `true`. 그 밖의 값이거나 빠지면 400이다 |

동의는 사용자가 직접 체크하게 하고, 미리 체크해 두지 않는다. 동의하지 않았으면 `data.agreedToTerms`에
"만 14세 이상이고 약관에 동의해야 가입할 수 있습니다."가 담긴 400이다. 서버는 동의한 약관의 시행일과 시각을 회원에 남긴다.
소셜 로그인으로 처음 가입할 때는 따로 받는 값이 없으므로, 로그인 버튼 가까이에 계속하면 약관에 동의하는 것이라는 고지와
두 문서의 링크를 보여 준다.

성공하면 로그인한 것과 같은 응답이 온다. 따로 로그인할 필요가 없다. 이미 가입된 이메일이면 409다.
닉네임이 비었으면 다른 필드처럼 `data.nickname`에 사유가 담긴 400이고, 규칙에 어긋나면 `data` 없는 400이다.
다른 회원이 쓰는 닉네임이면 이메일과 같은 409인데 `message`가 다르다. 상태 코드만으로 둘을 가릴 수 없으므로,
보내기 전에 닉네임 중복 검사를 불러 닉네임 쪽을 먼저 걸러 준다.

인증 코드는 다른 검사를 모두 지난 뒤에 확인하고, 맞으면 지운다(한 번만 쓴다). 그래서 닉네임이 겹쳐 실패했으면 같은
코드로 고쳐서 다시 보낼 수 있다. 코드를 받지 않았거나 10분이 지났으면 "인증 코드를 다시 받아 주세요.", 틀리면
"인증 코드가 맞지 않습니다."인 400이다. 한 코드로 다섯 번 틀리면 코드가 지워져 다시 받아야 한다.

비밀번호 규칙은 정규식 `^(?=.*[A-Za-z])(?=.*\d)(?=.*[!@#$%^&*]).{8,}$`이다. 보내기 전에 앱에서 같은 식으로
먼저 걸러 준다.

### 로그인

```
POST /api/v1/auth/login
```

```json
{ "email": "user@example.com", "password": "starry-night1!" }
```

```json
{
  "success": true,
  "status": 200,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": { "accessToken": "eyJhbGciOiJIUzI1NiJ9..." }
}
```

리프레시 토큰은 같은 응답의 `Set-Cookie` 헤더에 있다. 이메일이 없거나 비밀번호가 틀리면 401이고 두 경우의
응답이 같다.

같은 이메일(대소문자는 가리지 않는다)로 다섯 번 틀리면 그때부터 15분 동안 맞는 비밀번호를 보내도 429다. 로그인에 성공하거나
비밀번호를 재설정하면 센 횟수가 지워진다. 429는 토큰 문제가 아니므로 재발급하지 않고, 비밀번호 찾기로 안내한다.

```json
{ "success": false, "status": 429, "message": "로그인을 여러 번 실패했습니다. 15분 뒤에 다시 시도해 주세요." }
```

### 비밀번호 찾기

이메일 회원이 비밀번호를 잊었을 때 쓴다. 먼저 코드를 받는다.

```
POST /api/v1/auth/password-reset/code
```

```json
{ "email": "user@example.com" }
```

이메일 회원이면 여섯 자리 재설정 코드를 보낸다. 가입하지 않은 이메일이어도 같은 200이다. 응답만 보고 가입 여부를 알 수
없게 하려는 것이므로, 화면에는 "가입한 이메일이면 코드가 간다"고만 알린다. 소셜 로그인으로만 쓰는 이메일이면 코드 대신 어느
서비스로 가입했는지 알려 주는 메일이 간다. 코드는 10분 동안 쓸 수 있고, 발송 제한(1분에 한 번, 하루 다섯 번, 429)과
503은 가입 인증 코드와 같다. 가입 인증 코드와는 따로라서 서로 바꿔 쓸 수 없다.

받은 코드와 새 비밀번호를 보낸다.

```
POST /api/v1/auth/password-reset
```

```json
{ "email": "user@example.com", "code": "482913", "newPassword": "milky-way2@" }
```

성공하면 `data` 없이 200이다. 모든 기기의 로그인이 끊기므로 새 비밀번호로 로그인한다. 코드가 틀리면 400 "인증 코드가 맞지
않습니다.", 다섯 번 틀렸거나 시간이 지났거나 이미 썼으면 400 "인증 코드를 다시 받아 주세요."다. 새 비밀번호는 회원가입과 같은
규칙이고, 어긋나면 400이며 `data.newPassword`에 사유가 담긴다. 이때 코드는 남아 고쳐서 다시 보낼 수 있다.

### 재발급

```
POST /api/v1/auth/reissue
```

본문은 없다. 리프레시 토큰을 쿠키나 `Authorization-Refresh` 헤더로 보낸다. 응답은 로그인과 같고, 새 리프레시
토큰이 `Set-Cookie`로 온다. 헤더로 보내는 앱은 이 값으로 저장한 토큰을 바꿔야 한다. 토큰이 없거나, 이미 썼거나,
만료됐으면 401이다.

### 로그아웃

```
POST /api/v1/auth/logout
```

본문은 없다. 리프레시 토큰을 재발급과 같은 방식으로 보낸다. 서버에서 그 토큰을 없애고 쿠키를 지우는
`Set-Cookie`를 내려 준다. 토큰 없이 불러도 200이다.

## 13. 알려진 한계

고칠 예정이거나 아직 정하지 않은 것들이다. 여기 적힌 동작에 기대어 만들지 않는다.

- 오류 응답에 기계가 읽는 코드가 없다. 넣게 되면 기존 필드는 그대로 두고 `code`를 더하는 방식이 된다.
- 500 응답의 `message`에 내부 예외 문구가 그대로 실린다.
- `CUSTOM` 북마크는 주소가 필수다. 현재 위치를 주소 없이 저장할 수 없고, 빠졌을 때의 오류에 `data`가 없다.
- 북마크를 수정할 때 `memo`를 빼면 지워진다.
- 네이티브 앱용 소셜 로그인 흐름이 없다.
- 닉네임 변경, 비밀번호 변경, 회원 탈퇴 API가 없다.
- 밤 추천은 등록된 명소와 북마크만 평가한다. 임의의 좌표를 평가하는 API는 없다.
- 이동 시간은 직선거리로 어림한 값이다.
- 영상의 길이(`durationSeconds`)는 클라이언트가 읽어 보낸 값이다. 서버는 영상을 열어 보지 않으므로 길이를 확인하지 못한다.
- 사진과 영상의 위치 정보를 지우는 것은 클라이언트에 기대고 있다(사진은 다시 저장, 영상은 위치 상자 지우기). 서버는
  파일을 열어 보지 않는다. 영상 트랙에 위치를 함께 싣는 기기(GoPro의 GPMF, 드론의 자막 트랙)의 위치는 웹도 지우지 못한다.
- 운영 서버가 `dev` 브랜치를 그대로 따라간다. 깨지는 변경은 [decisions.md](./decisions.md)에 날짜와 함께 적는다.

## 14. 문서를 고칠 때

이 문서의 응답 예시와 상태 코드는 아래 통합 테스트가 고정하고 있다. API를 바꾸면 테스트와 이 문서를 같은
커밋에서 고친다.

| 범위 | 테스트 |
|---|---|
| 인증 | [`AuthApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/member/controller/AuthApiTest.java) |
| 회원 | [`MemberApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/member/controller/MemberApiTest.java) |
| 북마크 | [`BookmarkApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/bookmark/controller/BookmarkApiTest.java) |
| 관측지 | [`ObservationSpotApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/spot/controller/ObservationSpotApiTest.java) |
| 관측 후기 | [`ReportApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/report/controller/ReportApiTest.java) |
| 구름 지도 | [`CloudMapApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/weather/controller/CloudMapApiTest.java) |
| 지명 검색 | [`GeocodeApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/geocode/controller/GeocodeApiTest.java) |
| 밤 추천 | [`NightRecommendationApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/recommend/controller/NightRecommendationApiTest.java) |
| 이번 주 밤 | [`WeekOutlookApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/recommend/controller/WeekOutlookApiTest.java) |
| 한 좌표의 하늘 밝기 | [`SkyApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/recommend/controller/SkyApiTest.java) |
| 없는 경로, 틀린 메서드 | [`FrameworkErrorStatusTest`](../src/test/java/xyz/ncookie/stargazer/global/exception/FrameworkErrorStatusTest.java) |
| 푸시 구독, 알림 설정 | [`AlertApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/alert/controller/AlertApiTest.java) |
| 알림 실행과 본문 | [`NightAlertRunTest`](../src/test/java/xyz/ncookie/stargazer/domain/alert/application/NightAlertRunTest.java) |
| 방문 세기, 하루 집계 | [`VisitApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/usage/controller/VisitApiTest.java) |
| 제공자의 연결 해제 알림 | [`ProviderUnlinkApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/member/controller/ProviderUnlinkApiTest.java) |
| MCP 서버 | [`McpServerTest`](../src/test/java/xyz/ncookie/stargazer/mcp/McpServerTest.java), [`McpRateLimitTest`](../src/test/java/xyz/ncookie/stargazer/mcp/McpRateLimitTest.java) |

관련 문서는 다음과 같다.

- [MOBILE_DEVELOPER_GUIDE.md](./MOBILE_DEVELOPER_GUIDE.md): 네이티브 앱에서 챙길 것
- [SECURITY_AUTH_GUIDE.md](./SECURITY_AUTH_GUIDE.md): 인증 구조를 그렇게 잡은 이유
- [SCORING.md](./SCORING.md): 등급과 점수의 기준, 자료 출처
- [decisions.md](./decisions.md): API가 바뀐 이력과 이유

## 15. 좋은 밤 알림

저장한 장소에 별 보기 좋은 밤이 오면 Web Push로 알린다. 정한 내용과 버린 대안은
[decisions.md](./decisions.md)의 2026-11-27 "좋은 밤 알림"에 있다.

| 종류(`kind`) | 서버가 보는 때(한국 시간) | 보는 밤 | 보내는 조건 |
|---|---|---|---|
| `PREVIEW` | 매일 20:00 | 내일 밤, 모레 밤 | 저장한 장소 가운데 기준 등급 이상인 곳이 있고 그 밤을 아직 예고하지 않았다. 두 밤이 다 좋으면 내일 밤만 보낸다 |
| `CONFIRM` | 매일 15:00 | 오늘 밤 | 기준 등급 이상인 곳이 있다. 예고했는지는 보지 않는다 |
| `CANCEL` | 매일 15:00 | 오늘 밤 | 예고했는데 기준 등급 이상인 곳이 하나도 남지 않았다. 예고에 적은 장소의 예보를 그날 받지 못했으면 보내지 않는다 |

- 한 사람에게 한 번에 한 건이고, 같은 밤에 같은 종류는 한 번뿐이다.
- 등급은 알림 설정에 저장한 `minClearHours`, `preferBefore`로 매긴다. 화면 설정과 같은 값을 넣어야 알림과 화면이 같은 등급을 말한다.
- 겨울 통제 기간인 명소의 그 밤은 뺀다. 이번 주 화면과 달리 저장한 명소도 뺀다.
- 알림을 꺼 둔 장소(북마크의 `alertEnabled`가 `false`, 10장)는 평가하지 않는다. 예고한 장소를 그 뒤에 끄면 취소도 보내지 않는다.
- 서버에 VAPID 키가 없으면 알림이 돌지 않고 구독 API가 503이다. 설정 API는 그래도 동작한다.

### 공개키

```
GET /api/v1/push/key
```

로그인 없이 부른다. `publicKey`를 base64url에서 바이트로 바꿔 `pushManager.subscribe({ userVisibleOnly: true, applicationServerKey })`에 넘긴다.

```json
{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다.", "data": { "publicKey": "BDaFzzJ0iulXEi7ADj4bfzX2wNVniLr-v5qZv3gR3B41czBa_3UFjETDDnyqiexryMuMI6RoAtdDYlsU6bje-wI" } }
```

### 이 기기의 구독 등록

```
PUT /api/v1/push/subscriptions
```

본문은 브라우저의 `PushSubscription.toJSON()` 그대로다. `expirationTime`은 보내도 읽지 않는다.

```json
{
  "endpoint": "https://fcm.googleapis.com/fcm/send/dQw4w9WgXcQ:APA91b",
  "keys": { "p256dh": "BKVrFODU5O8JZke-...", "auth": "BTBZMqHH6r4Tts7J_aSIgg" }
}
```

성공하면 `data` 없이 200이다. 같은 `endpoint`가 이미 있으면 키를 고쳐 쓴다. 다른 사람이 그 기기에서 등록해 두었으면 지금 로그인한 사람의 것으로 옮긴다.

한 사람의 구독은 10개까지다. 넘으면 가장 오래 등록하거나 고쳐 쓰지 않은 구독부터 지운다. 지워진 기기는 다음에 켜기를 누를 때 다시 등록된다.

알림이 이미 켜져 있는데 이 사람에게 처음 생긴 구독이면(새 기기이거나 다른 사람에게서 옮겨 왔으면) 그 기기에만 확인 알림을 한 건 보낸다. 다른 기기로 먼저 켜 둔 사람이 새 기기에서 켤 때 확인 알림을 받게 하려는 것이다. 같은 기기를 다시 등록하면 보내지 않는다.

| 상태 | 경우 |
|---|---|
| 400 | `endpoint`나 `keys`가 없다. `endpoint`가 `https`인 FCM(`fcm.googleapis.com`), Mozilla(`*.push.services.mozilla.com`), Apple(`*.push.apple.com`), WNS(`*.notify.windows.com`) 주소가 아니다 |
| 400 | `p256dh`가 P-256 곡선 위의 점(65바이트)이 아니거나 `auth`가 16바이트가 아니다 |
| 503 | 서버에 VAPID 키가 없다 |

### 이 기기의 구독 지우기

```
DELETE /api/v1/push/subscriptions
```

```json
{ "endpoint": "https://fcm.googleapis.com/fcm/send/dQw4w9WgXcQ:APA91b" }
```

로그아웃할 때 부른다. 지우지 않으면 다음에 그 기기로 로그인한 사람이 등록하기 전까지 앞사람의 알림이 그 기기로 간다. 이미 없는 구독이어도 200이다. 다른 사람의 구독이면 403이다.

### 알림 설정

```
GET /api/v1/alerts/settings
PUT /api/v1/alerts/settings
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `enabled` | boolean | 알림을 받는지. `PUT`에서 필수다 |
| `minLevel` | string | 이 등급 이상인 밤만 알린다. `GOOD` 또는 `STRONG`. 기본 `GOOD` |
| `minClearHours` | integer | 1~8. 기본 3. 화면 설정의 맑은 시간 기준 |
| `preferBefore` | string | `HH:mm`. 기본 `02:00`. 화면 설정의 선호 시각 |
| `devices` | integer | 응답에만 있다. 이 계정에 등록된 기기 수. 0이면 켜 두어도 받을 곳이 없다 |

설정한 적이 없으면 `GET`은 꺼진 기본값을 준다.

```json
{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다.", "data": { "enabled": false, "minLevel": "GOOD", "minClearHours": 3, "preferBefore": "02:00", "devices": 0 } }
```

`PUT`에서 빠진 값은 기본값으로 채운다. 꺼져 있다가 켜면 등록한 모든 기기에 확인 알림을 한 건 보낸다. 이미 켜져 있으면 보내지 않는다(새 기기의 확인 알림은 구독 등록이 보낸다). 그러니 구독을 먼저 등록하고 설정을 켠다. `minLevel`이 `GOOD`, `STRONG`이 아니거나 값이 범위 밖이면 400이다.

### 알림 본문

서비스 워커의 `push` 이벤트에서 `event.data.json()`으로 읽는다.

| 필드 | 설명 |
|---|---|
| `title`, `body` | 알림에 그대로 띄운다. 예: "내일 밤 별 보기 아주 좋아요", "강릉 안반데기 외 2곳. 21:00부터 맑아요." |
| `url` | 누르면 여는 웹 경로. 명소는 `/s/{spotId}/{date}`, 직접 고른 자리는 `/at/{위도},{경도}/{date}`, 확인 알림은 `/` |
| `tag` | `night-{date}`. 같은 밤의 확정이나 취소가 기기에 남은 예고를 대신하게 `showNotification`의 `tag`로 쓴다. 확인 알림은 `alert-enabled` |
| `kind` | `PREVIEW`, `CONFIRM`, `CANCEL`, 켤 때의 확인 알림은 `ENABLED` |
| `date` | 알리는 밤(`yyyy-MM-dd`). 확인 알림은 `null` |

예고는 12시간, 확정과 취소는 6시간, 확인 알림은 1시간 동안 푸시 서비스가 기기를 기다린다. 그 안에 기기가 켜지지 않으면 버려진다.

같은 구독으로 밤 계획의 알림도 온다. `kind`가 `PLAN_`으로 시작하고 `url`이 `/plans/{id}`다([19장](#계획-알림)).

## 16. MCP 서버

Claude 같은 AI 비서가 밤 추천을 도구로 부를 수 있게 [MCP](https://modelcontextprotocol.io) 서버를 연다. 정한 내용과 버린
대안은 [decisions.md](./decisions.md)의 2026-12-13 "MCP 서버"에 있다.

| | |
|---|---|
| 주소 | `https://api.byeolbolil.com/mcp` |
| 전송 | Streamable HTTP, 상태 없음(세션 없음). `POST`만 받고 `GET`은 405다 |
| 인증 | 없다. OAuth 메타데이터(`/.well-known/oauth-protected-resource`, `/.well-known/oauth-authorization-server`)는 404다 |
| 도구 | 다섯 개, 모두 읽기 전용(`readOnlyHint: true`) |
| 자원 | 결과 카드 하나(`ui://byeolbolil/result-card-v6.html`, 아래 "결과 카드") |

이 경로는 공통 응답 봉투(2장)를 쓰지 않는다. 요청과 응답은 JSON-RPC 2.0 그대로이고, 요청의 `Accept`에
`application/json`과 `text/event-stream`이 함께 있어야 한다. 없으면 400이다. 응답은 `application/json`이다.

```
POST /mcp
Accept: application/json, text/event-stream
Content-Type: application/json

{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"search_spots","arguments":{"query":"안반데기"}}}
```

도구의 결과는 `result.content[0].text`에 JSON 글로 온다. 잘못된 인자, 없는 명소, 범위 밖의 날짜나 위치는 HTTP 오류가 아니라
`result.isError`가 `true`인 결과이고, 글에는 REST와 같은 한국어 문구가 온다(예: "오늘 밤부터 7일 안의 밤만 볼 수 있어요.").
필수 인자가 빠지거나 타입이 틀리면 MCP SDK가 입력 스키마로 먼저 막아서 SDK의 문구가 온다.

날짜는 모두 밤이 시작하는 저녁의 날짜(`yyyy-MM-dd`, 한국 시간)다. 결과의 `url`은 같은 장소와 밤을 여는 웹 화면 주소이고
끝에 `?ref=mcp`가 붙는다. 명소는 `/s/{spotId}[/{date}]`, 그 밖의 자리는 `/at/{위도},{경도}[/{date}]`(좌표는 소수 넷째 자리)다.
시간별 조건, 참고 링크, 영상, 서는 자리, 편의 정보는 도구 결과에 싣지 않는다. 그건 이 주소에서 본다.
웹 화면은 `?ref=mcp`로 열리면 탭마다 한 번 방문을 세고(17장), 서버는 도구 호출을 도구 이름별로 센다(오류 결과도 센다).

### 도구

| 도구 | 인자 | 결과 |
|---|---|---|
| `recommend_stargazing_spots` | `date`(기본 오늘 밤, 7일 안), `end_date`(여러 밤을 볼 때의 마지막 밤), `origin_latitude`와 `origin_longitude`(함께), `max_travel_minutes`(출발지가 있을 때만), `limit`(1~10, 기본 5) | 6장의 밤 추천. 위에서부터 `limit`곳 |
| `get_week_outlook` | `spot_id` 또는 `latitude`와 `longitude` | 6장의 이번 주 밤. 한 장소의 일곱 밤 |
| `search_spots` | `query`(필수, 50자까지), `kind`(`OPEN_SITE` 기본, `FACILITY`), `limit`(1~20, 기본 20) | 별볼일이 골라 둔 명소 가운데 띄어 쓴 낱말이 모두 이름이나 주소에 든 곳. 이름에 든 곳이 앞선다 |
| `get_sky_brightness` | `latitude`, `longitude`(둘 다 필수) | 6장의 한 좌표의 하늘 밝기 |
| `get_upcoming_sky_events` | `latitude`, `longitude`(함께, 선택) | 6장의 다가오는 천문 현상 |

`end_date`를 보내면 `date`부터 그 밤까지(그날 포함) 가운데 장소마다 가장 좋은 밤을 하나 고르고, 그 밤끼리 견주어 장소를
늘어놓는다. "이번 주에 갈 만한 곳"처럼 밤을 정하지 않은 물음에 쓴다. 예보가 닿지 않는 날짜를 보내면 닿는 마지막 밤까지로
줄이고, `date`보다 앞서면 "마지막 밤은 첫 밤보다 앞설 수 없어요." 오류 결과다. REST에는 이 조회가 없다. 순서는 밤 추천과
같되, 등급이 같으면 달이 밝지 않은 밤이 앞선다.

그 사이에 나갈 만한 밤이 하나도 없으면 `skip`이 온다. 나갈 만한 밤은 별 보기 좋아요 이상이고 `BRIGHT_MOON`이 붙지 않은 밤이다.
도시 불빛(`CITY_LIGHTS`) 때문에 등급이 깎인 밤도 나갈 만한 밤으로 본다. 이때 `places`는 별 보기 어려워요를 뺀 세 곳까지만 오고,
비어 있을 수 있다.

`recommend_stargazing_spots`의 결과:

| 필드 | 설명 |
|---|---|
| `date`, `candidateCount`, `evaluatedCount`, `excludedByTravelCount` | REST 응답과 같다 |
| `endDate`, `places[].date` | `end_date`를 보냈을 때만 있다. 실제로 본 마지막 밤과, 그 장소의 가장 좋은 밤. 장소의 나머지 값과 `url`도 그 밤의 것이다 |
| `skip` | 나갈 만한 밤이 없을 때만 있다. `reason`(까닭)과 `next`(다음 기회)는 카드에 그대로 나가는 글이다. 마지막 밤 뒤로 예보가 닿는 밤 가운데 나갈 만한 밤이 있으면 `nextGoodNight`, 없으면 예보 밖에서 달이 방해하지 않는 첫 기간 `darkFrom`, `darkUntil`과 그 첫 밤의 예보를 볼 수 있는 날 `forecastFrom`이 온다. 이 기간은 달의 위치만 본 것이고 날씨는 모른다 |
| `forecastSource`, `forecastIssuedAt` | 첫 장소의 예보 출처와 만든 시각. 장소가 없으면 빠진다 |
| `ratingScale` | `rating`의 전체 눈금을 맨 위 등급부터 한 줄로 적은 글 |
| `places[]` | `rank`(1부터), `spotId`, `name`, `address`, `viewpoint`, `description`, `caution`, `level`, `levelLabel`, `stars`, `rating`, `pattern`, `notes`, `bestWindow`, `travel`, `skyGrade`, `skyRank`, `moon`, `milkyWay`, `events`, `url`. 값이 없는 필드와 빈 배열은 빠진다 |
| `closedPlaces[]` | 그 밤(여러 밤이면 그 사이 내내)에 길이 막혀 뺀 명소의 `name`, `closedFrom`, `closedUntil`. 없으면 빠진다 |
| `siteUrl` | 웹 화면의 첫 화면 |

도구 결과의 `moon`은 REST와 달리 `phase`(예: "보름에 가까운 달"), `rise`, `set`이다. 밝은 면의 비율은 싣지 않는다.

`levelLabel`은 `STRONG` 별 보기 아주 좋아요, `GOOD` 별 보기 좋아요, `MAYBE` 별 보기 아쉬워요, `NO` 별 보기 어려워요다.
`stars`는 웹 화면이 그리는 별의 수(`STRONG` 3, `GOOD` 2, `MAYBE` 1, `NO` 0)이고, `rating`은 그것을 글로 적은 `★★★`, `★★☆`,
`★☆☆`이다. `NO`는 화면이 별 대신 구름을 그리므로 `☁`이다. `ratingScale`은 언제나
`★★★ 별 보기 아주 좋아요 · ★★☆ 별 보기 좋아요 · ★☆☆ 별 보기 아쉬워요 · ☁ 별 보기 어려워요`이고 등급 목록에서 만든다. 도구 설명과
서버 안내는 비서에게 등급을 `rating`과 `levelLabel` 전체로 보이라고 적는다.

`get_week_outlook`의 결과는 `spotId`, `name`, `address`, `kind`, `closedFrom`, `closedUntil`(명소로 물었을 때만),
`areaName`(좌표로 물었을 때 그 자리의 지역 이름. 예: "강릉시 왕산면". 찾지 못하면 없다), `latitude`,
`longitude`, `skyGrade`, `skyRank`, `forecastSource`, `forecastIssuedAt`, `ratingScale`, `url`(날짜 없는 주소)과 `nights[]`다. 밤마다
`date`, `level`, `levelLabel`, `stars`, `rating`, `pattern`, `notes`, `bestWindow`, `moon`, `milkyWay`, `events`, `url`(그 밤의 주소)이 있다.

`search_spots`는 `query`, `kind`, `spots[]`(`spotId`, `name`, `address`, `kind`, `tags`, `description`, `url`)를,
`get_sky_brightness`는 `latitude`, `longitude`, `skyBrightness`, `skyClass`, `skyRank`, `skyRankCountry`, `litSurroundings`, `lightsInView`, `supported`, `url`을
(REST처럼 한국 밖도 답하고, 그때 `skyRank`는 `skyRankCountry`에 적힌 나라 안의 순위다. 도구 설명은 `supported`가 `false`인
자리에는 다른 도구를 쓸 수 없다고 적는다. 서버 안내문은 다른 나라의 관측지를 물으면 모델이 찾은 후보마다 이 도구로 하늘 밝기를 확인하라고 적는다),
`get_upcoming_sky_events`는 `startDate`, `latitude`, `longitude`, `events[]`(`night`, `withinForecast`, `event`, `moon`),
`siteUrl`을 준다. 지명 검색(8장)은 도구로 열지 않는다. 카카오 로컬의 결과는 다시 내보낼 수 없다.

### 호출 상한

| 범위 | 상한 |
|---|---|
| 한 주소 | 1분에 30번 |
| 모든 주소 합계 | 1분에 200번 |

넘치면 도구를 부르기 전에 `429`와 `Retry-After`(초)로 답하고, 몸통은
`{"jsonrpc":"2.0","id":null,"error":{"code":-32000,"message":"요청이 너무 많아요. 잠시 뒤에 다시 시도해 주세요."}}`다.
주소는 Caddy가 `X-Forwarded-For`의 맨 끝에 적은 값이다.

### 연결하기

Claude Code:

```
claude mcp add --transport http byeolbolil https://api.byeolbolil.com/mcp
```

claude.ai: 설정 → 커넥터 → 사용자 지정 커넥터 추가에서 이름을 정하고 주소에 `https://api.byeolbolil.com/mcp`를 넣는다.
인증 설정은 비워 둔다.

이 동작은 [`McpServerTest`](../src/test/java/xyz/ncookie/stargazer/mcp/McpServerTest.java)와
[`McpRateLimitTest`](../src/test/java/xyz/ncookie/stargazer/mcp/McpRateLimitTest.java)가 고정한다.

### 결과 카드

`recommend_stargazing_spots`와 `get_week_outlook`은 MCP Apps(확장 `io.modelcontextprotocol/ui`, 명세 2026-01-26)의 화면을
가리킨다. 이 확장을 아는 호스트(claude.ai, Claude Desktop 등)는 도구 결과를 대화 안에 카드로 그리고, 모르는 호스트는 지금처럼
JSON 글만 쓴다. 도구 결과(`content[0].text`)는 바뀌지 않았고 `structuredContent`도 싣지 않는다. 정한 까닭은
[decisions.md](./decisions.md)의 2026-12-15 "MCP 결과 카드"에 있다.

| | |
|---|---|
| 도구의 `_meta` | `{"ui":{"resourceUri":"ui://byeolbolil/result-card-v6.html"},"ui/resourceUri":"ui://byeolbolil/result-card-v6.html"}`. 뒤의 키는 명세가 GA 전에 없앤다고 한 예전 이름이다 |
| 자원 | `resources/list`에 하나, `resources/read`로 HTML 한 장을 준다. 번호가 다른 예전 주소(`ui://byeolbolil/{card}.html`)로 읽어도 지금의 카드를 준다. `mimeType`은 `text/html;profile=mcp-app` |
| 자원의 `_meta` | `{"ui":{"prefersBorder":false}}`. `csp`가 없어 호스트는 명세의 가장 좁은 기본값(밖으로 나가는 요청 없음)으로 띄운다 |
| 서버 능력 | `initialize`의 `capabilities`에 `resources`가 더해졌다 |

카드는 글꼴, 그림, 스크립트를 따로 받지 않는 HTML 한 장([`result-card.html`](../src/main/resources/mcp/ui/result-card.html))이다.
호스트와는 명세의 postMessage JSON-RPC로만 이야기한다. `ui/initialize`로 인사하고 `ui/notifications/initialized`를 보낸 뒤,
`ui/notifications/tool-result`로 받은 결과를 그린다. 글의 높이가 바뀌면 `ui/notifications/size-changed`로 알리고, 장소나 밤의
줄은 그 `url`을, 맨 아래의 "별볼일에서 보기"는 `siteUrl`(일곱 밤 결과에서는 장소의 `url`)을 `ui/open-link`로 호스트에 열어
달라고 한다. 카드의 바탕은 비어 있고 글자는 무채색이라 호스트의 화면색 위에 그대로 놓인다. 테마는 호스트가 준 `hostContext.theme`을
따르고, 없으면 기기의 밝기 설정을 따른다. 오류 결과는 그 글을 그대로, 장소가 없는 결과는 짧은 안내를 보여 준다.
저장소, 쿠키, 추적은 쓰지 않는다.

이 동작은 `McpServerTest`의 "결과 카드"와 [`ResultCardTest`](../src/test/java/xyz/ncookie/stargazer/mcp/ResultCardTest.java)가
고정한다. 카드의 스크립트는 테스트가 돌리지 않는다.

## 17. 방문과 도구 호출 세기

MCP 도구 결과의 링크로 들어온 방문과 도구 호출을 날마다 센다. Vercel Analytics 무료 플랜으로는 쿼리 문자열로 방문을 나눠 볼 수
없어서다. 정한 내용과 버린 대안은 [decisions.md](./decisions.md)의 2026-12-13 "MCP로 들어온 방문과 도구 호출 세기"에 있다.
남기는 것은 한국 시간의 날짜, 종류, 이름별 합계뿐이고 IP, 회원, 브라우저 정보는 남기지 않는다.

### 방문 하나 세기

```
POST /api/v1/visits
Content-Type: application/json

{"source":"mcp","landing":"SPOT"}
```

로그인 없이 부른다. 웹 화면이 `?ref=mcp`로 열렸을 때 탭마다 한 번, `fetch(..., { keepalive: true })`로 보낸다.
`https://www.byeolbolil.com`에서의 교차 출처 요청을 받는다. 링크 미리보기 봇은 스크립트를 돌리지 않으므로 세지 않는다.

| 필드 | 설명 |
|---|---|
| `source` | 링크의 출처. `mcp`, `share`(공유 버튼이 만든 주소), `kakao`, `insta`, `threads`, `naver`, `cafe` 중 하나이고 대소문자를 가리지 않는다 |
| `landing` | 처음 연 화면. `SPOT`(`/s/...`), `PLACE`(`/at/...`), `HOME`(첫 화면) |

성공하면 `data` 없는 공통 응답이다. 목록에 없는 `source`나 `landing`은 400 "요청 본문을 읽을 수 없습니다.", 빠진 값은
400과 필드별 문구다. 서버가 세다가 실패해도 200이다. 호출 상한은 없다. 이 요청이 부풀리는 것은 우리 통계뿐이고,
받는 이름이 목록으로 묶여 있어 표가 커지지 않는다.

### 화면에서 일어난 일 세기

```
POST /api/v1/events
Content-Type: application/json

{"name":"PLACE_OPEN"}
```

로그인 없이 부른다. 화면 안에서 일이 일어났을 때 탭마다 같은 이름을 한 번만 보낸다. 몇 번 눌렀는지가 아니라 몇 번의 방문에서
일어났는지를 보려는 것이다. 방문 세기와 같은 교차 출처 요청을 받는다.

| `name` | 일어난 일 |
|---|---|
| `PLACE_OPEN` | 장소 화면을 열었다 |
| `NIGHT_CHANGE` | 다른 밤을 골랐다 |
| `DIRECTIONS` | 길 안내 링크를 눌렀다 |
| `SHARE` | 공유했다 |
| `SAVE` | 장소를 저장했다 |
| `ALERT_ON` | 알림을 켰다 |
| `NEXT_NIGHT` | 별 보기 어려운 밤에 다음 좋은 밤 안내를 눌렀다 |
| `LOGIN_OPEN` | 로그인 창을 열었다 |
| `SIGNUP_DONE` | 가입을 마쳤다 |

성공하면 `data` 없는 공통 응답이다. 목록에 없는 `name`은 400 "요청 본문을 읽을 수 없습니다.", 빠진 `name`은 400과 필드별 문구
(`data.name`: "이름을 보내야 합니다.")다. 서버가 세다가 실패해도 200이다. 호출 상한은 없고, 받는 이름이 목록으로 묶여 있어 표가
커지지 않는다. 정한 내용은 [decisions.md](./decisions.md)의 2026-12-15 "화면 안의 일을 이름별 합계로 센다"에 있다.

### 하루 집계 (관리자)

```
GET /api/v1/admin/usage?from=2026-12-13&to=2026-12-19
```

두 날짜를 포함하고 366일 안이어야 한다(아니면 400). 관리자가 아니면 403이다. 날짜, 종류, 이름 순이다.

```json
{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다.", "data": [
  { "date": "2026-12-13", "kind": "MCP_TOOL", "name": "recommend_stargazing_spots", "count": 12 },
  { "date": "2026-12-13", "kind": "VISIT", "name": "MCP:SPOT", "count": 3 }
] }
```

| `kind` | `name` |
|---|---|
| `VISIT` | `출처:화면`. 예: `MCP:SPOT`, `SHARE:PLACE`, `KAKAO:HOME` |
| `MCP_TOOL` | 도구 이름. 예: `recommend_stargazing_spots` |
| `EVENT` | 화면에서 일어난 일의 이름. 예: `PLACE_OPEN`, `DIRECTIONS`, `ALERT_ON` |

DB에서 바로 볼 때는 `usage_daily` 표를 읽는다.

```sql
SELECT usage_date, kind, name, count FROM usage_daily
WHERE usage_date BETWEEN '2026-12-13' AND '2026-12-19'
ORDER BY usage_date, kind, name;
```

이 동작은 [`VisitApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/usage/controller/VisitApiTest.java),
[`EventApiTest`](../src/test/java/xyz/ncookie/stargazer/domain/usage/controller/EventApiTest.java)(일 세기, 새 방문 출처,
관리자 집계의 `EVENT` 줄)와 [`McpServerTest`](../src/test/java/xyz/ncookie/stargazer/mcp/McpServerTest.java)가 고정한다.

## 18. 제공자의 연결 해제 알림

앱이 부르는 API가 아니다. 카카오와 네이버가 회원이 그쪽에서 앱 연결을 끊었을 때(연결된 서비스 관리에서 끊기, 계정 탈퇴 등)
서버에 알려 주는 주소이고, 각 제공자의 개발자 콘솔에 등록한다. 공통 응답 형식을 쓰지 않고 제공자가 정한 응답을 그대로
돌려준다. OpenAPI 스펙에도 싣지 않았다. 구글은 받지 않는다([decisions.md](./decisions.md) 2026-12-15).

| 제공자 | 콘솔에 등록하는 주소 | 콘솔의 자리 |
|---|---|---|
| 카카오 | `https://api.byeolbolil.com/api/v1/provider-unlink/kakao` | 앱 > 웹훅 > 연결 해제 웹훅 |
| 네이버 | `https://api.byeolbolil.com/api/v1/provider-unlink/naver` | 애플리케이션 > API 설정 > 연결끊기 Callback URL |

알림을 확인하면 그 회원을 연결 해제됨으로 표시하고 모든 기기의 리프레시 토큰을 지운다. 표시된 회원은 이렇게 된다.

- 그 회원의 후기는 명소의 후기 목록과 개수, 근처 후기, 전국 최근 후기, 지도의 후기 레이어, 명소별 최근 사진에서 빠진다.
  후기 하나(`GET /api/v1/reports/{id}`)와 공개 프로필은 404다.
- 좋은 밤 알림을 보내지 않는다. 설정과 구독은 지우지 않는다.
- 리프레시 토큰은 지웠고, 남은 토큰으로 재발급하면 401이다. 이미 받은 액세스 토큰은 서버가 요청마다 회원을 읽지 않아서
  만료될 때까지(15분) 통한다.
- 같은 제공자 계정으로 다시 로그인하면 표시를 지우고 모든 것이 다시 보인다.
- 표시한 지 30일이 지나면 매일 04:40(한국 시간)의 정리 작업이 앱 안의 탈퇴와 같은 것을 지운다. 제공자의 연결 끊기 API는
  부르지 않는다.

같은 알림이 여러 번 오거나, 모르는 회원이거나, 이미 탈퇴해 지운 회원이어도 성공으로 답한다. 표시 시각은 처음 받은 때가 남는다.

### 카카오 연결 해제 웹훅

[카카오 로그인 웹훅 문서](https://developers.kakao.com/docs/latest/ko/kakaologin/callback)의 "연결 해제 웹훅"을 따른다.
GET이면 쿼리, POST면 폼 본문(`application/x-www-form-urlencoded`)으로 온다.

```
POST /api/v1/provider-unlink/kakao
Authorization: KakaoAK {대표 어드민 키}
Content-Type: application/x-www-form-urlencoded

app_id=123456&user_id=4001&referrer_type=UNLINK_FROM_APPS
```

| 값 | 쓰는 법 |
|---|---|
| `Authorization` | `KakaoAK ` 뒤에 앱의 대표 어드민 키. 서버의 `KAKAO_ADMIN_KEY`와 걸린 시간이 새지 않게 비교한다 |
| `app_id` | 서버에 `KAKAO_APP_ID`가 있으면 같아야 한다. 없으면 보지 않는다 |
| `user_id` | 회원번호. 로그인할 때 받은 `id`와 같아서 그대로 회원을 찾는다 |
| `referrer_type` | 끊은 경로(`UNLINK_FROM_APPS`, `ACCOUNT_DELETE` 등). 로그에만 남긴다 |

| 응답 | 언제 |
|---|---|
| 200, 본문 없음 | 키가 맞았다. 회원이 없거나 처리 중에 오류가 나도 200이다(문서가 그렇게 요구한다) |
| 401, 본문 없음 | 헤더가 없거나 키 또는 앱 ID가 틀렸다. `KAKAO_ADMIN_KEY`가 비어 있으면 모든 요청이 401이다 |

카카오는 3초 안에 200을 받아야 한다. 서비스가 연결 끊기 API를 불러 끊은 경우(앱 안의 탈퇴)에는 보내지 않는다.

### 네이버 연결 끊기 알림

[네이버 로그인 개발가이드](https://github.com/naver/naver-openapi-guide/blob/master/ko/login/devguide/devguide.md)
4.4 "네이버 로그인 연결 끊기 알림 받기"를 따른다.

```
POST /api/v1/provider-unlink/naver
Content-Type: application/x-www-form-urlencoded

clientId=...&encryptUniqueId=...&timestamp=1765767600&signature=...
```

| 값 | 쓰는 법 |
|---|---|
| `clientId` | 우리 앱의 client id(`NAVER_CLIENT_ID`)와 같아야 한다 |
| `signature` | `clientId=%s&encryptUniqueId=%s&timestamp=%s`를 HMAC-SHA256으로 서명해 URL-safe Base64(채움 없음)로 적은 값과 같아야 한다. 키는 client secret의 MD5 16바이트다 |
| `timestamp` | 초 단위 시각. 서버 시계와 5분보다 멀면 거절한다 |
| `encryptUniqueId` | Base64(IV 16바이트 + AES128/CBC/PKCS5Padding 암호문)이고 같은 키로 푼다. 푼 값을 로그인할 때 받은 `response.id`로 보고 회원을 찾는다 |

| 응답 | 언제 |
|---|---|
| 204, 본문 없음 | 검증을 통과했다. 회원이 없거나 처리 중에 오류가 나도 204다 |
| 400, 본문 없음 | 값이 빠졌거나, `timestamp`가 숫자가 아니거나, 암호문을 풀 수 없다 |
| 403, 본문 없음 | `clientId`가 다르거나, 서명이 맞지 않거나, 시각이 허용 범위 밖이다 |

네이버는 실패한 요청을 다시 보내지 않는다. 가이드는 푼 값이 `/v1/nid/me`의 `response.id`와 같다고 적지 않았다. 검증한 알림에
맞는 회원이 없으면 경고 로그에 값의 길이와 SHA-256 앞 8자만 남기므로, 실제 계정으로 시험할 때 저장한 값과 비교해 본다.

## 19. 밤 계획과 피드백

로그인한 회원이 "이 밤에 이곳에 간다"고 정해 두는 기능이다. 정한 밤까지 서버가 예보를 지켜보다 달라지면 푸시로 알리고,
다녀온 다음 날 어땠는지 묻는다. 받은 피드백은 지금은 관리자만 읽는다. 화면에는 나중에 이름 없이 공개될 수 있다고 적는다.
정한 내용과 버린 것은 [decisions.md](./decisions.md) 2026-12-20 "밤 계획과 피드백"에 있다.

### 계획 객체

```json
{
  "id": 12,
  "date": "2026-12-24",
  "status": "PLANNED",
  "place": { "type": "SPOT", "spotId": 1, "name": "강릉 안반데기", "latitude": 37.6286, "longitude": 128.7378,
             "skyBrightness": 0.38, "skyClass": "DARK", "skyRank": 9, "skyGrade": "DARKEST" },
  "origin": { "latitude": 37.5665, "longitude": 126.978, "name": "서울" },
  "travelMinutes": 170,
  "departAt": "18:10",
  "night": { "date": "2026-12-24", "level": "STRONG", "...": "/recommendations/week의 nights[] 항목과 같다" },
  "lastToldLevel": "STRONG",
  "lastToldAt": "2026-12-20T15:00:00+09:00"
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `id` | number | 계획 ID |
| `date` | string | 밤이 시작하는 날짜 |
| `status` | string | `PLANNED`는 오늘 밤이나 다가오는 밤, `PAST`는 지난 밤 |
| `place.type` | string | `SPOT`은 명소, `POINT`는 좌표로 고른 곳 |
| `place.spotId` | number | `SPOT`일 때만 있다 |
| `place.name`, `latitude`, `longitude` | | 명소면 명소의 이름과 좌표다 |
| `place.skyBrightness`, `skyClass`, `skyRank`, `skyGrade` | | 그곳의 하늘 값. [한 장소의 이번 주](#한-장소의-이번-주) `places[]`의 같은 필드와 뜻, 타입, 값이 같다(명소면 `/week?spotId`와 같아서 지형 너머의 불빛이 `skyGrade`에 들어간다). 예보와 상관없어서 지난 밤(`PAST`)이나 예보를 받지 못했을 때도 온다. 하늘 밝기 자료가 없는 곳이거나 목록에서 뺀 명소면 빠진다 |
| `origin` | object | 출발지. 정하지 않았거나 지운 뒤면 빠진다. `name`은 없을 수 있다 |
| `travelMinutes` | number | 출발지에서 차로 걸리는 시간(분). 밤 추천의 이동 시간과 같은 직선 거리 추정이다. 출발지가 없거나 지난 밤이면 빠진다 |
| `departAt` | string | `HH:mm`. 맑은 시간 시작에 닿으려면 떠날 시각. 출발지나 맑은 시간이 없으면 빠진다 |
| `night` | object | 지금 예보로 본 그 밤. [한 장소의 이번 주](#한-장소의-이번-주) `nights[]` 항목과 같다. 지난 밤, 예보를 받지 못했을 때, 길이 막힌 밤에는 빠진다 |
| `closed` | boolean | 그 밤에 명소의 길이 막혀 있으면 `true`. 그 밖에는 빠진다 |
| `lastToldLevel`, `lastToldAt` | string | 마지막으로 화면이나 알림으로 알려 준 등급과 그때. 예보가 이것과 달라지면 알림이 간다. 만들 때 예보를 받지 못했으면 빠진다 |
| `feedback` | object | 남긴 피드백(`went`, `matched`, `reasons`, `missedReason`, `comment`). 없으면 빠진다 |
| `alternatives` | object | `GET /plans/{id}`에만 있다. 아래를 본다 |

밤의 등급은 [알림 설정](#알림-설정)의 `minClearHours`, `preferBefore`로 매긴다. 설정한 적이 없으면 기본값이다.

### 계획 만들기

```
POST /api/v1/plans
```

```json
{ "date": "2026-12-24", "spotId": 1 }
{ "date": "2026-12-24", "latitude": 37.63, "longitude": 128.74, "name": "안반데기 아래 공터",
  "origin": { "latitude": 37.5665, "longitude": 126.978, "name": "서울" } }
```

장소는 `spotId` 하나, 또는 `latitude`, `longitude`, `name` 셋으로 정한다. 둘을 함께 보내거나 셋 가운데 빠진 것이 있으면
400이다. `date`는 오늘 밤부터 7일 안이다. 새벽 4시 전에는 어제 날짜가 오늘 밤이다(`/week`와 같다). 회원 한 명은 한 밤에
계획을 하나만 둔다. 이미 있으면 409다. 좌표는 한국 둘레 안이어야 하고, 없는 명소나 목록에서 뺀 명소는 404다.

201과 계획 객체를 준다. 이때 보여 준 등급을 "알려 준 등급"으로 적고, 그 밤을 기록으로 남긴다.

### 목록

```
GET /api/v1/plans
```

```json
{ "plans": [ { "id": 12, "date": "2026-12-24", "status": "PLANNED", "...": "" } ], "feedbackDue": [ { "id": 9, "date": "2026-12-19", "status": "PAST", "...": "" } ] }
```

`plans`는 오늘 밤부터의 계획을 날짜순으로, 지금 예보의 `night`와 함께 준다. `feedbackDue`는 지난 7일 안의 밤 가운데
피드백을 남기지도, 건너뛰지도 않은 계획이다. `night`는 없다. 취소한 계획은 어디에도 나오지 않는다.

### 계획 하나

```
GET /api/v1/plans/{planId}
```

계획 객체에 `alternatives`를 더해 준다.

```json
"alternatives": {
  "nights": [ { "date": "2026-12-26", "level": "STRONG", "bestWindow": { "start": "2026-12-26T19:00:00+09:00", "end": "2026-12-27T02:00:00+09:00", "hours": 7 } } ],
  "places": [ { "...": "밤 추천 places[] 항목과 같다" } ]
}
```

- `nights`: 같은 곳의 이번 주 다른 밤 가운데 등급이 계획한 밤보다 높은 밤. 날짜순이다.
- `places`: 같은 밤의 [밤 추천](#6-밤-추천)에서 등급이 계획한 곳보다 높은 곳. 추천 순서대로 세 곳까지다. 출발지가 있으면
  그 출발지로 추천을 받는다. 계획한 곳(같은 명소, 또는 50m 안의 좌표)은 빠진다.
- 계획한 밤이 `STRONG`이거나 지난 밤이면 둘 다 빈 배열이다.

다른 사람의 계획은 403, 없거나 취소한 계획은 404다.

### 고치기

```
PATCH /api/v1/plans/{planId}
```

`date`, 장소(`spotId` 하나, 또는 `latitude`, `longitude`, `name` 셋), `origin` 가운데 보낸 것만 바뀐다. 출발지는 바꿀 수만
있고 이 API로 지울 수는 없다. 날짜나 장소를 바꾸면 새 평가를 알려 준 등급으로 다시 적고 기록을 새로 남긴다. 출발지만
바꾸면 알림의 기준은 그대로다. 다른 날짜에 이미 계획이 있으면 409다. 200과 계획 객체를 준다.

### 취소

```
DELETE /api/v1/plans/{planId}
```

200, `data` 없음. 취소한 계획은 목록에서 빠지고 알림도 가지 않는다. 같은 밤에 새 계획을 만들 수 있다.

### 계획의 피드백

```
POST /api/v1/plans/{planId}/feedback
POST /api/v1/plans/{planId}/feedback/skip
```

```json
{ "went": true, "matched": false, "reasons": ["CLOUD", "NEARBY_LIGHT"], "comment": "자정부터 구름이 몰려왔어요." }
{ "went": false, "missedReason": "SCHEDULE" }
```

| 필드 | 설명 |
|---|---|
| `went` | 필수. 다녀왔는지 |
| `matched` | 다녀왔을 때 필수. 앱이 말한 것과 같았는지 |
| `reasons` | `matched`가 `false`일 때 하나 이상. `CLOUD`, `SKY_BRIGHTNESS`, `NEARBY_LIGHT`, `ACCESS`, `OTHER` |
| `missedReason` | 가지 않았을 때 필수. `FORECAST`(예보가 나빠서), `SCHEDULE`(사정이 생겨서), `OTHER` |
| `comment` | 선택. 300자까지 |

계획한 날 18:00(한국 시간)부터 남길 수 있다. 그 전이면 400이다. 한 계획에 한 번만 남기고, 다시 보내면 409다. 201과 계획
객체(`feedback` 포함)를 준다.

`skip`은 이 계획의 피드백을 다시 묻지 않게 한다. `feedbackDue`에서 빠지고 다음 날의 피드백 요청 알림도 가지 않는다.
여러 번 불러도 된다. 200과 계획 객체를 준다.

피드백 줄에는 회원을 가리키는 값이 없다. 장소, 밤, 그 계획에 마지막으로 남긴 평가를 옮겨 적고, 계획 번호만 이어 둔다.
계획이 지워지면(탈퇴) 그 번호도 비운다.

### 의견 보내기

```
POST /api/v1/feedback
```

```json
{ "category": "FORECAST", "comment": "구름 지도가 실제보다 맑게 보였어요.", "path": "/s/1/2026-12-20" }
```

| 필드 | 설명 |
|---|---|
| `category` | 필수. `FORECAST`, `SPOT`, `APP`, `IDEA`, `OTHER` |
| `comment` | 필수. 1~1000자. 앞뒤 공백은 걷어 낸다 |
| `path` | 선택. 의견을 남긴 화면의 경로. 200자까지 |

로그인하지 않아도 된다. 토큰을 보내도 회원을 적지 않는다. 주소도 저장하지 않는다. 201과 `{ "id": 31 }`을 준다. 한 주소에서
한 시간에 5건, 서비스 전체로 한 시간에 60건까지 받고 넘으면 429다.

### 피드백 목록 (관리자)

```
GET /api/v1/admin/feedback?page=0&size=20
```

계획의 피드백과 의견을 함께 새것부터 준다. `page`는 0부터, `size`는 1~100(기본 20)이다.

```json
{
  "page": 0, "size": 20, "hasNext": false,
  "items": [
    { "id": 32, "type": "PLAN", "createdAt": "2026-12-25T12:30:00+09:00", "planId": 12, "date": "2026-12-24",
      "place": { "type": "SPOT", "spotId": 1, "name": "강릉 안반데기", "latitude": 37.6286, "longitude": 128.7378 },
      "went": true, "matched": false, "reasons": ["CLOUD"], "comment": "자정부터 흐렸어요.",
      "snapshot": { "kind": "DAY_OF", "level": "STRONG", "takenAt": "2026-12-24T15:00:00+09:00", "night": { "...": "nights[] 항목" } } },
    { "id": 31, "type": "GENERAL", "createdAt": "2026-12-20T12:00:00+09:00", "category": "FORECAST",
      "comment": "구름 지도가 실제보다 맑게 보였어요.", "path": "/s/1/2026-12-20" }
  ]
}
```

`snapshot`은 피드백을 남길 때 그 계획에 마지막으로 남긴 기록이다. `kind`는 `CREATED`(만들거나 날짜, 장소를 바꿨을 때),
`PLAN_CHANGED`, `PLAN_PREVIEW`, `PLAN_CONFIRM`(그 알림을 보냈을 때), `DAY_OF`(그날 15:00)다. `night`는 그때의 밤 객체를
그대로 담는다. 값이 없는 필드는 빠진다.

### 계획 알림

[좋은 밤 알림](#15-좋은-밤-알림)과 같은 구독으로, 그 회원의 모든 기기에 보낸다. 좋은 밤 알림을 꺼 두어도 간다. 기기가
없으면 보내지 않는다. 본문의 필드는 [알림 본문](#알림-본문)과 같고, `url`은 `/plans/{id}`, `tag`는 `plan-{id}`다.

| `kind` | 언제 | 예 |
|---|---|---|
| `PLAN_CHANGED` | 새 예보로 등급이 알려 준 등급과 달라졌을 때(좋아져도). 계획한 날에는 맑은 시간 시작이 알려 준 것과 2시간 이상 옮겨졌을 때도 | "내일 밤 별 보기 어려워요" / "강릉 안반데기 예보가 나빠졌어요. 모레 밤이 더 좋아요." |
| `PLAN_PREVIEW` | 전날 20:00. 바뀐 것이 없어도 | "내일 밤 별 보기 아주 좋아요" / "강릉 안반데기에 가기로 한 밤이에요. 저녁 7시부터 맑아요." |
| `PLAN_CONFIRM` | 그날 15:00. 바뀐 것이 없어도 | "오늘 밤 별 보기 좋아요" / "…저녁 7시부터 맑아요. 오후 4시 10분에 출발하면 맞춰 도착해요." |
| `PLAN_FEEDBACK` | 다음 날 12:00에 한 번. 피드백을 남기지도 건너뛰지도 않았을 때 | "어젯밤 별 보기는 어땠어요?" |

- 예보는 새 모델 실행이 나올 때마다(서버가 10분마다 확인한다) 다가오는 계획을 다시 평가한다. 직전 실행이 아니라 마지막으로
  알려 준 등급과 견주므로, 나빠졌다 되돌아오면 알림이 가지 않는다.
- 23:00~08:00에는 바뀜을 미뤘다가 08:00에 그때의 예보로 한 번 보낸다. 그사이 알려 준 등급으로 돌아왔으면 보내지 않는다.
  계획한 날 15:00부터 그 밤이 끝날 때까지는 밤에도 바로 보낸다.
- 바뀜을 보낸 지 3시간이 안 됐으면 예고와 확정은 건너뛴다.
- 그 밤의 맑은 시간(없으면 어두운 시간)이 끝난 뒤에는 보내지 않는다.
- 예고와 피드백 요청은 12시간, 확정과 바뀜은 6시간 동안 푸시 서비스가 기기를 기다린다. 확정과, 계획한 날의 바뀜은
  `Urgency: high`로 보낸다.

계획을 둔 밤에는 그 장소가 좋은 밤 알림(`PREVIEW`, `CONFIRM`, `CANCEL`)에서 빠진다. 같은 곳을 두 번 알리지 않기 위해서다.
저장한 다른 장소는 그대로 알린다.

출발지 좌표는 그 밤이 지나고 30일 뒤 매일 04:50(한국 시간)의 정리 작업이 지운다. 탈퇴하면 계획과 기록이 모두 지워진다.