# Kịch bản Trình diễn Trực quan — Báo cáo Cân bằng Hiệu năng & Bảo mật MyQuizApp

> Hướng dẫn thực hành cho buổi trình diễn thứ Sáu: **0 dòng lệnh terminal lúc trình diễn** (chỉ dùng điện thoại thật `Vsmart Live 4` + công cụ giao diện Android Studio), tập trung vào các hạng mục **có bằng chứng đo đạc & đối lập trực quan giữa Bản chưa tối ưu (`83dfb7a`) và Bản đã tối ưu (`f37fb4f`)**. Không trình chiếu mã phiên (token), cookie, mật khẩu hoặc thông tin cá nhân.

---

## 1. Danh sách chuẩn bị trước buổi trình diễn (làm sẵn từng bước)

### Bước A — Chuẩn bị trên điện thoại `Live 4`
- [ ] **Đăng nhập sẵn tài khoản thử nghiệm** trong MyQuizApp, đảm bảo màn Trang chủ tải đủ danh sách quiz và tab **Thư viện** có vài quiz để gõ tìm kiếm.
- [ ] **Kiểm tra 3 tệp ảnh mẫu đã đưa sẵn vào `/sdcard/Download/` (Tình huống T14/T15 — 0 dòng lệnh lúc trình diễn):**
  1. `demo_payload.js` (tệp mã JavaScript giả lập, vô hại): dùng **Google Files** đổi đuôi thành **`demo_payload.jpg`** → trình chọn ảnh vẫn hiện, chọn vào ứng dụng sẽ bị **chặn ngay ở bước kiểm tra mã nhận diện tệp (0 yêu cầu mạng)**.
  2. `demo_oversize_fake_3mb.jpg` (3,2 MiB, giả phần đầu ảnh JPEG + dữ liệu rác): ứng dụng **chặn ngay (0 yêu cầu mạng)**.
  3. `demo_oversize_real_3mb.jpg` (~10 MB, ảnh chụp JPEG thật): dùng để chứng minh tính **cân bằng hiệu năng – bảo mật** — ứng dụng không chặn ảnh thật dung lượng lớn mà tự thu nhỏ & nén về **≤ 2 MiB** an toàn, không tràn bộ nhớ.
  4. Mở thử **Hồ sơ → Đổi ảnh đại diện** xác nhận bản đã tối ưu báo lỗi ngay khi chọn `demo_payload.jpg` và `demo_oversize_fake_3mb.jpg` (Network Inspector = 0 yêu cầu mạng).
- [ ] **Bật biểu đồ khung hình trực tiếp trên màn hình (Tình huống T20):**
  - Vào **Cài đặt → Tùy chọn nhà phát triển → Profile HWUI rendering → On screen as bars** (sau buổi trình diễn vào lại mục này chọn **Off** để tắt).
  - Xác nhận vạch ngang **màu xanh lá (16,67 ms)** và các cột màu hiện ở đáy màn hình khi cuộn Trang chủ.

### Bước B — Chuẩn bị trên máy tính & Android Studio
- [ ] Cắm `Live 4` qua cáp USB, kiểm tra điện thoại đã hiện trên thanh chọn thiết bị của Android Studio.
- [ ] Kiểm tra 2 tệp APK đã đóng gói sẵn trong `tools/output/demo-apks/` (`before-debug.apk` — bản chưa tối ưu & `after-debug.apk` — bản đã tối ưu), cài sẵn bản đã tối ưu lên máy trước khi trình bày.
- [ ] Mở sẵn các cửa sổ giao diện trong Android Studio:
  - **App Inspection → Database Inspector** (mở sẵn bảng `cookie_store` trong `myquizz.db` cho Tình huống **T07** — thấy ngay cột `value` là bản mã `enc:v1:...` và `encrypted = 1`).
  - **App Inspection → Network Inspector** (chú ý không mở thẻ Headers/Cookies chứa `Set-Cookie`/`Authorization`).
  - **Profiler → Memory**.
  - 2 tệp XML để chiếu song song Tình huống T10: `app/src/main/res/xml/network_security_config.xml` và `app/src/debug/res/xml/network_security_config.xml` (cùng `backup_rules.xml` & `data_extraction_rules.xml` cho **T08**).
  - Mở sẵn tệp kiểm thử `TransportSecurityPolicyTest.kt` (chỉ cần **bấm nút Play xanh ▶** trên giao diện Android Studio nếu muốn chạy kiểm thử chặn HTTP trong 3 giây, không cần gõ dòng lệnh).
  - Tệp [04_baseline_before.md](04_baseline_before.md) (mở sẵn bảng đối chiếu T20).

