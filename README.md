<div align="center">

# MyQuizzApp — Android Client

**Ứng dụng Android native cho hệ thống thi và chơi quiz thời gian thực [MyQuizz](https://github.com/Ntd1411/myquizz)**

Xây dựng bằng **Kotlin + Jetpack Compose + Clean Architecture 14 module**, hỗ trợ chơi realtime qua Socket.IO, chơi thử ngoại tuyến trên thiết bị, quản lý bộ câu hỏi và tối ưu hiệu năng — bảo mật chuẩn Release R8.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.06.01-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android API](https://img.shields.io/badge/Android-API%2026%E2%80%9336-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Modules](https://img.shields.io/badge/Clean%20Architecture-14%20Modules-0EA5E9)](#cây-thư-mục-14-module)
[![Unit Tests](https://img.shields.io/badge/Unit%20Tests-771%2F771%20PASS-16A34A)](#cài-đặt-build--kiểm-thử)
[![Release APK](https://img.shields.io/badge/Release%20R8-4.25%20MB-F59E0B)](https://github.com/An-K4/MyQuizApp/releases/tag/latest)

[Tải APK Release (`latest`)](https://github.com/An-K4/MyQuizApp/releases/tag/latest) • [Hệ thống Tài liệu (`docs/`)](docs/README.md) • [Báo cáo Hiệu năng](docs/optimization-report/04_baseline_before.md) • [Roadmap Tối ưu & Bảo mật](docs/roadmap/04_security_performance_plan.md)

</div>

---

## Ảnh minh họa (Demo 4 Tab)

<table>
  <tr>
    <td align="center" width="25%">
      <img src="https://github.com/user-attachments/assets/acd6abf0-8506-4d1b-aa68-720b6f30c3d5" width="200" alt="Tab Trang chủ" />
      <br /><sub><b>Trang chủ</b><br />Nhập mã 6 ký tự vào phòng & feed quiz nổi bật</sub>
    </td>
    <td align="center" width="25%">
      <img src="https://github.com/user-attachments/assets/e90dfc6a-8b51-4d68-9f09-437fb54ba9b1" width="200" alt="Tab Thư viện" />
      <br /><sub><b>Thư viện</b><br />Tìm kiếm debounce, lọc & quản lý quiz cá nhân</sub>
    </td>
    <td align="center" width="25%">
      <img src="https://github.com/user-attachments/assets/1c883bc5-1216-4a5b-b989-daa609151071" width="200" alt="Tab Hoạt động" />
      <br /><sub><b>Hoạt động</b><br />Lịch sử trận đã chơi / đã tổ chức Host</sub>
    </td>
    <td align="center" width="25%">
      <img src="https://github.com/user-attachments/assets/854e8eef-5054-4e42-a8cf-1a649ede4f8c" width="200" alt="Tab Hồ sơ" />
      <br /><sub><b>Hồ sơ</b><br />Thông tin tài khoản, đổi mật khẩu & bảo mật</sub>
    </td>
  </tr>
</table>

---

## Mục lục

1. [Tính năng chính](#tính-năng-chính)
2. [Điểm nổi bật về Hiệu năng & Bảo mật](#điểm-nổi-bật-về-hiệu-năng--bảo-mật)
3. [Công nghệ & Kiến trúc](#công-nghệ--kiến-trúc)
4. [Cây thư mục 14 Module](#cây-thư-mục-14-module)
5. [Cài đặt, Build & Kiểm thử](#cài-đặt-build--kiểm-thử)
6. [Phạm vi & Tài liệu tham khảo](#phạm-vi--tài-liệu-tham-khảo)

---

## Tính năng chính

- **Xác thực & Quản lý phiên linh hoạt:**
  - Đăng nhập Email/mật khẩu, Đăng ký tài khoản, Google Sign-In qua **Credential Manager** (`GetSignInWithGoogleOption`), và **Chế độ Khách (Guest)**.
  - Quên mật khẩu 3 bước (Email OTP / Reset ticket) hỗ trợ mở thẳng từ liên kết email; Đổi mật khẩu và Vô hiệu hóa tài khoản đồng bộ thu hồi phiên (`session_version`).
- **Trang chủ, Khám phá & Thư viện:**
  - Feed quiz trang chủ, nhập mã 6 ký tự vào phòng nhanh, lọc/sắp xếp/tìm kiếm phân trang (**Paging 3**), màn Khám phá dạng lưới 2 cột.
  - Quản lý **Thư viện** cá nhân: tạo, sửa, xóa quiz kèm tải ảnh bìa và ảnh câu hỏi qua Photo Picker + presigned URL.
- **Soạn thảo & Chơi thử trên thiết bị:**
  - Hỗ trợ **4 loại câu hỏi**: chọn một đáp án, chọn nhiều đáp án, trả lời ngắn và trả lời dài; cấu hình công khai/riêng tư, thời gian 5–600s, gợi ý và giải thích.
  - Chế độ **Chơi thử (Preview)** trực tiếp trên thiết bị không cần tạo phòng, ước tính điểm và xem phản hồi từng câu.
- **Đấu trường Realtime (Host & Player):**
  - Hỗ trợ **5 chế độ chơi**: `Classic`, `Solo`, `Survival`, `Marathon`, `Practice`.
  - Host cấu hình phòng linh hoạt (chọn chế độ, tốc độ chuyển câu, `showLeaderboard = never/after_question/end_only`, cho phép khách), tạm dừng/tiếp tục/chuyển câu/kết thúc trận.
  - Player tham gia bằng mã phòng hoặc Deep Link, đồng bộ đồng hồ theo server và tự khôi phục trạng thái qua snapshot khi rớt mạng (`ConnectivityManager` + Socket.IO).
- **Hoạt động, Kết quả & Trải nghiệm di động:**
  - Lịch sử trận đấu **Đã chơi / Đã tổ chức**, thống kê từng câu cho Host, xem lại đáp án cá nhân (kể cả Guest qua phiên bảo mật).
  - **Android App Links** (`https://myquizz.dpdns.org`) mở thẳng vào đúng màn hình đích (`/reset-password/link`, `/join`, `/discover`, `/quizzes/...`, `/history/...`, `/library`) và hỗ trợ giao diện **Material 3 Light / Dark**.

---

## Điểm nổi bật về Hiệu năng & Bảo mật

Các chỉ số dưới đây được đo kiểm thực tế trên **Vsmart Live 4 (Android 11)** với APK Release R8 ký thật (`ad0847f`, 16/12/2026) và đối chiếu trace before/after trong [`docs/optimization-report/04_baseline_before.md`](docs/optimization-report/04_baseline_before.md):

### Hiệu năng (Performance)

| Hạng mục | Kết quả đo thực tế | Giải pháp kỹ thuật |
|---|---|---|
| **Dung lượng APK (R8)** | `26,57 MB` → **`4,25 MB`** (**-84,0%**) | Bật R8 full mode (`isMinifyEnabled` + `isShrinkResources`), rule giữ generic `Result<T>` trong [`proguard-rules.pro`](app/proguard-rules.pro) |
| **Độ mượt cuộn Compose (T20)** | `atrace`: `Compose:deactivate` **-57%**, `onForgotten` **-59%**, gián đoạn >30ms `11 → 2`<br/>Release `45,6s`: jank **`0,42%`** (`8/1913 frames`), `p50/p95 = 5/10 ms`, `Missed Vsync = 0` | Thay `BoxWithConstraints` (`SubcomposeLayout`) sang `Box` + `Modifier.layout` trong `RemoteImage`; gắn `contentType` + `remember` cho `LazyColumn`/`LazyRow` |
| **Khởi động & ART Profile (T19)** | Cold `verify` p50 `312 ms` → `speed-profile` p50 **`244 ms`** (**-21,8%**, `6e33d77` là `-25,5%`); Warm p50 **`87 ms`** | Đóng gói `baseline.prof` (`5,4 KB`) + `androidx.profileinstaller` cho tối ưu AOT |
| **Bộ nhớ đệm ảnh Coil (T18)** | `N=5` không sạc: Run 1 `2084,8 KB` → Runs 2–5 warm cache **`21,5–26,3 KB`** (p50 `24,8 KB`, `PSS p50 = 95,9 MB`) | Singleton `AppImageLoader` (RAM `20%` heap, Disk `50 MiB`, `respectCacheHeaders = false`, OkHttp riêng không cookie) |
| **Giảm tải REST (T26)** | Tìm kiếm nhanh 7 ký tự: **`7 → 1` request** | Debounce `300 ms` + `distinctUntilChanged` ở luồng tìm kiếm Thư viện |
| **Bộ nhớ & Năng lượng (T21 / T27)** | Xoay màn 4 lần + bg/fg: **`Activities: 1`**, `ViewRootImpl: 1`, `TOTAL PSS = 119,7 MB` (`0` leak)<br/>Pin Wi-Fi 15p (`ad0847f`): `37% → 37%`, `-80,5 mAh`, `23,9 → 23,0°C` | Dọn listener `GameSocketClient` khi đổi phòng/vòng đời Activity và tái sử dụng đúng state Compose |

### Bảo mật (Security)

| Cơ chế | Chi tiết triển khai trên Android Client |
|---|---|
| **Mã hóa Cookie & Token nghỉ (T07 / T09)** | Cookie trong Room (`CookieCipher`) và `guestToken` trong DataStore (`GuestTokenCipher`) mã hóa **AES-256-GCM** qua **Android Keystore** (`enc:v1:...`), fail-closed khi dữ liệu bị sửa hoặc hỏng |
| **Xác thực Guest `x-guest-token` (T09 / C04)** | Thay thế UUID trần bằng bearer token ngẫu nhiên phía server qua header `x-guest-token`; hỗ trợ `/guest-session/rotate`, `/revoke` và tự làm mới phiên khi `401 GAME_AUTH_REQUIRED` / `403 GAME_FORBIDDEN` |
| **Chống race phiên & Epoch Guard (T06)** | `CredentialEpoch` + `TokenAuthenticator` (không bắn refresh khi Guest thiếu `refreshToken`, bảo toàn lỗi HTTP 429); đồng bộ `ChangePasswordUseCase` dọn phiên local khi backend tăng `session_version` |
| **Bảo vệ vận chuyển & Build Release (T02 / T08 / T10 / T22)** | `usesCleartextTraffic="false"`, `HttpsOnlyInterceptor`, `allowBackup="false"` loại trừ DB/DataStore; R8 cắt log `Timber.v/d/i` (`0/0` log nhạy cảm trên `logcat`), OS chặn `run-as` |
| **App Links & Chặn Upload ảnh giả (T12 / T14 / T15)** | Kiểm chứng `/.well-known/assetlinks.json` đạt `Status: always : 20000004a`; allowlist `content://` và kiểm tra **12-byte magic bytes** (JPEG/PNG/WebP) + nén `≤ 2 MiB` trước khi gọi presign/PUT |
| **Bảo vệ bảng xếp hạng 2 lớp (T16 / BUG-16)** | Kết hợp server trả `leaderboard: []` ở `/summary` & `403` ở `/results` với `FinalResultViewModel` ẩn UI khi `showLeaderboard = never` |

---

## Công nghệ & Kiến trúc

### Tech Stack

| Thành phần | Công nghệ / Phiên bản |
|---|---|
| **Ngôn ngữ & SDK** | Kotlin `2.0.21`, Java `17`, `minSdk 26` (Android 8.0), `targetSdk / compileSdk 36`, AGP `8.13.2`, Gradle `8.13` |
| **UI & Điều hướng** | Jetpack Compose (`BOM 2025.06.01`), Material 3, Navigation Compose `2.9.3` (type-safe routes), Coil `2.7.0` |
| **Kiến trúc & DI** | Clean Architecture + MVI (`ViewModel` + `StateFlow`/`Channel` + `UseCase`), Hilt `2.51.1` + KSP `2.0.21-1.0.28` |
| **Mạng & Realtime** | Retrofit `2.11.0`, OkHttp `4.12.0`, `kotlinx.serialization 1.7.3`, `socket.io-client 2.1.1`, Paging 3 `3.3.6` |
| **Lưu trữ & Bảo mật** | Room `2.6.1`, Preferences DataStore `1.1.2`, Android Keystore (`AES/GCM/NoPadding`), Credential Manager `1.5.0` (`googleid 1.1.1`) |
| **Kiểm thử & Logging** | JUnit 4, MockK `1.13.13`, Coroutines Test `1.9.0`, Turbine `1.2.0`, OkHttp MockWebServer, Timber `5.0.1` |

### Kiến trúc phân tầng (Clean Architecture + MVI)

```mermaid
flowchart LR
    UI["Compose Screen<br/>(Stateless UI)"] -->|"Intent"| VM["ViewModel<br/>(MVI StateFlow / Effect)"]
    VM -->|"Invoke"| UC["UseCase<br/>(Domain Logic)"]
    UC -->|"Interface"| REPO["Repository<br/>(Data Implementation)"]
    REPO --> NET["core:network<br/>(Retrofit / OkHttp / Socket.IO)"]
    REPO --> DB["core:database<br/>(Room + AES-GCM Cookie)"]
    REPO --> DS["core:datastore<br/>(DataStore + AES-GCM GuestToken)"]
```

---

## Cây thư mục 14 Module

```text
MyQuizApp/
├── app/                              # Application shell, Navigation graph, Splash, Activity/Profile/Security
├── core/
│   ├── common/                       # Domain models, Result<T>, AppError, Validators, Repository contracts
│   ├── database/                     # Room DB v3, DAOs, Migration 2->3, CookieCipher (Keystore AES-GCM)
│   ├── datastore/                    # Preferences DataStore, Theme settings, GuestTokenCipher (Keystore AES-GCM)
│   ├── network/                      # Retrofit APIs, PublicApiRetrofit, CredentialEpoch, TokenAuthenticator, GameSocketClient
│   └── ui/                           # Theme Material 3, AppImageLoader (Coil), RemoteImage, shared UI components
├── feature/
│   ├── auth/                         # Login (Email + Google Credential Manager), Register, Forgot/Reset Password
│   ├── home/                         # Trang chủ, Tìm kiếm debounce, Khám phá 2 cột (Paging 3)
│   ├── quiz-manage/                  # Thư viện quiz, Tạo/Sửa quiz 4 loại câu hỏi, ImageCompressor & Upload
│   ├── quiz-preview/                 # Chi tiết quiz & Chơi thử (Preview) trên thiết bị
│   ├── lobby/                        # Nhập mã, HostLobby & PlayerLobby đồng bộ realtime
│   ├── game-host/                    # Host điều khiển trận (Pause/Resume/Next/End) & live dashboard
│   ├── game-player/                  # Player gameplay 5 chế độ, timer đồng bộ server, reconnect snapshot
│   └── leaderboard/                  # Bảng xếp hạng, Kết quả cuối trận, Thống kê & Xem lại đáp án
├── build-logic/                      # Gradle convention plugins dùng chung cho 14 module
├── .github/workflows/                # Android CI (lint/test/assemble) & signed Release workflow (`latest`)
└── docs/                             # Kiến trúc, Audit Backend, Roadmap, Tri thức Lô 1–5 & Báo cáo đo lường
```

---

## Cài đặt, Build & Kiểm thử

### 1. Cài nhanh trên thiết bị Android (API 26+)
Tải trực tiếp tệp APK Release đã ký và thu gọn mã qua R8 tại [GitHub Releases (`latest`)](https://github.com/An-K4/MyQuizApp/releases/tag/latest).

### 2. Build từ mã nguồn
```bash
# Kiểm tra và chạy toàn bộ 771 unit test JVM
./gradlew testDebugUnitTest --continue

# Build bản Debug
./gradlew :app:assembleDebug

# Build bản Release R8 (dùng debug keystore cho smoke test cục bộ)
./gradlew :app:assembleRelease -PdemoReleaseSigning=true
```

> Trên Windows PowerShell, thay `./gradlew` bằng `.\gradlew.bat`. Để ký bản Release chuẩn qua `app/build.gradle.kts`, thiết lập 4 biến môi trường `MYQUIZZ_STORE_FILE`, `MYQUIZZ_STORE_PASSWORD`, `MYQUIZZ_KEY_ALIAS`, `MYQUIZZ_KEY_PASSWORD` (GitHub Actions sử dụng `MYQUIZZ_STORE_BASE64` và các secret tương ứng trong [`.github/workflows/release.yml`](.github/workflows/release.yml)).

### 3. Kết quả kiểm thử tự động mới nhất
- `.\gradlew.bat testDebugUnitTest --continue`: **771/771** unit tests **PASS** (`0` failed, `0` errors, `0` skipped).
- `.\gradlew.bat :app:compileReleaseKotlin` & `:app:assembleRelease`: **BUILD SUCCESSFUL** (`4.25 MB`).

---

## Phạm vi & Tài liệu tham khảo

- **Các hạng mục chủ động hoãn / giới hạn hạ tầng:** `T11` Certificate Pinning (chưa có SPKI backup pin & chính sách xoay vòng từ Backend), `T16` Play Integrity server attestation (Backend chưa triển khai), `T19` tự sinh custom Macrobenchmark Baseline Profile (yêu cầu máy root hoặc Android 13+ API 33+), `T17` đo riêng bảng độ trễ ACK (`ms`), và các màn quản trị / nhập file hàng loạt trên bản Web.
- **Kho tài liệu kỹ thuật:** Xem [`docs/AGENTS.md`](docs/AGENTS.md) và [`docs/README.md`](docs/README.md) để tra cứu thiết kế 14 module, 5 lô tri thức (`kn_24`–`kn_28`), đối chiếu 17 bug Backend, kịch bản demo và báo cáo rà soát hồi quy PR #36–#37.
