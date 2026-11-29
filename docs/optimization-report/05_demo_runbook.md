# Kịch bản Demo Trực Quan — Báo cáo Tối ưu & Bảo mật MyQuizApp

> Hướng dẫn thực hành cho buổi demo thứ Sáu: đánh giá mức sẵn sàng theo 7 tiêu chí, cách dựng nhanh bản APK Before/After để so sánh trực tiếp trên thiết bị, và trình tự trình diễn bằng công cụ trực quan (Android Studio Profiler, App Inspection, ADB `gfxinfo`). Không trình chiếu token, cookie, mật khẩu hoặc PII.

---

## 1. Đánh giá mức sẵn sàng cho buổi demo thứ Sáu

| # | Tiêu chí môn Tối ưu | Trạng thái | Bằng chứng đã có | Cách thể hiện khi demo |
|---:|---|---|---|---|
| 1 | **Độ mượt UI (Frame/Jank)** | **Sẵn sàng (mạnh nhất)** | **T20 (PR #14):** 5 lượt `gfxinfo` before/after + `atrace` before/after (`Compose:recompose` trong measure 36→20, `Compose:deactivate` -57%, gián đoạn >30ms 11→2; jank trung vị 8,98%→0,37% kèm caveat `High input latency`/nhiệt độ). | So sánh trực tiếp 2 bảng số + chạy 1 lượt `dumpsys gfxinfo` live trên thiết bị. |
| 2 | **Thời gian phản hồi & Lưu lượng REST** | **Sẵn sàng (rất trực quan)** | **T26 (PR #20):** debounce tìm kiếm Thư viện 300ms (gõ 7 ký tự: 7→1 request, -85% call). **T18 (PR #17):** `AppImageLoader` giới hạn 20% RAM / 50 MiB disk, `respectCacheHeaders=false` cho ảnh S3 thiếu `Cache-Control`. | Mở **App Inspection → Network Inspector**: gõ nhanh `"Toán học"` ở Thư viện để giảng viên thấy chỉ bắn đúng 1 request thay vì 7–8 request. |
| 3 | **Bộ nhớ (RAM / Leak)** | **Sẵn sàng** | **T21 (PR #19):** xoay màn 4 lần + bg/fg trên Live 4 không rò `Activity`/`ViewRootImpl` (`Activities: 1`, `PSS: 166,024 KB`); `GameSocketClientLifecycleTest` PASS. **T18:** giữ ổn định PSS (~199 MB) & giới hạn cache ảnh. | Mở **Android Studio Profiler → Memory**: xoay màn hình/chuyển tab, bấm Force GC và chiếu `Activities: 1` qua `dumpsys meminfo`. |
| 4 | **Tốc độ khởi động (Startup)** | **PARTIAL (có baseline & fix offline)** | **T01:** baseline cold start trung vị 2665 ms, warm 293 ms. **T04 (PR #10):** sửa treo loading khi cold start offline. **T19 (Baseline Profile):** chưa chạy. | Trình bày bảng baseline + demo tắt/bật Wi-Fi không còn kẹt loading; ghi trung thực Baseline Profile là `NOT RUN`. |
| 5 | **Kết nối API & Socket.IO** | **Mở khóa sau khi merge T17** | **T17 (`work/t17-socket-bug01-ack`):** đã sửa `BUG-ANDROID-01` (`PublicGameSessionDto`) + unit test ACK payload/timeout; **T10 (PR #21):** ép HTTPS/WSS + tách `network_security_config`. | Sau khi merge T17, tạo phòng → mở/lưu cấu hình phòng trực tiếp và đo ACK (nếu chưa kịp đo trước buổi báo cáo thì ghi rõ đã sửa DTO + unit test, ACK live chờ đo). |
| 6 | **Pin (Battery)** | **PARTIAL** | **T01:** 1 phiên 15 phút xả thực tế không cắm USB (`81,08 mAh`, giảm 2%). **T27:** chưa đo after cùng điều kiện không sạc. | Chiếu số baseline + nêu trung thực chưa đo after không cắm sạc (không dựng số giả). |
| 7 | **Bảo mật (cân bằng hai môn)** | **Sẵn sàng (rất mạnh)** | **T02** (redaction log), **T06** (chống race session/logout), **T10** (HTTPS/WSS, chặn cleartext), **T12** (hardening deep link reset), **T13** (audit manifest + chặn `file://`), **T14 & T15** (chặn ảnh giả/vượt 2 MiB trước presign/PUT). | Chạy unit test bảo mật trực tiếp trên Android Studio + chiếu merged manifest release (`usesCleartextTraffic="false"`, không quyền storage rộng). |

---

## 2. Chuẩn bị 2 bản APK (Before vs After) để so sánh trực tiếp

Không cần xóa dữ liệu app hay làm bẩn nhánh làm việc. Dùng `git worktree` để build bản **Before** (tại mốc `83dfb7a` — ngay trước khi làm T20, T18, T21, T26, T10, T14, T15, T17) và lưu cả 2 APK vào `tools/output/demo-apks/` (thư mục đã bị Git ignore):

```powershell
# 1. Tạo thư mục chứa 2 bản APK (bị Git ignore)
New-Item -ItemType Directory -Path "tools\output\demo-apks" -Force | Out-Null

# 2. Build bản AFTER từ main hiện tại (sau khi đã merge T14, T15, T17)
.\gradlew.bat :app:assembleDebug
Copy-Item "app\build\outputs\apk\debug\app-debug.apk" "tools\output\demo-apks\after-debug.apk" -Force

# 3. Tạo worktree tạm tại mốc BEFORE (83dfb7a) để build bản chưa tối ưu
git worktree add "..\MyQuizApp-before" 83dfb7a
Copy-Item "local.properties" "..\MyQuizApp-before\local.properties" -Force
Push-Location "..\MyQuizApp-before"
.\gradlew.bat :app:assembleDebug
Copy-Item "app\build\outputs\apk\debug\app-debug.apk" "E:\Adr_Projects\MyQuizApp\tools\output\demo-apks\before-debug.apk" -Force
Pop-Location
git worktree remove "..\MyQuizApp-before"
```

**Cài đè chuyển đổi nhanh giữa 2 bản khi cần (giữ nguyên tài khoản đăng nhập):**
```powershell
adb install -r -d "tools\output\demo-apks\before-debug.apk"   # Chuyển sang bản CHƯA tối ưu
adb install -r    "tools\output\demo-apks\after-debug.apk"    # Chuyển sang bản ĐÃ tối ưu
```
*(Khuyến nghị khi trình chiếu 5–8 phút: dùng **bản After** để demo mượt trực tiếp trên máy + đối chiếu với **số liệu/ảnh Before đã chụp sẵn**; chỉ cài đè bản Before nếu giảng viên yêu cầu xem lại hiện tượng cũ tại chỗ.)*

---

## 3. Kịch bản Demo Trực Quan (6–8 phút)

### Chuẩn bị trước khi vào phòng (5 phút)
1. Cắm điện thoại `Live 4` qua USB, mở Android Studio trên project `MyQuizApp`, xác nhận `adb devices` thấy 1 máy.
2. Mở sẵn app ở màn **Trang chủ (Home)** với tài khoản test đã đăng nhập.
3. Mở sẵn 2 tab trong Android Studio: **App Inspection → Network Inspector** và **Profiler (CPU / Memory)**.
4. Chuẩn bị sẵn cửa sổ Terminal chạy lệnh `adb` và 1 bảng slide/file [04_baseline_before.md](04_baseline_before.md) mở sẵn bảng Before/After T20.

### Trình tự trình diễn 5 màn đinh

| Thời lượng | Màn trình diễn | Thao tác trực tiếp với công cụ | Điểm nhấn nói với giảng viên |
|---|---|---|---|
| **1,5 phút** | **1. Độ mượt cuộn Home (T20)** | Chiếu bảng Before/After trong [04_baseline_before.md](04_baseline_before.md). Chạy nhanh `adb shell dumpsys gfxinfo android.kma.myquizzapp reset`, cuộn Home lên/xuống 15 giây rồi chạy `adb shell dumpsys gfxinfo android.kma.myquizzapp`. | Chỉ thẳng 2 nguyên nhân tìm được từ `atrace` thật: bỏ `BoxWithConstraints` (`SubcomposeLayout`) trong `RemoteImagePlaceholder` và thêm `contentType` cho `LazyColumn`/`LazyRow` → `Compose:recompose` trong measure giảm **36→20**, `Compose:deactivate` giảm **57%**, gián đoạn >30ms giảm **11→2** (nêu rõ caveat `High input latency`/nhiệt độ). |
| **1,5 phút** | **2. Giảm Request REST & Cache Ảnh (T26 + T18)** | Mở **App Inspection → Network Inspector** (che header/cookie). Vào tab **Thư viện**, gõ nhanh liên tiếp `"Toán học"` vào ô tìm kiếm. | **T26:** Trên bản Before, mỗi ký tự bắn 1 request `GET /quizzes/my` (7–8 request); trên bản After, Network Inspector hiện **đúng 1 request duy nhất** sau 300ms (xóa trắng vẫn trả về tức thì). **T18:** Nêu phát hiện ảnh S3 thiếu `Cache-Control` và cấu hình `AppImageLoader` (20% RAM / 50 MiB disk / OkHttp riêng không gửi cookie). |
| **1,5 phút** | **3. RAM & Chống rò bộ nhớ (T21)** | Mở **Profiler → Memory**, xoay màn hình 2–3 lần, chuyển qua lại Home ↔ Thư viện ↔ Hồ sơ, bấm **Force Garbage Collection**, rồi chạy `adb shell dumpsys meminfo android.kma.myquizzapp \| findstr "TOTAL PSS Activities: ViewRootImpl:"`. | Biểu đồ RAM hồi ổn định sau GC, `Activities: 1`, `ViewRootImpl: 1` (không tích tụ Activity bị rò). Nhắc thêm fix `GameSocketClient` tự `off()` + `disconnect()` socket cũ khi collect chồng lấn. |
| **1,5 phút** | **4. Kết nối Socket.IO & Sửa BUG-ANDROID-01 (T17)** | Tạo phòng test → vào phòng chờ → mở **Sửa cấu hình phòng** và lưu cấu hình. | Trước T17, màn cấu hình bị crash/lỗi `MissingFieldException: quiz_snapshot_id`. Sau khi tách `PublicGameSessionDto`, host mở & lưu cấu hình qua Socket.IO mượt mà, ACK có timeout 5s chống treo nút. |
| **1,5 phút** | **5. Minh chứng Bảo mật (T02, T06, T10, T12–T15)** | Mở terminal chạy nhanh bộ unit test bảo mật: `.\gradlew.bat :app:testDebugUnitTest :core:network:testDebugUnitTest :feature:quiz-manage:testDebugUnitTest` (hoặc chiếu kết quả xanh sẵn) + mở [network_security_config.xml](../../app/src/main/res/xml/network_security_config.xml). | Nêu rõ phòng thủ nhiều lớp phía Android: **chặn cleartext HTTP** (T10), **khóa deep link reset** đúng path/host/token & xóa sau consume (T12), **chặn `file://` URI** (T13), **kiểm tra magic bytes & trần 2 MiB** trước presign/PUT (T14–T15), **chống race logout/refresh** (T06), **không log token/PII** (T02). |

### Nguyên tắc trình bày minh bạch (ăn điểm học thuật)
- **Không che giấu phần `NOT RUN` / `BLOCKED`:** nêu rõ T19 (Baseline Profile), T27 (đo pin after không cắm sạc), T11 (certificate pinning chờ SPKI backup B2), T12 (live `assetlinks.json` đang `Status: ask` chờ B3), và T07 (Keystore cookie encryption là bước kế tiếp của môn Bảo mật).
- **Không chiếu trực tiếp dữ liệu nhạy cảm:** khi mở Network Inspector, tránh mở tab Headers/Cookies chứa `Set-Cookie` hoặc `Authorization`.