---

## 2. Bộ APK Chưa tối ưu / Đã tối ưu đã đóng gói sẵn để đối chiếu

Trên máy cục bộ đã đóng gói sẵn 3 tệp APK trong `tools/output/demo-apks/` (thư mục bị Git bỏ qua, không đi kèm kho mã nguồn):
- **Bản chưa tối ưu (`83dfb7a` — trước T20, T18, T21, T26, T10, T13–T15, T07–T08):** `tools/output/demo-apks/before-debug.apk` (26,157,116 B, SHA-256 `C050613190BE4E0BFD1CB3EB50A330244A26599A1FD35830A2B1900F872B58C6`).
- **Bản đã tối ưu (`main` `f37fb4f`):**
  - `tools/output/demo-apks/after-debug.apk` (26,57 MB / 27,859,810 B, SHA-256 `EE5E5F393C688496AF539E06D6100D9D2D4205DEC5D46DF31E78C4B191FC73DA`) — dùng để so sánh công bằng `debug` với `before-debug.apk` cho 7 tiêu chí runtime.
  - `tools/output/demo-apks/after-release-r8.apk` (4,25 MB / 4,458,835 B, SHA-256 `E8898C9A2F6BD262E01ED8CDAED287D3FC3C691408FD117C27A26E83261F4B34`, đã smoke test PASS trên `Live 4` tại `6e33d77`) — dùng riêng cho tiêu chí chốt **T22 (Build → Analyze APK)** đối chiếu với `after-debug.apk` trên cùng mã nguồn.

**Lệnh chuyển đổi giữa 2 bản (lưu ý nâng/hạ phiên bản Room DB `v2 ↔ v3`):**
```powershell
# Chiều ngược (từ bản ĐÃ tối ưu v3 quay về bản CHƯA tối ưu v2):
# Bắt buộc xóa dữ liệu app trước vì bản cũ chỉ đọc được Room DB v2, sau đó đăng nhập lại.
adb shell pm clear android.kma.myquizzapp
adb install -r -d "tools\output\demo-apks\before-debug.apk"

# Chiều xuôi (từ bản CHƯA tối ưu v2 nâng lên bản ĐÃ tối ưu v3 — khuyên dùng lúc trình diễn):
# Giữ nguyên tài khoản đăng nhập và tự động chạy MIGRATION_2_3 mã hóa cookie cũ sang enc:v1:...
adb install -r "tools\output\demo-apks\after-debug.apk"
```

---

## 3. Bảng tổng quan các hạng mục trình diễn (Chưa tối ưu `83dfb7a` vs Đã tối ưu `f37fb4f`)

