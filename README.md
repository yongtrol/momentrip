# Momentrip

> 나만의 맞춤 여행 플래너

사용자가 고른 여행 취향을 저장하고, 한국관광공사 TourAPI로 취향에 맞는 관광지를 찾아 주는 Android 앱입니다.

## 주요 기능

| 기능 | 설명 | 관련 코드 |
| --- | --- | --- |
| 스플래시 · 자동 분기 | 2초 후 Firestore에 저장된 취향이 있으면 홈으로, 없으면 취향 선택 화면으로 이동 | `SplashActivity` |
| 취향 선택 · 저장 | 7개 태그(맛집·카페, 축제·행사, 전시·문화·실내, 가성비, 자연·휴식·명소, 액티비티·스포츠, 쇼핑·시장) 중복 선택 후 Firestore `users` 컬렉션에 저장 | `PreferenceActivity` |
| 홈 | 저장된 취향 표시, 취향 다시 선택하기, 메인으로 이동 | `HomeActivity` |
| 하단 탭 메인 | 내 취향 / 메인 화면 / 검색·필터 탭 전환 | `MainActivity` |
| 내 취향 탭 | 저장된 취향을 Chip으로 표시, 재진입 시 갱신 | `FavoriteFragment` |
| 관광지 검색 · 필터 | 키워드와 취향(contentTypeId)으로 TourAPI 조회 후 목록 표시 | `FilterActivity`, `TouristAdapter`, `FilterRepository` |

## 화면 흐름

```
SplashActivity ──(취향 있음)──▶ HomeActivity ──▶ MainActivity (하단 탭)
      │                              ▲              ├─ 내 취향  (FavoriteFragment)
      └──(취향 없음/실패)──▶ PreferenceActivity ─┘      ├─ 메인 화면 (HomeFragment)
                                                     └─ 검색/필터 (SearchFragment)
```

## 기술 스택

| 구분 | 사용 기술 |
| --- | --- |
| 언어 · 플랫폼 | Kotlin, Android (minSdk 26 / targetSdk 36), Java 11 |
| UI | ViewBinding, Material Components, ConstraintLayout, RecyclerView |
| 네트워크 | Retrofit 2.9.0, Gson Converter, OkHttp Logging Interceptor 4.12.0 |
| 비동기 | Kotlin Coroutines (`lifecycleScope`) |
| 데이터베이스 | Firebase Firestore (BoM 34.19.0), Firebase Analytics |
| 외부 API | 한국관광공사 TourAPI `KorService2` (`searchKeyword2`, `areaBasedList2`) |
| 빌드 | Gradle Kotlin DSL, AGP 9.0.1 |

## 프로젝트 구조

```
app/src/main/java/com/example/momentrip/
├── activity/     # Splash, Preference, Home, Main, Filter 화면
├── fragment/     # 하단 탭: Favorite, Home, Search
├── adapter/      # TouristAdapter (관광지 목록 RecyclerView)
├── model/        # PlaceItem, TourAPI 응답 매핑 클래스
├── network/      # RetrofitClient, TourApiService
└── repository/   # FilterRepository (취향 → contentTypeId 매핑)
```

## 데이터

**TourAPI 취향 매핑** (`FilterRepository`)

| 취향 | contentTypeId |
| --- | --- |
| 맛집/카페 | 39 |
| 축제/행사 | 15 |
| 전시/문화/실내 | 14 |
| 자연/휴식/명소 | 12 |
| 액티비티/스포츠 | 28 |
| 쇼핑/시장 | 38 |
| 가성비 | 없음 (전체 조회) |

**Firestore 구조**

```
users/{userId}
  ├── preferences: ["#맛집 #카페", "#가성비", ...]
  └── updatedAt: Timestamp
```

## 실행 방법

1. 저장소를 클론하고 Android Studio로 엽니다.
   ```bash
   git clone https://github.com/yongtrol/momentrip.git
   ```
2. [공공데이터포털](https://www.data.go.kr)에서 한국관광공사 국문 관광정보 서비스(KorService2) 키를 발급받아 프로젝트 루트 `local.properties`에 추가합니다.
   ```properties
   TOUR_API_KEY=발급받은_서비스키
   ```
3. Firebase 콘솔에서 Android 앱(`com.example.momentrip`)을 등록하고, 받은 `google-services.json`을 `app/` 폴더에 넣습니다. Firestore를 활성화합니다.
4. Gradle Sync 후 에뮬레이터나 기기에서 실행합니다.

`local.properties`와 `google-services.json`은 키가 들어 있으므로 커밋하지 않습니다.

## 현재 한계

- 로그인 없이 임시 사용자 ID `test_user_01`로 모든 취향을 저장합니다.
- `HomeFragment`, `SearchFragment`는 아직 비어 있습니다. 검색은 `FilterActivity`에서 테스트 중입니다.
- 취향 버튼 텍스트(`#맛집 #카페`)와 `FilterRepository`의 매핑 키(`맛집/카페`)가 달라 저장된 취향으로는 필터 코드가 매칭되지 않습니다.

## 브랜치

| 브랜치 | 내용 |
| --- | --- |
| `master` | 기본 브랜치 |
| `중간발표분` | 중간발표 시점 버전 |
| `1108-1차-백업본` | 11/08 백업 |
| `feature/naver-map-schedule`, `-v2` | 네이버 지도 · 일정 기능 작업 |
