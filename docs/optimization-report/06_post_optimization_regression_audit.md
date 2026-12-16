# 06 — Báo cáo Rà soát Bug Hồi quy sau Tối ưu (Post-Optimization Regression Audit)

> **Mục đích:** Tổng hợp nguyên nhân gốc rễ, mức độ tin cậy, bằng chứng mã nguồn, kiểm toán hợp đồng Socket/REST, phân tích khoảng trống unit test và kế hoạch khoanh vùng bằng log/test cho các lỗi hồi quy phát hiện khi kiểm thử thực tế sau chuỗi tối ưu Lô 1–5 và sau PR #36.
> **Phạm vi đối chiếu:** Android client đã merge PR #36 (`ea6c9e3`) và **PR #37 (`ad0847f`)** vào `main`, đồng thời hoàn tất UAT trên APK Release ký thật (`latest`, 16/12/2026). Backend/Web đã deploy lên `a06cc1c` (gồm SHA-1 Release Project `808588686055`, Brevo SMTP, `/.well-known/assetlinks.json`, BUG-16, 3 bucket rate limit auth, và cơ chế `guestToken` PR #25).

---

## 1. Tóm tắt Tổng quan (Summary Matrix)

| Mã lỗi | Triệu chứng thực tế | Mức độ tin cậy | Trạng thái | Hành động đề xuất |
| :--- | :--- | :---: | :--- | :--- |
| **BUG-REG-01A** | Google Sign-In báo *"Không tìm thấy tài khoản Google"* dù máy có tài khoản | **100%** | **ĐÃ FIX & MERGE (PR #36 + Backend Console)** — Android đổi sang `GetSignInWithGoogleOption` (`ea6c9e3`), Backend thêm SHA-1 Release trên Google Cloud Project `808588686055` | Picker tài khoản đã hiển thị bình thường; xem **BUG-REG-01C** cho bất ổn mạng GMS |
| **BUG-REG-01B** | Bug ẩn sau khi qua 1A: `credential is GoogleIdTokenCredential` luôn sai | **100%** | **ĐÃ FIX & MERGE (PR #36)** — parse `CustomCredential` qua `GoogleIdTokenCredential.createFrom(credential.data)` (`ea6c9e3`) | Đã xác minh token hợp lệ & `200 OK` trên máy thật |
| **BUG-REG-01C** | Google Sign-In lúc được lúc không (chọn xong im lìm, không báo lỗi) | **100%** | **ĐÃ FIX & MERGE (PR #37 `ad0847f` + Release E2E PASS)** — nút Google loading + gợi ý mạng chậm sau 6s + snackbar timeout/mạng yếu + mờ/disable Login khi xong + `statusBarsPadding` + chặn `ON_RESUME` refresh trong `AuthGraph`; Console `808588686055` đã thêm SHA-1 Release | Đã xác minh đăng nhập Google mượt trên Release ký thật (Live 4 & máy ngoài) |
| **BUG-REG-02** | Vào Home có mạng nhưng 50/50 ra placeholder *"Không có kết nối mạng"*, bấm Thử lại bình thường | **100%** | **ĐÃ FIX & MERGE (PR #36)** — rebind guest `AutoStampedEpoch` và không hủy response không `Set-Cookie`/không gửi cookie auth (`ea6c9e3`) | Đã xác minh xanh bằng `MockWebServer` trong `AuthAndHomeRaceRegressionTest` |
| **BUG-REG-03A** | Player trả lời trên app bị lỗi, Host không nhận được (Web hoạt động bình thường) | **100%** | **ĐÃ FIX & MERGE (PR #36 + E2E Release PASS)** — `question:answer` gửi đủ `{ answer, index }` (`ea6c9e3`) | Đã xác nhận E2E chơi đủ luồng trên bản Release ký thật; còn đo độ trễ ACK `ms` (T17 PARTIAL) |
| **BUG-REG-03B** | Host bấm chuyển câu thủ công (`game:next`) bị backend từ chối *(phát hiện thêm khi rà toàn bộ socket)* | **100%** | **ĐÃ FIX & MERGE (PR #36 + E2E Release PASS)** — `game:next` gửi `{ index, phase }`, thu hẹp `canAdvance` bỏ `QUESTION_LOCKED` (`ea6c9e3`) | Đã xác nhận E2E chơi đủ luồng trên bản Release ký thật |
| **BUG-REG-04A** | Tab Hoạt động báo *"Bạn cần đăng nhập để xem nội dung này"* (Guest sau khi chơi 1 trận) | **100%** | **ĐÃ FIX & MERGE (PR #37 `ad0847f` — T09, Release E2E PASS)** — mã hóa AES-256-GCM cho `guestToken` trong `GuestIdentityStore`, đổi header `x-guest-id` → `x-guest-token`, hỗ trợ `/guest-session/rotate`, `/revoke` & tự làm mới phiên khi `401 GAME_AUTH_REQUIRED`/`403 GAME_FORBIDDEN` | Đã kiểm thử E2E Guest chơi trận và mở lại tab Hoạt động xem lịch sử trên Release thật |
| **BUG-REG-04B** | Bấm *Thử lại* ở Tab Hoạt động chuyển sang *"Không có kết nối mạng"* dù mạng khỏe | **100%** | **ĐÃ FIX & MERGE (PR #36)** — `TokenAuthenticator` bỏ qua refresh nếu không có `refreshToken` cookie hợp lệ và bảo toàn `RefreshErrorException` (`ea6c9e3`) | Đã xác minh xanh bằng `AuthAndHomeRaceRegressionTest` & Release E2E |
| **BUG-REG-05** | Mọi Deep Link (trừ `/join`) sau khi mở app đều rơi về màn `Home` | **100%** | **ĐÃ FIX & MERGE (PR #36 + T12 App Links PASS)** — thêm `android:launchMode="singleTask"` + `AppNavGraph` chờ rời `Route.Splash` (`ea6c9e3`), OS xác nhận `always : 20000004a` | Đã test mở đúng màn từ app ngoài trên bản Release thật |
| **BUG-REG-06** | Đổi mật khẩu xong báo *"Phiên hiện tại vẫn được giữ"*, nhưng thoát ra màn Hồ sơ lại thành chưa đăng nhập | **100%** | **ĐÃ FIX & MERGE (PR #37 `ad0847f` + Unit test PASS)** — `ChangePasswordUseCase` gọi `finishLocal(token, completed = true)` và `AccountSecurityViewModel` phát `SessionEnded` yêu cầu đăng nhập lại bằng mật khẩu mới | Đã đồng bộ contract `session_version` với Backend |

---

## 2. Phân tích Chi tiết từng Nhóm lỗi

### 2.1. BUG-REG-01 — Google Sign-In báo "Không tìm thấy tài khoản Google"

#### Hiện tượng
Bấm nút **Google** ở màn Đăng nhập trên nhiều thiết bị chắc chắn có sẵn tài khoản Google đều hiện snackbar `"Không tìm thấy tài khoản Google"`.

#### Bằng chứng mã nguồn
- [LoginScreen.kt](../../feature/auth/src/main/java/android/kma/myquizzapp/feature/auth/presentation/login/LoginScreen.kt#L96-L136):
  - Dòng 102–108 dùng `GetGoogleIdOption` (One Tap) với `serverClientId = "808588686055-l416uahi6qvb0o8n8q0h7mee85avutmc.apps.googleusercontent.com"`.
  - Dòng 125–127: `catch (e: NoCredentialException)` chỉ ghi `Timber.e("NoCredentialException")`, **nuốt hoàn toàn `e.type` và `e.errorMessage`**.
  - Dòng 117–122: kiểm tra `if (credential is GoogleIdTokenCredential)` thay vì `CustomCredential`.

#### Phân tích hai lớp lỗi
1. **Lớp 1A — Nguyên nhân ném `NoCredentialException` (Độ tin cậy ~85%, vẫn dưới ngưỡng 90% cho đến khi đọc được `e.errorMessage`):**
   - **Giả thuyết 1 (khả năng rất cao — khớp bối cảnh test Release R8 từ GitHub):** Toàn bộ đợt test thực tế chạy trên bản **`myquizapp-release.apk` từ GitHub Release (PR #35)**, ký bằng khóa Release mới `myquizz-release.jks`. **SHA-1 của khóa Release mới chưa được đăng ký** trong Android OAuth Client (`android.kma.myquizzapp`) trên Google Cloud Console (cùng project với `serverClientId = 808588686055-...`), hoặc OAuth Consent Screen đang ở chế độ *Testing*. Khi Play Services xác thực `(packageName, SHA-1)` thất bại, Credential Manager trả về `NoCredentialException` (ví dụ mã `[16]`).
   - **Giả thuyết 2:** Nút bấm chủ động *"Google"* đang dùng `GetGoogleIdOption` (Google One Tap) thay vì `GetSignInWithGoogleOption`. One Tap bị giới hạn cooldown 24 giờ khi người dùng từng đóng prompt (`[28436]`) và từ chối nếu thiết bị tắt cài đặt *Google Account sign-in prompts*.
   - **Đã loại trừ R8/ProGuard:** Đã kiểm tra AAR `androidx.credentials:credentials-play-services-auth:1.5.0` — thư viện có sẵn consumer `proguard.txt` giữ `CredentialProviderPlayServicesImpl`. *(Lưu ý: bản Release R8 strip `Timber.d/i/v` theo `proguard-rules.pro`, chỉ giữ `Timber.w/e` — vì vậy log khoanh vùng phải dùng `Timber.w/e` không chứa PII/token hoặc chạy trên bản Debug).*
2. **Lớp 1B — Bug ẩn chắc chắn xảy ra sau khi vượt qua `NoCredentialException` (Độ tin cậy 100%):**
   - Đối chiếu bytecode `googleid-1.1.1`: `GoogleIdTokenCredential extends androidx.credentials.CustomCredential` và chỉ cung cấp `GoogleIdTokenCredential.createFrom(Bundle)`.
   - `CredentialManager.getCredential()` trả về `CustomCredential` (với `type` là `TYPE_GOOGLE_ID_TOKEN_CREDENTIAL` hoặc `TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL`), **không** trả trực tiếp thể hiện `GoogleIdTokenCredential`. Vì vậy nhánh `if (credential is GoogleIdTokenCredential)` ở dòng 117 sẽ rơi vào `else` và báo `"Loại credential không hợp lệ"`.

#### Bước khoanh vùng bắt buộc (trước khi sửa 1A)
- Thêm log debug (không log token/email) in `e.type`, `e.errorMessage`, và tên class ngoại lệ tại nhánh `NoCredentialException` / `GetCredentialException`.
- Chạy 1 lần trên máy thật để lấy mã lỗi thực tế từ Play Services (`[16]` / `[28436]` / khác), đồng thời đối chiếu SHA-1 của APK đang cài với Google Cloud Console.

---

### 2.2. BUG-REG-02 — Vào Home có mạng nhưng 50/50 ra placeholder "Không có kết nối mạng"

#### Hiện tượng
Mở app khi mạng ổn định, màn `Home` có tỷ lệ khoảng 50/50 hiển thị card lỗi `"Không thể tải nội dung / Không có kết nối mạng / Thử lại"`. Bấm **Thử lại** lập tức tải được bình thường.

#### Nguyên nhân gốc rễ (Độ tin cậy ~95%)
Xảy ra **race condition vòng đời `CredentialEpoch`** giữa request kiểm tra phiên của `SplashViewModel` và request tải feed của `HomeViewModel` vì cả hai chạy song song trên cùng `OkHttpClient` xác thực:

```mermaid
sequenceDiagram
    participant Splash as SplashViewModel
    participant Home as HomeViewModel
    participant Auth as TokenAuthenticator / SessionRepo
    participant Life as CredentialLifecycle
    participant Inter as CredentialCookieInterceptor
    participant API as Backend

    Splash->>API: GET /v1/users/me [epoch=0]
    Splash-->>Home: Navigate ngay (không await)
    Home->>API: GET /v1/quizzes/home [epoch=0]

    API-->>Splash: 401 (Guest / cookie hết hạn)
    Auth->>API: POST /v1/auth/refresh [epoch=0]
    API-->>Auth: 400/401 (isSessionTerminal)
    Auth->>Life: retireAfterTerminal(epoch=0) -> epoch = 1

    alt GET /quizzes/home xong trước khi epoch=1
        API-->>Inter: 200 OK
        Inter->>Life: save(epoch=0, []) -> true
        Inter-->>Home: Result.Success (Home load OK)
    else GET /quizzes/home tới load()/save() sau khi epoch=1
        API-->>Inter: 200 OK (dù không có Set-Cookie!)
        Inter->>Life: save(epoch=0, []) -> false (0 != 1)
        Inter-->>Home: throw IOException("Credential lifetime retired")
        Note over Home: ApiCallResult map IOException -> AppError.Network<br/>UI hiển thị "Không có kết nối mạng"
    end
```

#### Bằng chứng mã nguồn
- [SplashViewModel.kt](../../app/src/main/java/android/kma/myquizzapp/presentation/splash/SplashViewModel.kt#L41-L49): bắn `refreshSession()` bất đồng bộ rồi lập tức đặt `UiState.Ready` để vào Home.
- [HomeViewModel.kt](../../feature/home/src/main/java/android/kma/myquizzapp/feature/home/presentation/HomeViewModel.kt#L68-L71): `init` gọi ngay `loadHomeContent()` -> `quizApi.getHomeContent()`.
- [NetworkModule.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/di/NetworkModule.kt#L52-L66) và [L101-L103](../../core/network/src/main/java/android/kma/myquizzapp/core/network/di/NetworkModule.kt#L101-L103): `quizApi` dùng `okHttpClient` có `CredentialStampInterceptor`, `CredentialCookieInterceptor`, và `TokenAuthenticator`.
- [TokenAuthenticator.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/cookie/TokenAuthenticator.kt#L46-L48) và [SessionRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/repository/SessionRepositoryImpl.kt#L113-L116): khi `GET /users/me` fail terminal (Guest không có cookie hoặc cookie hết hạn), gọi `retireAfterTerminal` / `retireAndClear` làm tăng `epoch` từ `0 -> 1`.
- [CredentialCookieInterceptors.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/cookie/CredentialCookieInterceptors.kt#L39-L52):
  - Trước khi gửi: `lifecycle.load(epoch=0, ...)` trả `null` -> `throw IOException("Credential lifetime unavailable")`.
  - Sau khi nhận HTTP 200 (kể cả khi `received` là danh sách `Set-Cookie` rỗng): `lifecycle.save(epoch=0, ...)` trả `false` -> `response.close()` -> `throw IOException("Credential lifetime retired")`.
- [ApiCallResult.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/result/ApiCallResult.kt#L117-L121): ánh xạ **mọi `IOException`** thành `AppError.Network` -> [AppErrorExt.kt](../../core/common/src/main/java/android/kma/myquizzapp/core/common/error/AppErrorExt.kt#L9) hiển thị `"Không có kết nối mạng"`.
- Khi người dùng bấm **Thử lại**, `GET /users/me` đã kết thúc và `epoch` đã ổn định ở `1`, nên `GET /quizzes/home` mang `epoch=1` và tải thành công 100%.

#### Bước kiểm chứng trước khi sửa
- Viết unit test `MockWebServer` tái hiện chính xác 2 request song song `GET /users/me` (trả 401 -> `/auth/refresh` fail) và `GET /quizzes/home` (trả 200 chậm hơn một nhịp) trên cùng `CredentialLifecycle`.
- Bổ sung log debug cho `IOException` tại `ResultCall.toAppError()` để loại trừ khả năng có thêm nguyên nhân thứ hai (ví dụ cold TLS timeout trên mạng di động).

---

### 2.3. BUG-REG-03 — Socket trả lời lỗi, Host không nhận được & Kiểm toán toàn bộ Socket

#### Lệch 3A — `question:answer` thiếu trường `index` (Độ tin cậy 100%)
- **Backend** (`backend/src/modules/game/game.socket.ts` L1080–L1085, commit `37038f6`):
  ```ts
  const body = (payload ?? {}) as { answer?: unknown; index?: number }
  const index = selfPaced ? player.current_question_index : session.current_question_index
  if (!Number.isInteger(body.index) || body.index !== index)
    throw new AppError(409, 'Question is not current', 'GAME_QUESTION_LOCKED')
  ```
- **Web hoạt động** (`frontend/src/composables/useGameSocket.js` L156, commit `37038f6`): gửi `{ answer: value, index: game.index }`.
- **Android bị lỗi** ([PlayerGameSocketRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/PlayerGameSocketRepositoryImpl.kt#L24-L29)):
  ```kotlin
  payload = JSONObject().put("answer", answer.toWireValue())
  ```
  **Thiếu hoàn toàn trường `"index"`**, nên `Number.isInteger(body.index)` ở server luôn `false` -> server trả ACK lỗi `{ error: { code: "GAME_QUESTION_LOCKED" } }`, không ghi đáp án, không emit `host:answer-received` / `host:player-progress`.
- **Hệ quả UI** ([GameViewModel.kt](../../feature/game-player/src/main/java/android/kma/myquizzapp/feature/game_player/presentation/GameViewModel.kt#L633-L645)): vì `GAME_QUESTION_LOCKED` không thuộc `FATAL_CODES`, app hiển thị `"Đang xác nhận câu trả lời với máy chủ…"` rồi gọi `session.sync()`; `game:state` trả về câu hỏi chưa trả lời nên mở khóa lại input như chưa từng gửi.

#### Lệch 3B — `game:next` của Host thiếu payload `{ index, phase }` (Độ tin cậy 100% — phát hiện thêm)
- **Backend** (`backend/src/modules/game/game.socket.ts` L933–L938, commit `37038f6`):
  ```ts
  const expected = payload as { index?: unknown; phase?: unknown } | null
  if (!expected || !Number.isInteger(expected.index) ||
    !['question_active', 'showing_results'].includes(String(expected?.phase)))
    throw new AppError(400, 'Current question and phase are required', 'VALIDATION_ERROR')
  ```
- **Web hoạt động** (`frontend/src/composables/useGameSocket.js` L136): gửi `{ index: game.index, phase: game.currentPhase }`.
- **Android bị lỗi:**
  - [HostGameSocketRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/HostGameSocketRepositoryImpl.kt#L59): `client.emit(GameSocketEvents.GAME_NEXT)` — **không gửi payload**, luôn ăn `400 VALIDATION_ERROR`.
  - [HostGameUiState.kt](../../feature/game-host/src/main/java/android/kma/myquizzapp/feature/game_host/presentation/hostgame/HostGameUiState.kt#L143-L149): `canAdvance` còn cho bấm ở `GamePhase.QUESTION_LOCKED`, pha này bị backend từ chối `VALIDATION_ERROR`.

#### Bảng đối chiếu toàn bộ sự kiện Socket namespace `/game` (Android `5aca418` vs Backend `37038f6`)

##### A. Client -> Server (11 sự kiện)

| Sự kiện | Backend yêu cầu | Android đang gửi | Kết quả |
| :--- | :--- | :--- | :---: |
| `lobby:join` | Không payload | Không payload ([GameSocketClient.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/GameSocketClient.kt#L253)) | Khớp |
| `lobby:leave` | Không payload | Không payload ([PlayerGameSocketRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/PlayerGameSocketRepositoryImpl.kt#L20)) | Khớp |
| `lobby:config-update` (ACK) | `{ config }` hoặc bare config | `{ config: ... }` ([HostGameSocketRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/HostGameSocketRepositoryImpl.kt#L46-L54)) | Khớp |
| `game:start` | Không payload | Không payload ([HostGameSocketRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/HostGameSocketRepositoryImpl.kt#L57)) | Khớp |
| `game:next` | `{ index: int, phase: 'question_active' \| 'showing_results' }` | **Không payload** ([HostGameSocketRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/HostGameSocketRepositoryImpl.kt#L59)) | **LỆCH (BUG-REG-03B)** |
| `game:pause` | Không payload | Không payload | Khớp |
| `game:resume` | Không payload | Không payload | Khớp |
| `game:end` | Không payload | Không payload | Khớp |
| `question:answer` (ACK) | `{ answer, index: int }` | **`{ answer }` (thiếu `index`)** ([PlayerGameSocketRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/PlayerGameSocketRepositoryImpl.kt#L24-L29)) | **LỆCH (BUG-REG-03A)** |
| `question:next` | Không payload | Không payload | Khớp |
| `player:sync` | Không payload | Không payload | Khớp |

##### B. Server -> Client (20 sự kiện)
Toàn bộ 20 sự kiện đăng ký trong [GameSocketEvents.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/GameSocketEvents.kt#L99-L120) và map tại [GameEventMapper.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/GameEventMapper.kt#L50-L72) (`lobby:updated`, `error`, `game:state`, `game:countdown`, `game:started`, `game:ended`, `question:started`, `question:locked`, `question:results`, `question:personal-results`, `question:awaiting_next`, `question:timeout`, `answer:received`, `host:question`, `host:answer-received`, `host:player-progress`, `player:finished`, `player:eliminated`, `leaderboard:updated`, `leaderboard:host`) đã được đối chiếu từng trường DTO trong [SocketDtos.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/dto/SocketDtos.kt), [HostSocketDtos.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/dto/HostSocketDtos.kt), [PersonalQuestionResultDto.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/socket/dto/PersonalQuestionResultDto.kt) với `backend/src/modules/game/game.socket.ts` và `backend/src/docs/socket.channels.ts`: **khớp hoàn toàn** (chưa phát hiện lệch trường parse nào khác).

> *Ghi chú tối ưu nhỏ (không gây lỗi):* [PlayerGameSessionUseCase.kt](../../feature/game-player/src/main/java/android/kma/myquizzapp/feature/game_player/domain/PlayerGameSessionUseCase.kt#L17-L20) gọi liên tiếp `joinLobby()` + `sync()`, trong khi `onLobbyJoin` ở backend đã tự gửi `sendSelfQuestion`/`onSync` khi trận đang `active`, gây gửi kép `game:state`.

---

### 2.4. BUG-REG-04 — Tab Hoạt động báo "Bạn cần đăng nhập...", bấm Thử lại ra "Không có kết nối mạng"

#### Hiện tượng
Chơi 1 trận với tư cách Guest -> mở tab **Hoạt động** -> hiện `"Bạn cần đăng nhập để xem nội dung này"` -> bấm **Thử lại** -> chuyển thành `"Không có kết nối mạng"` dù mạng vẫn bình thường.

#### Phân tích hai giai đoạn lỗi
1. **Giai đoạn 4A — "Bạn cần đăng nhập để xem nội dung này" (Độ tin cậy 100%):**
   - Sau khi Guest chơi 1 trận, `GuestIdentityStore` đã có UUID thiết bị (trước khi chơi trận nào thì UUID `null`, [LoadGameHistoryUseCase.kt](../../app/src/main/java/android/kma/myquizzapp/domain/activity/LoadGameHistoryUseCase.kt#L33-L34) trả rỗng ngay mà không gọi API).
   - Khi có UUID, app gọi `GET /v1/games/history` kèm header cũ `x-guest-id` ([GameApiService.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/api/GameApiService.kt#L54-L61)).
   - Backend online đã triển khai C04 (`backend/src/modules/game/game.controller.ts` L20–L29, commit `37038f6`): chỉ đọc `x-guest-token`, bỏ qua `x-guest-id` -> trả `401 GAME_AUTH_REQUIRED` -> [AppErrorExt.kt](../../core/common/src/main/java/android/kma/myquizzapp/core/common/error/AppErrorExt.kt#L71) dịch thành `"Bạn cần đăng nhập để xem nội dung này"`.
2. **Giai đoạn 4B — Bấm Thử lại chuyển sang "Không có kết nối mạng" (Độ tin cậy ~85–90%, cần đặt log xác nhận):**
   - `gameApi` đi qua `OkHttpClient` có [TokenAuthenticator.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/cookie/TokenAuthenticator.kt#L25-L57) ([NetworkModule.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/di/NetworkModule.kt#L176-L206)).
   - Dù Guest **không hề có cookie `refreshToken`**, mỗi response `401` (`GET /users/me`, `GET /games/history`) đều khiến `TokenAuthenticator` gọi `POST /v1/auth/refresh`.
   - Backend gắn `authRateLimiter` lên `/auth/refresh` (`backend/src/modules/auth/auth.route.ts` L17; `rate.limit.middleware.ts` L181–L187): giới hạn **5 request / 2 phút / IP** (dùng chung với login/register/google).
   - Trong 5 lượt đầu, `/auth/refresh` trả `400 AUTH_REFRESH_INVALID` (`isSessionTerminal = true`) -> `TokenAuthenticator` trả `null` -> UI nhận đúng lỗi gốc `401 GAME_AUTH_REQUIRED`.
   - Khi chạm lượt thứ 6 trong 2 phút (ví dụ lúc bấm *Thử lại*), `/auth/refresh` trả **`429 RATE_LIMITED`**. Vì `RATE_LIMITED` **không** nằm trong `isSessionTerminal`, [TokenAuthenticator.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/cookie/TokenAuthenticator.kt#L51-L54) rơi vào nhánh `else` và ném `IOException("Session refresh temporarily unavailable")` -> [ApiCallResult.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/result/ApiCallResult.kt#L119) ánh xạ thành **`AppError.Network`** -> UI hiển thị **`"Không có kết nối mạng"`**.
   - *Hệ lụy đi kèm:* Cơ chế Guest tự bắn `POST /auth/refresh` khi không có cookie này cũng là nguyên nhân làm người dùng bình thường bị cạn quota `authRateLimiter` (5 req/2 phút) rất nhanh.

#### Bước khoanh vùng bắt buộc (chốt 100% cho 4B)
- Đặt log debug tại `TokenAuthenticator.authenticate()` (ghi HTTP path, có/không có cookie trong store, và `AppError` của `refreshResult` — không ghi giá trị cookie) để xác nhận chính xác `/auth/refresh` trả `RATE_LIMITED` (429) hay một `IOException` khác.
- Viết unit test `TokenAuthenticator` cho 2 kịch bản còn thiếu: (1) Guest không cookie gặp 401; (2) `/auth/refresh` trả `429 RATE_LIMITED`.

---

### 2.5. BUG-REG-05 — Tranh chấp Splash vs Deep Link khiến mọi App Link rơi về Home

#### Hiện tượng
Bấm các link `https://myquizz.dpdns.org/discover`, `/quizzes/{id}`, `/history/{id}`, `/library`, `/reset-password...` từ ứng dụng bên ngoài (Notes/Mail/Browser) và chọn mở bằng MyQuizApp -> app luôn kết thúc ở màn **`Home`** thay vì màn đích của link.

#### Nguyên nhân gốc rễ (Độ tin cậy 100%)
Có 2 lỗi phối hợp với nhau:

```mermaid
sequenceDiagram
    participant Ext as App ngoài (Notes/Mail)
    participant Act as MainActivity
    participant Nav as AppNavGraph
    participant Splash as SplashScreen

    Ext->>Act: ACTION_VIEW (https://myquizz.dpdns.org/discover)
    Note over Act: Thiếu launchMode="singleTask"<br/>-> luôn tạo Activity mới (onCreate)
    Act->>Nav: initialDeepLink = Discover
    Note over Nav: NavHost startDestination = Route.Splash
    Nav->>Nav: LaunchedEffect(initialDeepLink) chạy ngay frame 1<br/>navigate(Route.Discover) + onDeepLinkConsumed()
    Splash->>Nav: SplashViewModel.UiState.Ready<br/>navigate(Route.MainGraph) { popUpTo<Splash>(inclusive=true) }
    Note over Nav: Route.Discover bị pop sạch -> màn cuối là Route.Home!
```

#### Bằng chứng mã nguồn
1. **Race trong `AppNavGraph` với `SplashScreen`:**
   - [AppNavGraph.kt](../../app/src/main/java/android/kma/myquizzapp/navigation/AppNavGraph.kt#L206-L225): `NavHost` khởi đầu tại `startDestination = Route.Splash`.
   - [AppNavGraph.kt](../../app/src/main/java/android/kma/myquizzapp/navigation/AppNavGraph.kt#L114-L160): `LaunchedEffect(initialDeepLink)` chạy ngay frame đầu tiên khi vẫn đang ở `Route.Splash`, gọi `navController.navigate(...)` cho 6 nhánh (`ResetPassword`, `QuizDetail`, `QuizPreview`, `Discover`, `GameHistoryDetail`, `Library`) và gọi `onDeepLinkConsumed()` xóa `pendingDeepLink`. *(Riêng `JoinRoom` tránh được một phần vì giữ `pendingJoinCode` trên `Home`.)*
   - [SplashScreen.kt](../../app/src/main/java/android/kma/myquizzapp/presentation/splash/SplashScreen.kt#L39-L44): `LaunchedEffect(uiState)` nhận `SplashViewModel.UiState.Ready` và gọi `onNavigateToHome()` -> `navController.navigate(Route.MainGraph) { popUpTo<Route.Splash> { inclusive = true } }` ([AppNavGraph.kt](../../app/src/main/java/android/kma/myquizzapp/navigation/AppNavGraph.kt#L219-L223)), **xóa sạch điểm đích deep link và ép điều hướng về `Route.Home`**.
2. **Thiếu `launchMode` trên `MainActivity`:**
   - [AndroidManifest.xml](../../app/src/main/AndroidManifest.xml#L19-L21): `<activity android:name=".MainActivity" android:exported="true">` không khai báo `android:launchMode="singleTask"` (hoặc `singleTop`).
   - Do đó mỗi lần mở link từ app ngoài đều khởi tạo instance `MainActivity` mới (`onCreate()` -> `Route.Splash`) thay vì tái dùng Activity đang chạy qua [MainActivity.kt](../../app/src/main/java/android/kma/myquizzapp/MainActivity.kt#L38-L42) (`onNewIntent()`), khiến tranh chấp với `Splash` xảy ra 100% số lần bấm link.

---

## 3. Tại sao Bộ Unit Test hiện có không phát hiện ra 5 lỗi này?

| Lỗi bị lọt | Test hiện có trong repo | Lý do không bắt được |
| :--- | :--- | :--- |
| **BUG-REG-01** (Google Sign-In) | `feature/auth` chỉ có 3 file test (`AuthStorageFailureTest`, `PasswordResetValidationTest`, `RegisterInputValidationTest`) | Luồng `CredentialManager` nằm trực tiếp trong Composable `LoginScreen.kt`, **0 unit test / instrumented test** cho cả bước gọi `getCredential` lẫn bước parse `CustomCredential`. |
| **BUG-REG-02** (Home 50/50 Offline) | [HomeReconnectTest.kt](../../feature/home/src/test/java/HomeReconnectTest.kt#L35-L47), [CredentialCookieInterceptorsTest.kt](../../core/network/src/test/java/android/kma/myquizzapp/core/network/cookie/CredentialCookieInterceptorsTest.kt) | `HomeReconnectTest` mock `QuizRepository` & `SessionRepository`, không chạy qua `OkHttpClient` thật. `CredentialCookieInterceptorsTest` chỉ test rằng response cũ bị chặn ghi cookie khi logout, **không test** kịch bản request optional-auth (`GET /quizzes/home`, không có `Set-Cookie`) chạy song song với `GET /users/me` của Guest và bị biến thành `AppError.Network`. |
| **BUG-REG-03A & 03B** (Socket payload) | [GameViewModelTest.kt](../../feature/game-player/src/test/java/android/kma/myquizzapp/feature/game_player/presentation/GameViewModelTest.kt#L60), [HostGameViewModelTest.kt](../../feature/game-host/src/test/java/android/kma/myquizzapp/feature/game_host/presentation/hostgame/HostGameViewModelTest.kt), [SocketAckMapperTest.kt](../../core/network/src/test/java/android/kma/myquizzapp/core/network/socket/SocketAckMapperTest.kt#L124) | ViewModel test dùng `FakePlayerGameSocketRepository` / `FakeHostGameSocketRepository`; `SocketAckMapperTest` chỉ test **parse ACK chiều về**, **không có test kiểm tra JSON payload chiều gửi đi** của `PlayerGameSocketRepositoryImpl` / `HostGameSocketRepositoryImpl`, và không có contract test đối chiếu với Backend sau khi Backend bổ sung bắt buộc `index` / `{ index, phase }`. |
| **BUG-REG-04A** (Guest History C04) | [GameHistoryApiTest.kt](../../core/network/src/test/java/android/kma/myquizzapp/core/network/GameHistoryApiTest.kt#L58), [ActivityViewModelTest.kt](../../app/src/test/java/android/kma/myquizzapp/ActivityViewModelTest.kt#L62) | `GameHistoryApiTest` dùng `MockWebServer` và **tự assert header cũ `x-guest-id`** rồi tự trả HTTP 200 -> khi Backend nâng cấp C04 đòi `x-guest-token`, test vẫn PASS 100%. |
| **BUG-REG-04B** (Retry -> Network Error) | [TokenAuthenticationTest.kt](../../core/network/src/test/java/android/kma/myquizzapp/core/network/cookie/TokenAuthenticationTest.kt#L70-L113) | Mọi test trong file đều gọi `seedOldSession()` (giả định đã đăng nhập có sẵn cookie) và chỉ mock `/auth/refresh` trả `200`/`401`. **Chưa từng test** trường hợp Guest không có cookie gặp `401` hay `/auth/refresh` trả `429 RATE_LIMITED`. |
| **BUG-REG-05** (Splash vs Deep Link) | [AppDeepLinkParserTest.kt](../../app/src/test/java/android/kma/myquizzapp/navigation/AppDeepLinkParserTest.kt), [PasswordResetDeepLinkParserTest.kt](../../app/src/test/java/android/kma/myquizzapp/navigation/PasswordResetDeepLinkParserTest.kt) | Chỉ unit test thuần hàm **parse URI -> `AppDeepLink`**, hoàn toàn **không có test tích hợp `NavHost` + `SplashScreen` + `AppNavGraph`** hay kiểm tra `launchMode` trên `AndroidManifest.xml`. |

**Mẫu số chung của khoảng trống kiểm thử:**
1. **Mock ở biên interface** -> bỏ sót lỗi tương tác giữa các tầng thật (`NetworkModule` -> `OkHttpClient` -> `TokenAuthenticator` -> `CredentialCookieInterceptor` -> `ResultCall`).
2. **Fixture tĩnh theo contract cũ** -> khi Backend cập nhật hợp đồng (`question:answer`, `game:next`, C04 `x-guest-token`), mock tự phản hồi 200 làm test xanh giả.
3. **Không có test tích hợp Navigation / SDK hệ thống** -> bỏ sót race `Splash <-> DeepLink` và cách parse `CustomCredential` của Credential Manager.

---

## 4. Kế hoạch Hành động Đề xuất (Không sửa mù)

### Giai đoạn 1 — Đặt log khoanh vùng & viết test tái hiện cho các điểm < 90%
1. **BUG-REG-01A:** Thêm log debug `e.type` + `e.errorMessage` ở `LoginScreen.kt` (tuyệt đối không log token/email); kiểm thử 1 lần trên máy thật để chốt nguyên nhân (SHA-1 vs One Tap cooldown).
2. **BUG-REG-02 & BUG-REG-04B:**
   - Thêm log debug ở `TokenAuthenticator` (path, trạng thái có cookie hay không, `AppError` của refresh) và `ResultCall.toAppError()` (tên class + thông điệp `IOException` không chứa secret).
   - Viết 3 test tái hiện đỏ trước khi sửa:
     - `MockWebServer` race `GET /users/me` (401 -> retire epoch) song song `GET /quizzes/home` (200).
     - `TokenAuthenticator` khi Guest không có cookie gặp 401 (không được bắn `POST /auth/refresh`).
     - `TokenAuthenticator` khi `/auth/refresh` trả `429 RATE_LIMITED` (không được biến thành `AppError.Network`).

### Giai đoạn 2 — Bản sửa lỗi đã triển khai trên nhánh `work/fix-post-optimization-regressions`
1. **BUG-REG-03A & 03B (Socket — ĐÃ FIX):**
   - `GamePhase.wireValue`, `PlayerGameSocketRepository.submitAnswer(answer, questionIndex)` emit `{ answer, index }`, `HostGameSocketRepository.nextQuestion(index, phase)` emit `{ index, phase }`, tách `org.json.JSONObject` xuống `SocketIoManagedSocket` để JVM test kiểm được wire JSON, bỏ `GamePhase.QUESTION_LOCKED` khỏi `HostGameUiState.canAdvance`.
2. **BUG-REG-05 (Splash vs Deep Link — ĐÃ FIX):**
   - Bổ sung `android:launchMode="singleTask"` cho `MainActivity` và gating `isReadyToConsumeDeepLink(...)` trong `AppNavGraph.kt` để chờ rời `Route.Splash` mới tiêu thụ deep link.
3. **BUG-REG-01B & nút Google (ĐÃ FIX phía Android, 1A chờ Google Cloud Console):**
   - Parse `CustomCredential` (`TYPE_GOOGLE_ID_TOKEN_CREDENTIAL` / `TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL`) qua `GoogleIdTokenCredential.createFrom(credential.data)` và chuyển nút bấm chủ động sang `GetSignInWithGoogleOption`.
4. **BUG-REG-02 & BUG-REG-04B (CredentialLifecycle / TokenAuthenticator — ĐÃ FIX):**
   - `TokenAuthenticator` bỏ qua `POST /auth/refresh` khi store không có `refreshToken` hợp lệ và ném `RefreshErrorException(err)` để `ResultCall` bảo toàn `AppError` (như `429 RATE_LIMITED`) thay vì biến thành `AppError.Network`.
   - `CredentialCookieInterceptor` cho phép request Guest auto-stamp (`AutoStampedEpoch`, không gửi cookie auth, không nhận `Set-Cookie`) đi qua khi background `/users/me` retire epoch.
5. **BUG-REG-04A (T09 / C04 Guest History — BLOCKED tại thời điểm PR #36):**
   - Đánh dấu **BLOCKED**, chờ team Backend hoàn tất cải tiến B1/C04 trước khi triển khai lưu `guestToken` (mã hóa Android Keystore) và đổi header `x-guest-id` -> `x-guest-token`.

---

## 5. Backlog & Bug phát sinh sau PR #36 (Theo dõi cho PR #37)

### 5.1. BUG-REG-01C — Google Sign-In lúc được lúc không (GMS `28404` / mạng yếu) & race `ON_RESUME`

- **Triệu chứng:** Sau khi hiện được picker tài khoản Google, có lần chọn tài khoản xong picker biến mất im lìm, không báo lỗi và không chuyển màn; bấm lại lần sau lại vào được Home.
- **Bằng chứng logcat thực tế (Vsmart Live 4 `BGB00153427`, bản Debug):**
  - Lần 1 (`20:58:10.646` -> `20:58:41.462`): Play Services `[CompleteSignInOperation]` treo kết nối 31 giây rồi lỗi `csew: [28404] Failed to retrieve an ID token` (cùng log Cronet `net::ERR_CONNECTION_CLOSED`), khiến `androidx.credentials` ném `GetCredentialCancellationException (diag=activity is cancelled by the user.)` lúc `20:58:41.719`. [LoginScreen.kt](../../feature/auth/src/main/java/android/kma/myquizzapp/feature/auth/presentation/login/LoginScreen.kt) cũ nuốt im ngoại lệ này và không hiển thị loading trên nút Google.
  - Ngoài ra, khi picker Google đóng lại (`20:58:56.025`), `Lifecycle.Event.ON_RESUME` ở [AppNavGraph.kt](../../app/src/main/java/android/kma/myquizzapp/navigation/AppNavGraph.kt) vẫn bắn `currentUserViewModel.refresh()` (`GET /v1/users/me`) dù đang đứng ở `Route.Login` (`inAuthGraph=true`), trùng thời điểm `POST /v1/auth/google/one-tap` đang `epoch=4` gây abort thừa `load_unavailable`.
- **Trạng thái — ĐÃ FIX (Unit test PASS + Release A21s/Live 4 PASS, PR #37):**
  - [LoginUiState.kt](../../feature/auth/src/main/java/android/kma/myquizzapp/feature/auth/presentation/login/LoginUiState.kt), [LoginIntent.kt](../../feature/auth/src/main/java/android/kma/myquizzapp/feature/auth/presentation/login/LoginIntent.kt), [LoginViewModel.kt](../../feature/auth/src/main/java/android/kma/myquizzapp/feature/auth/presentation/login/LoginViewModel.kt), [LoginScreen.kt](../../feature/auth/src/main/java/android/kma/myquizzapp/feature/auth/presentation/login/LoginScreen.kt): thêm loading riêng trên nút Google (`isGoogleLoading`), gợi ý mạng chậm sau `GOOGLE_SIGN_IN_SLOW_HINT_MS` (6s), snackbar timeout/mạng yếu cho `GetCredentialCancellationException` (`googleCancellationMessage`), `statusBarsPadding()` cho `SnackbarHost`, và trạng thái `isAuthSucceeded` làm mờ màn hình (`alpha = 0.45f`) + disable toàn bộ điều khiển (`!uiState.isBusy`).
  - [AppNavGraph.kt](../../app/src/main/java/android/kma/myquizzapp/navigation/AppNavGraph.kt): thêm `shouldRefreshSessionOnResume(inAuthGraph)` bỏ qua refresh khi đang trong `AuthGraph`.
  - Xác thực thiết bị thật (A21s & Live 4): đã bắt log GMS/Play Services trên bản Release `07813dc` cho thấy mã lỗi `UNREGISTERED_ON_API_CONSOLE` do Project `808588686055` thiếu SHA-1 Release (`BC:42:...`); sau khi bổ sung SHA-1 Release lên Google Cloud Console, đăng nhập Google bản Release đã thành công.
  - Unit test mới trong [GoogleCredentialParsingTest.kt](../../feature/auth/src/test/java/android/kma/myquizzapp/feature/auth/presentation/login/GoogleCredentialParsingTest.kt), [LoginViewModelGoogleStateTest.kt](../../feature/auth/src/test/java/android/kma/myquizzapp/feature/auth/presentation/login/LoginViewModelGoogleStateTest.kt), [DeepLinkManifestRegressionTest.kt](../../app/src/test/java/android/kma/myquizzapp/navigation/DeepLinkManifestRegressionTest.kt) chạy cùng toàn bộ suite đạt **771/771** unit test PASS (`0` failed, `0` errors, `0` skipped).

### 5.2. BUG-REG-04A (T09 / C04) — Triển khai `x-guest-token` phía Android (ĐÃ FIX, PR #37)

- **Bối cảnh cập nhật (Backend `a06cc1c`, PR #25):** Backend đã hoàn tất cơ chế `guestToken` (32-byte random base64url, lưu SHA-256 hash trong bảng `guest_sessions`, TTL `JWT_REFRESH_EXPIRES_IN`).
- **Hợp đồng Backend & thay đổi phía Android:**
  - `core/datastore`: Thêm [GuestTokenCipher.kt](../../core/datastore/src/main/java/android/kma/myquizzapp/core/datastore/GuestTokenCipher.kt), [GuestTokenSecurityModule.kt](../../core/datastore/src/main/java/android/kma/myquizzapp/core/datastore/GuestTokenSecurityModule.kt) và cập nhật [GuestIdentityStore.kt](../../core/datastore/src/main/java/android/kma/myquizzapp/core/datastore/GuestIdentityStore.kt) mã hóa `guestToken` bằng Android Keystore AES-256-GCM (prefix `enc:v1:...`), fail-closed `getGuestTokenOrNull()`, `saveGuestSession(...)`, `clearGuestSession()`.
  - `core/common` & `core/network`: Cập nhật [JoinRoomResult.kt](../../core/common/src/main/java/android/kma/myquizzapp/core/common/model/JoinRoomResult.kt), [GameSessionRepository.kt](../../core/common/src/main/java/android/kma/myquizzapp/core/common/repository/GameSessionRepository.kt), [GameDtos.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/dto/GameDtos.kt), [GameApiService.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/api/GameApiService.kt), [GameSessionRepositoryImpl.kt](../../core/network/src/main/java/android/kma/myquizzapp/core/network/repository/GameSessionRepositoryImpl.kt) đổi header `x-guest-id` → `x-guest-token` cho `/join`, `/history`, `/summary`, `/my-answers` và bổ sung `/v1/games/guest-session/rotate` + `/v1/games/guest-session/revoke`.
  - `feature/lobby`, `app`, `feature/leaderboard`: Cập nhật [JoinGameUseCase.kt](../../feature/lobby/src/main/java/android/kma/myquizzapp/feature/lobby/domain/usecase/JoinGameUseCase.kt) (gửi `x-guest-token`, tự xóa và retry 1 lần khi `GAME_AUTH_REQUIRED`/`GAME_FORBIDDEN`, lưu token mới) cùng [LoadGameHistoryUseCase.kt](../../app/src/main/java/android/kma/myquizzapp/domain/activity/LoadGameHistoryUseCase.kt), [LoadGameHistorySummaryUseCase.kt](../../feature/leaderboard/src/main/java/android/kma/myquizzapp/feature/leaderboard/domain/LoadGameHistorySummaryUseCase.kt), [LoadGameHistoryAnswersUseCase.kt](../../feature/leaderboard/src/main/java/android/kma/myquizzapp/feature/leaderboard/domain/LoadGameHistoryAnswersUseCase.kt).
  - Unit test: [GuestIdentityStoreEncryptionTest.kt](../../core/datastore/src/test/java/android/kma/myquizzapp/core/datastore/GuestIdentityStoreEncryptionTest.kt), [JoinGameUseCaseGuestTokenTest.kt](../../app/src/test/java/android/kma/myquizzapp/JoinGameUseCaseGuestTokenTest.kt), [GameHistoryApiTest.kt](../../core/network/src/test/java/android/kma/myquizzapp/core/network/GameHistoryApiTest.kt), [GameHistoryIdentityTest.kt](../../feature/leaderboard/src/test/java/android/kma/myquizzapp/feature/leaderboard/domain/GameHistoryIdentityTest.kt), [AuthAndHomeRaceRegressionTest.kt](../../core/network/src/test/java/android/kma/myquizzapp/core/network/cookie/AuthAndHomeRaceRegressionTest.kt) PASS trong **771/771** unit test.

### 5.3. BUG-REG-06 — Đổi mật khẩu báo giữ phiên nhưng thoát ra Hồ sơ thành chưa đăng nhập (ĐÃ FIX, PR #37)

- **Triệu chứng:** Ở màn Bảo mật tài khoản, đổi mật khẩu thành công app báo `"Đã đổi mật khẩu. Phiên hiện tại vẫn được giữ."`, nhưng quay lại màn Hồ sơ thì UI chuyển sang trạng thái chưa đăng nhập (Guest).
- **Nguyên nhân gốc rễ (Độ tin cậy 100% — lệch contract Android vs Backend):**
  - **Backend** ([user.repository.ts](../../server/myquizz/backend/src/modules/user/user.repository.ts#L6-L19), [user.service.ts](../../server/myquizz/backend/src/modules/user/user.service.ts#L110-L111)): trong transaction đổi mật khẩu, server tăng `session_version = session_version + 1` và xóa toàn bộ bản ghi trong `refresh_sessions` (`DELETE FROM refresh_sessions WHERE user_id = $1`), đồng thời ngắt socket của user và không cấp cookie mới -> mọi cookie hiện tại đều bị vô hiệu hóa ngay lập tức.
  - **Android** ([ChangePasswordUseCase.kt](../../app/src/main/java/android/kma/myquizzapp/domain/security/ChangePasswordUseCase.kt), [AccountSecurityViewModel.kt](../../app/src/main/java/android/kma/myquizzapp/presentation/profile/AccountSecurityViewModel.kt)): trước đó giả định sai rằng `Server does NOT revoke sessions`, giữ nguyên cookie cũ và báo phiên vẫn được giữ. Khi ra màn Hồ sơ, request tiếp theo gửi cookie cũ bị `401` cả access lẫn refresh nên `TokenAuthenticator` đẩy phiên về `SessionState.Guest`.
- **Trạng thái — ĐÃ FIX (Unit test PASS, PR #37):** Sau khi `changePassword` trả `Result.Success`, [ChangePasswordUseCase.kt](../../app/src/main/java/android/kma/myquizzapp/domain/security/ChangePasswordUseCase.kt) gọi `finishLocal(token, completed = true)` dọn phiên local ngay, và [AccountSecurityViewModel.kt](../../app/src/main/java/android/kma/myquizzapp/presentation/profile/AccountSecurityViewModel.kt) phát `SecurityMutationResult.SessionEnded("Đã đổi mật khẩu. Vui lòng đăng nhập lại bằng mật khẩu mới.")` (kèm hỗ trợ `retryCleanup()`). Đã kiểm chứng qua [AccountSecurityUseCasesTest.kt](../../app/src/test/java/android/kma/myquizzapp/AccountSecurityUseCasesTest.kt) và [AccountSecurityViewModelTest.kt](../../app/src/test/java/android/kma/myquizzapp/AccountSecurityViewModelTest.kt) (**771/771** unit test PASS).