| Nhóm | Hạng mục trình diễn | Bản chưa tối ưu (`before-debug.apk`) | Bản đã tối ưu (`after-debug.apk`) | Công cụ trực quan (0 dòng lệnh) |
|---|---|---|---|---|
| **Tối ưu 1** | **Độ mượt cuộn Trang chủ (T20)** | Còn `BoxWithConstraints` (dựng lồng) + thiếu `contentType`. Cột HWUI hay vọt quá vạch xanh 16,67 ms; khung hình trễ `gfxinfo` trung vị **8,98%**; `atrace` **36** lượt dựng lại / **11** gián đoạn >30 ms. | Đổi sang `Box` + `Modifier.layout` + thêm `contentType`/`remember`. Cột HWUI nằm gọn dưới vạch xanh 16,67 ms; khung hình trễ trung vị **0,37%** (kèm lưu ý môi trường); `atrace` **20** lượt dựng lại / **2** gián đoạn >30 ms. | **Profile HWUI Rendering (On screen as bars)** ngay trên điện thoại + bảng `gfxinfo`/`atrace`. |
| **Tối ưu 2** | **Giảm yêu cầu mạng & Lưu đệm ảnh an toàn (T26 + T18)** | Ô tìm kiếm **tab Thư viện** gửi 1 yêu cầu `GET /quizzes/my` cho **mỗi ký tự** (gõ `"Toán học"` → 7–8 yêu cầu). Coil dùng mặc định, không tách kết nối ảnh không cookie. | Trì hoãn **300 ms** ở tab Thư viện (gõ `"Toán học"` → **đúng 1 yêu cầu**, xóa trắng/đổi bộ lọc vẫn 0 ms). `AppImageLoader` giới hạn 20% RAM / 50 MiB đĩa, tách kết nối ảnh không cookie, bỏ phụ thuộc header cache S3. | **App Inspection → Network Inspector**. |
| **Tối ưu 3** | **RAM & Chống rò bộ nhớ vòng đời (T21)** | `GameSocketClient` chưa tự `off()`/`disconnect()` socket cũ khi kết nối chồng lấn. | Xoay màn hình 4 lần + ẩn/hiện ứng dụng: sau dọn rác bộ nhớ về `Activities: 1`, `ViewRootImpl: 1`, `PSS: 166 MB`. `GameSocketClient` tự dọn socket cũ. | **Profiler → Memory** (bấm nút thùng rác Force GC). |
| **Bảo mật 1** | **Mã hóa Cookie phiên bằng Keystore & Chặn sao lưu (T07 + T08)** | Lưu thẳng cookie dạng chữ thường (`plaintext`) trong bảng `cookie_store` của SQLite; `allowBackup="true"` sao lưu cả DB lên đám mây. | Chỉ mã hóa đúng cột `value` bằng **Android Keystore `AES-256-GCM`** (`enc:v1:...`, gắn AAD theo phạm vi, `encrypted = 1`) + bộ nhớ đệm RAM (tăng chỉ **~1 KB APK**, 0 lần giải mã lặp); khóa `allowBackup="false"` & loại trừ `myquizz.db`/`datastore/` khỏi sao lưu. | **App Inspection → Database Inspector** (mở bảng `cookie_store`). |
| **Bảo mật 2** | **Chặn tệp giả (`.js` đổi `.jpg`) & ảnh rác vượt 2 MiB (T14 & T15)** | Không kiểm tra mã nhận diện tệp đầu vào/đầu ra trước khi gửi lên máy chủ; `ImageCompressor` có thể trả >2 MiB ở mức nén thấp nhất. | Chọn `demo_payload.jpg` hoặc `demo_oversize_fake_3mb.jpg` → chặn ngay tại máy khách (**0 yêu cầu mạng**); chọn ảnh chụp thật 10 MB `demo_oversize_real_3mb.jpg` → tự nén gọn ≤ 2 MiB và tải lên mượt. | **Google Files** + **Network Inspector**. |
| **Bảo mật 3** | **Ép HTTPS/WSS & tách chứng chỉ phát triển/phát hành (T10)** | Chưa có `network_security_config.xml`, chưa cấm HTTP, chưa có `HttpsOnlyInterceptor`. | Phòng thủ 2 lớp: `network_security_config.xml` (`main/` chỉ tin chứng chỉ hệ thống + cấm HTTP; `debug/` mới mở chứng chỉ tự cài) + `HttpsOnlyInterceptor` chặn HTTP (`requestCount == 0`). | **Sơ đồ tấn công MITM/HTTP** + 2 tệp XML + **bấm nút Play xanh ▶** `TransportSecurityPolicyTest` trên Android Studio. |
| **Bảo mật 4** | **Chặn dữ liệu đầu vào rác sớm tại máy khách (T03)** | *(Đã gộp trước `83dfb7a`, trình diễn trực tiếp trên bản đã tối ưu.)* | Nhập `' OR '1'='1` hoặc chuỗi >200 ký tự ở biểu mẫu → giao diện báo lỗi ngay, **Network Inspector = 0 yêu cầu mạng** (giảm spam băng thông; máy chủ vẫn là chốt cuối). | Nhập trực tiếp trên giao diện + **Network Inspector**. |
| **Chốt (Cả 2)** | **Thu gọn & làm rối mã nguồn Release bằng R8 (T22)** | `after-debug.apk` (**26,57 MB**, chưa R8, lộ rõ tên lớp/hàm và lệnh log debug trong `classes.dex`). | `after-release-r8.apk` (**4,25 MB, giảm 84,0%**): bật `isMinifyEnabled` + `isShrinkResources`, làm rối `classes.dex`, ẩn `SourceFile`, cắt sạch `Timber.d/v/i` & `Log.d/v/i`. | **Build → Analyze APK** trong Android Studio (0 dòng lệnh). |

---

## 4. Kịch bản trình diễn trực quan (7–8 phút, 0 dòng lệnh)

| Thời lượng | Màn trình diễn | Thao tác trực tiếp | Điểm nhấn cân bằng Hiệu năng ↔ Bảo mật |
|---|---|---|---|
| **1,5 phút** | **1. Độ mượt cuộn Trang chủ (T20)** | Cuộn Trang chủ lên/xuống với **On screen as bars** đang bật + chiếu bảng số trong [04_baseline_before.md](04_baseline_before.md). | Cột vẽ khung hình nằm gọn dưới **vạch xanh 16,67 ms (60 Hz)**; tạo dư địa CPU/UI để ứng dụng gánh các lớp bảo mật mà không giật lag. |
| **1,5 phút** | **2. Giảm yêu cầu mạng & Lưu đệm ảnh tách phiên (T26 + T18)** | Mở **Network Inspector** → vào **tab Thư viện** → gõ nhanh `"Toán học"`. | Bản chưa tối ưu gửi 7–8 yêu cầu; bản đã tối ưu gửi **đúng 1 yêu cầu (-85,7%)** mà xóa trắng/đổi bộ lọc vẫn 0 ms. Nêu đánh đổi **T18**: tách `OkHttpClient` ảnh không cookie chống rò phiên sang S3, bù lại chi phí kết nối bằng cache đĩa 50 MiB + `respectCacheHeaders(false)`. |
| **1 phút** | **3. Quản lý RAM & Vòng đời Socket (T21)** | Mở **Profiler → Memory**, xoay màn hình 3–4 lần, chuyển tab, bấm nút **Force GC** (biểu tượng thùng rác). | Đồ thị RAM hồi ổn định (`Activities: 1`, `PSS: 166 MB`); `GameSocketClient` tự ngắt & dọn socket cũ khi kết nối chồng lấn. |
| **1 phút** | **4. Mã hóa Cookie Keystore & Chặn sao lưu (T07 + T08)** | Mở **App Inspection → Database Inspector** → chọn `myquizz.db` → mở bảng **`cookie_store`**. | Thấy ngay cột `value` là chuỗi mã hóa **`enc:v1:...`** và `encrypted = 1` (thay vì cookie thô ở bản chưa tối ưu). Nhấn mạnh cân bằng: **+1 KB APK** & 0 lần giải mã lặp nhờ bộ nhớ đệm RAM (thay vì +10–15 MB của SQLCipher), kèm chặn sao lưu `myquizz.db`/`datastore/` (T08). |
| **1,5 phút** | **5. Chặn tệp giả & tự nén ảnh thật (T14 & T15)** | Mở **Network Inspector** → vào Đổi ảnh đại diện → lần lượt chọn `demo_payload.jpg` (`.js` đổi đuôi), `demo_oversize_fake_3mb.jpg` và `demo_oversize_real_3mb.jpg`. | Tệp giả/hỏng bị chặn ngay tại 12 byte đầu với **0 yêu cầu mạng** (tránh rác S3 & OOM), còn ảnh chụp thật 10 MB vẫn tự nén ≤ 2 MiB tải lên mượt — cân bằng tối ưu giữa bảo mật và trải nghiệm. |
| **1 phút** | **6. Kênh truyền HTTPS/WSS (T10) & Dữ liệu đầu vào (T03)** | Chiếu **sơ đồ tấn công MITM/HTTP vs phòng thủ 2 lớp** bên dưới + mở song song 2 tệp `network_security_config.xml` + **bấm nút Play xanh ▶** chạy `TransportSecurityPolicyTest` (3 giây). Gõ nhanh `' OR '1'='1` ở biểu mẫu (T03) chỉ **Network Inspector = 0 yêu cầu mạng**. | Giải thích vì sao chọn phòng thủ 2 lớp (System CA + `HttpsOnlyInterceptor`) thay vì ép ghim chứng chỉ cứng khi chưa có khóa dự phòng (tránh rủi ro chết app khi gia hạn chứng chỉ). |
| **1 phút** | **7. Cú chốt R8 / ProGuard Release (T22)** | Mở **Build → Analyze APK** trong Android Studio → mở `after-debug.apk` (**26,57 MB**) và `after-release-r8.apk` (**4,25 MB**), bấm vào `classes.dex`. | Vừa tối ưu hiệu năng/kích thước (**-84,0% dung lượng APK**) vừa tăng bảo mật (**làm rối tên lớp/hàm chống dịch ngược + cắt sạch log debug**), so trên cùng 1 commit để đảm bảo công bằng khoa học. |

---

## 5. Sơ đồ trực quan Tình huống T10 (Luồng tấn công HTTP/MITM vs Phòng thủ 2 lớp)

```mermaid
flowchart LR
    subgraph ATTACK["Kịch bản tấn công (Bản chưa tối ưu)"]
        A1["Ứng dụng gửi HTTP hoặc tin chứng chỉ tự cài"] --> A2["Wi-Fi công cộng / Máy trung gian nghe lén (MITM)"]
        A2 --> A3["Đọc trộm Cookie phiên / Sửa đề & đường dẫn tải ảnh"]
    end

    subgraph DEFENSE["Phòng thủ 2 lớp trên MyQuizApp bản phát hành (Bản đã tối ưu)"]
        D1["Yêu cầu API / Tải ảnh / Socket"] --> D2["Lớp 1 (OkHttp): HttpsOnlyInterceptor + TransportSecurityPolicy"]
        D2 -- "http:// hoặc ws://" --> D3["Chặn ngay tại máy khách (IOException, 0 gói tin rời máy)"]
        D2 -- "https:// hoặc wss://" --> D4["Lớp 2 (Hệ điều hành): network_security_config.xml"]
        D4 -- "Chứng chỉ giả mạo (User CA)" --> D5["Từ chối kết nối (Bản phát hành chỉ tin System CA)"]
        D4 -- "TLS hợp lệ (System CA)" --> D6["Kết nối an toàn tới Máy chủ / S3"]
    end
```

---

## 6. Bản đồ tệp & hàm tra nhanh khi giảng viên hỏi code (`Ctrl+Shift+N` trong Android Studio)

| Hạng mục demo | Tệp cần mở nhanh | Lớp / hàm trọng tâm để chỉ cho giảng viên |
|---|---|---|
| **1. Độ mượt cuộn Trang chủ (T20)** | `core/ui/.../components/RemoteImage.kt`<br>`feature/home/.../presentation/HomeScreen.kt`<br>`core/ui/.../components/HomeSectionRow.kt` | `RemoteImagePlaceholder` (đổi `BoxWithConstraints` → `Box` + `Modifier.layout` + `computePlaceholderLogoSizePx`), `contentType` & `remember(uiState.homeSections)` |
| **2. Trì hoãn tìm kiếm Thư viện (T26)** | `feature/quiz-manage/.../quizmanagelist/QuizManageListViewModel.kt` | `debouncedKeyword` (`debounce(300)` khi gõ, 0 ms lúc đầu/xóa trắng) + `flatMapLatest` hủy request cũ |
| **3. Bộ nhớ đệm ảnh tách phiên (T18)** | `core/ui/.../image/AppImageLoader.kt`<br>`app/.../MyQuizzApplication.kt` | `AppImageLoader.create(...)`: `maxSizePercent(0.20)`, `maxSizeBytes(50L * 1024 * 1024)`, `crossfade(false)`, `respectCacheHeaders(false)`, `OkHttpClient` riêng không cookie |
| **4. RAM & Vòng đời Socket (T21)** | `core/network/.../socket/GameSocketClient.kt` | `socketRef.getAndSet(socket)` tự gọi `off()` + `disconnect()` socket cũ khi kết nối chồng lấn |
| **5. Mã hóa Cookie Keystore & Chặn sao lưu (T07 + T08)** | `core/database/.../cookie/CookieValueCipher.kt`<br>`core/database/.../cookie/RoomCookieStore.kt`<br>`core/database/.../MyQuizzDatabase.kt`<br>`app/src/main/res/xml/backup_rules.xml`<br>`app/src/main/res/xml/data_extraction_rules.xml` | `AesGcmCookieCipher` / `AndroidKeystoreCookieCipher` (`AES/GCM/NoPadding`, IV 12B, AAD `domain\|path\|name`), `RoomCookieStore` (`decryptCache`, lazy re-encrypt v2 → v3), `MIGRATION_2_3`, `allowBackup="false"` & `<exclude domain="database">` |
| **6. Chặn tệp giả & nén ảnh lặp (T14 & T15)** | `core/common/.../validator/ImageUploadValidation.kt`<br>`feature/quiz-manage/.../util/ImageCompressor.kt`<br>`app/.../profile/AvatarImagePreparer.kt` | `isAllowedContentScheme`, `isSupportedImageMagicBytes` (12 byte JPEG/PNG/WebP), `ImageCompressor.compress` (`inSampleSize` ≤ 1280px, vòng lặp quality `90→40` & scale `0,75x` về ≤ 1,95 MiB, `bitmap.recycle()`) |
| **7. Kênh truyền HTTPS/WSS 2 lớp (T10)** | `app/src/main/res/xml/network_security_config.xml`<br>`app/src/debug/res/xml/network_security_config.xml`<br>`core/network/.../security/TransportSecurityPolicy.kt` | `<certificates src="system" />` vs `<debug-overrides>`, `HttpsOnlyInterceptor` (`IOException` chặn `http://`/`ws://`), `TransportSecurityPolicyTest` |
| **8. Chặn dữ liệu đầu vào rác (T03)** | `feature/auth/.../validation/AuthValidator.kt`<br>`core/common/.../validator/` | Các hàm kiểm tra định dạng email/mật khẩu/độ dài chặn ngay tại UI trước khi gọi API |
| **9. Cú chốt R8 / ProGuard Release (T22)** | `app/build.gradle.kts`<br>`app/proguard-rules.pro` | `isMinifyEnabled = true`, `isShrinkResources = true`, `-renamesourcefileattribute SourceFile`, `-assumenosideeffects` cắt `Timber.v/d/i` & `Log.v/d/i` |
