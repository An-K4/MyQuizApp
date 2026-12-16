# Lô 5 — Hiệu năng, phát hành và báo cáo

> Tri thức & số liệu kiểm chứng T18–T27 trong [roadmap hai môn](../roadmap/04_security_performance_plan.md); xem số liệu đo Release chi tiết tại [04_baseline_before.md](../optimization-report/04_baseline_before.md).

## Bối cảnh và bẫy

- Đo trước/sau cùng thiết bị, OS, build, dataset, mạng, thời gian, trạng thái cache và Backend; ghi mẫu thô, p50/p95, sai số và thất bại. FPS, CPU, RAM, pin, traffic và latency cần cách đo/đơn vị rõ.
- Coil, Baseline Profile và tối ưu Compose chỉ là giả thuyết đến khi chứng minh; profileinstaller đơn lẻ không tạo Baseline Profile. LeakCanary không thay đo RAM.
- R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) đã bật và phát hành APK ký keystore thật qua GitHub Secrets (`release.yml`, tag `latest`), đã smoke test thực tế trên Live 4 (T22/T24).
- Khóa ký và secrets ở ngoài repo, không đưa vào log/báo cáo. Quyền mở rộng cho profile, release, profiler hoặc test device phải xin riêng khi cần.

## Khi thực hiện

Lưu phương pháp, quyết định tối ưu hoặc không tối ưu, chi phí bảo mật và hạn chế đo; số trạng thái và evidence theo task nằm tại roadmap.

### Đã kiểm chứng sau T20 & T18 (`fc263fa`)

- **T20 (PR #14):** Phân tích dấu vết hệ thống `atrace` gốc (**73,5 MB** — ghi hàng trăm nghìn mốc micro-giây của UI Thread & RenderThread trong 30 giây cuộn thật trên `Live 4`) cho thấy `compose:lazy:prefetch:measure` tốn 19,0–35,57 ms/đợt do `BoxWithConstraints` (`SubcomposeLayout`) trong `RemoteImagePlaceholder` và thiếu `contentType` ở `LazyColumn`/`LazyRow`.
  - **Vì sao bỏ `BoxWithConstraints` sang `Box` + `Modifier.layout` + công thức:** `Box` thường chạy 1 mạch `Composition → Layout → Draw`, còn `BoxWithConstraints` dừng pha Layout để mở thêm lượt Composition con (`SubcomposeLayout`) ngay trong bước đo bố cục. Vì `RemoteImagePlaceholder` không đổi cấu trúc cây UI mà chỉ cần 1 kích thước logo (`min(maxWidth, maxHeight) × 0,9`, trần `192.dp`), `Box` + `Modifier.layout` đo trực tiếp trong 1 lượt Layout duy nhất (0 subcomposition phụ, giữ nguyên hiển thị qua `RemoteImagePlaceholderSizingTest`).
  - **Vì sao `contentType` tăng độ mượt:** Khi thiếu nhãn loại, `LazyColumn`/`LazyRow` tái sử dụng nhầm khung giữa các mục khác cấu trúc (ô nhập mã phòng, hàng thẻ quiz, tiêu đề...) nên phải phá bỏ cây cũ (`Compose:deactivate` / `onForgotten`) rồi dựng lại. Gắn `contentType` giúp tái sử dụng đúng khung cùng loại.
  - **Kết quả `atrace`:** `Compose:recompose` trong measure giảm **36 → 20 (-44%)**, `Compose:applyChanges` p95 giảm **51%**, `Compose:deactivate` giảm **57%**, `onForgotten` giảm **59%**, `outOfFrameExecutor` giảm **57%**, khoảng gián đoạn >30 ms giảm **11 → 2**. Lưu ý khi báo cáo `gfxinfo` (jank trung vị 8,98%→0,37%) phải tách caveat `High input latency` (548–586 vs 0–32) và nhiệt độ máy (32,1°C vs 29,0°C).

#### Bảng màu thanh đo `Profile HWUI Rendering (On screen as bars)`

- Đường ngang màu xanh lá (`#2E7D32`): mốc **`16,67 ms`** (ngân sách 1 khung hình ở 60 Hz). Cột dưới vạch = mượt; cột vọt quá vạch = rớt khung hình (jank).
- Thứ tự các đoạn màu trên mỗi cột (từ dưới lên trên):

| Màu | Mã hex | Pha xử lý | Liên hệ trong MyQuizApp |
|---|---|---|---|
| 🟩 Xanh lá đậm | `#1B5E20` | Chờ nhịp VSync / việc nền (Misc) | Thời gian hệ thống chờ giữa 2 khung hình |
| 🟢 Xanh lá nhạt | `#66BB6A` | Xử lý chạm / vuốt (Input handling) | Phản hồi thao tác chạm/vuốt màn hình |
| 🩵 Xanh ngọc đậm | `#00897B` | Tính toán hoạt ảnh (Animation) | Hiệu ứng cuộn, chuyển động |
| 🟦 Xanh dương đậm | `#1565C0` | **Đo & sắp xếp bố cục (Measure / Layout)** | **Đoạn phình cao ở bản chưa tối ưu T20** do `BoxWithConstraints` dựng lồng; sau T20 hạ thấp rõ rệt |
| 🔵 Xanh dương sáng | `#42A5F5` | Tạo lệnh vẽ (Draw) | Pha Draw của Jetpack Compose |
| 🩵 Xanh ngọc sáng | `#26C6DA` | Đồng bộ & nạp ảnh lên GPU (Sync & Upload) | Nạp Bitmap ảnh từ Coil (T18) lên GPU |
| 🟥 Đỏ | `#D32F2F` | Gửi lệnh đồ họa sang GPU (Command Issue) | Giao tiếp RenderThread → GPU |
| 🟧 Cam | `#FB8C00` | Chờ GPU hoàn tất & lật khung (Swap Buffers) | GPU quá tải nếu đoạn cam dựng cao |

- **T18 (PR #17) — Cấu hình bộ nhớ đệm ảnh 2 tầng `AppImageLoader` (Coil 2.7):**
  - **Cơ chế 3 tầng:** `MemoryCache` (RAM, Bitmap giải mã sẵn, <1 ms) → `DiskCache` (đĩa `cache/image_cache`, tệp ảnh gốc, ~5–15 ms, không tốn mạng) → `Network` (tải trực tiếp từ máy chủ lưu trữ ảnh **S3/OCI**, không qua Backend Node.js).
  - **Phân biệt Coil LRU và ART GC:** Heap của app do Android cấp theo từng máy (`ActivityManager.getMemoryClass()`, thường 192–512 MB). Khi tổng ảnh trong `StrongMemoryCache` chạm trần **`20% heap`** (hạ từ mặc định `25%` của Coil để chừa RAM giảm tần suất GC pause), **chính Coil** dùng thuật toán **LRU (Least Recently Used)** đẩy ảnh lâu không dùng nhất sang `WeakMemoryCache` (`WeakReference`); sau khi mất tham chiếu mạnh, **ART GC** (Generational Mark-Sweep) mới thu hồi vùng nhớ `Bitmap` đó. Trên đĩa, Coil mặc định lấy 2% dung lượng trống (kẹp 10–250 MB) nên ta khóa cứng trần **`50 MiB`** (**DiskLruCache**), vẫn đủ 250–1.000 ảnh và giữ nguyên 5,2 MB cache cũ tại `image_cache`.
  - **`crossfade(false)`:** Tắt hiệu ứng mờ dần (~100–200 ms) để ảnh hiện dứt khoát khi cuộn nhanh và tránh GPU phải vẽ alpha blending qua nhiều khung hình.
  - **`respectCacheHeaders(false)`:** Ảnh trên S3/OCI không gửi header HTTP `Cache-Control`/`Expires`; tắt kiểm tra header giúp dùng thẳng DiskCache thay vì hỏi lại server (`304`). An toàn không sợ ảnh cũ vì mỗi ảnh tải lên mới đều có URL S3 mới hoàn toàn.
  - **Tách `OkHttpClient` riêng không gắn Cookie (timeout 15s):** Ngăn rò Cookie phiên đăng nhập sang máy chủ ảnh S3 bên thứ 3; khởi tạo Singleton tại `MyQuizzApplication.onCreate()` (trong `core:ui`, không thêm dependency Gradle) + khóa bằng `AppImageLoaderPolicyTest`. Mẫu kiểm chứng warm-disk (N=1): giữ 5,2 MB cache cũ, `TOTAL PSS` ổn định 201,750 → 198,979 KB.

### Đã kiểm chứng sau T22 (`f37fb4f`)

- **T22 — R8 / ProGuard Release Hardening:**
  - Bật đồng thời `isMinifyEnabled = true` và `isShrinkResources = true` trong `app/build.gradle.kts`, loại bỏ `DebugProbesKt.bin` & metadata bản quyền thừa; ký release đọc từ biến môi trường `MYQUIZZ_STORE_*` (không commit keystore) và hỗ trợ cờ opt-in `-PdemoReleaseSigning=true` cho smoke test cục bộ.
  - `app/proguard-rules.pro` cấu hình `-renamesourcefileattribute SourceFile`, cắt lệnh `Timber.v/d/i` & `android.util.Log.v/d/i` khỏi Release DEX (`-assumenosideeffects`), giữ rule tối thiểu cho `kotlinx.serialization`, Retrofit và Socket.IO.
  - Kết quả thực tế trên cùng commit: `after-debug.apk` **26,57 MB** (`27,859,810 B`) → `after-release-r8.apk` **4,25 MB** (`4,458,835 B`, **giảm 84,0%**), tạo `mapping.txt` 65,1 MB; `ReleaseHardeningConfigTest`, `:app:lintDebug`, `:app:lintVitalRelease`, `:app:assembleRelease` đều PASS.
  - Lưu ý phương pháp đo: mọi số đo hiệu năng runtime (frame/RAM/mạng) vẫn so `debug` với `debug`; bản `after-release-r8.apk` chỉ dùng để đối chiếu dung lượng APK, làm rối `classes.dex` và cắt log trên cùng mã nguồn bằng **Build → Analyze APK**.

### Đã kiểm chứng sau T24, T19 & T27 (`6e33d77`)

- **T24 — Smoke test Release R8 & lỗi R8 full mode với `Result<T>` (PR #33):**
  - Chạy thực tế `after-release-r8.apk` trên `Live 4` phát hiện R8 full mode xóa generic `Signature` của `android.kma.myquizzapp.core.common.result.Result`, gây crash `IllegalStateException: Result phải có generic` trong `ResultCallAdapterFactory`.
  - Bổ sung `-keep,allowobfuscation,allowshrinking interface android.kma.myquizzapp.core.common.result.Result` (vẫn cho phép làm rối tên và thu gọn thành viên, giữ nguyên APK **4,25 MB** / `4,458,835 B`, SHA-256 `E8898C9A...`). Smoke test sau sửa: không `DEBUGGABLE`/`ALLOW_BACKUP`, qua đủ 4 tab, giải mã Keystore cookie mượt, chặn `/admin/users`, `0` dòng log debug/lỗi/nhạy cảm.
- **T19 — Startup & ART Baseline Profile (`baseline.prof` 5,4 KB tích hợp):**
  - Đo kiểm soát N=5 trên cùng `after-release-r8.apk` (`Live 4`, Android 11): `verify` (không AOT) median **`318 ms`** (`305–323 ms`) → `speed-profile` (`baseline.prof` AOT) median **`237 ms`** (`226–245 ms`, **giảm 25,5%**, không chồng lấn khoảng); Hot relaunch median **`86 ms`**. Custom Macrobenchmark profile generation bị BLOCKED trên máy Android 11 chưa root (yêu cầu API 33+).
- **T27 — Pin & ổn định RAM 15 phút không cắm sạc (ADB Wi-Fi):**
  - Phiên `900,9 s` (42 swipe, độ sáng khóa tay `39`, `status = 3` xác minh đầu/giữa/cuối phiên trên `after-release-r8.apk`): pin `70% → 69%` (`-40,18 mAh`), nhiệt độ `33,2°C → 32,0°C`, `TOTAL PSS 91,609 → 139,485 KB`, `Activities: 1`, `ViewRootImpl: 1` (không rò Activity, lưu ý khác loại build/độ sáng với T01 và độ phân giải bước nhảy fuel-gauge ~40 mAh).

### Đã kiểm chứng sau PR #35–#37 (16/12/2026, Release ký thật `ad0847f`)

- **T22 / T02 / T08 / T12 (`release.yml` tag `latest`):** PR #35 chuyển `release.yml` sang ký keystore Release cố định qua GitHub Secrets; kiểm chứng trên Live 4 cho thấy `pkgFlags=[HAS_CODE ALLOW_CLEAR_USER_DATA]` (`DEBUGGABLE=False`, `ALLOW_BACKUP=False`), `run-as` bị từ chối, App Links `myquizz.dpdns.org` đạt `Status: always : 20000004a` (mở đúng màn), và `logcat` 20 dòng PID ghi nhận `0/0` log nhạy cảm.
- **T19 — Startup `N=5`:** Cold `verify` median `312 ms` (`304–447 ms`) → `speed-profile` median **`244 ms`** (`241–254 ms`, **`-21,8%`**); Warm median **`87 ms`**.
- **T18 — Coil Cache `N=5` qua Wi-Fi không sạc:** Run 1 `RX = 2084,8 KB` (`TX = 41,3 KB`, `PSS = 110,9 MB`) → Runs 2–5 warm disk cache `RX = 26,3 / 24,8 / 21,6 / 21,5 KB` (p50 **`24,8 KB`**, mean `435,8 KB`, `PSS p50 = 95,9 MB`). Lưu ý giới hạn: `pm trim-caches` báo `Broken pipe (32)` trên Android 11 Release chưa root.
- **T20 / T21 / T27 trên `ad0847f`:** T20 (`45,6 s`, `1913 frames`) jank **`8` (`0,42%`)**, p50/p95 `5/10 ms`, `PSS = 140,6 MB`; T21 xoay 4 lần + bg/fg sau GC giữ `Activities: 1`, `ViewRootImpl: 1`, `PSS = 119,7 MB`; T27 (`904 s`, độ sáng `33`, Wi-Fi) `37% → 37%` (`-80,5 mAh`, bước nhảy fuel-gauge `~40,25 mAh`), `23,9 → 23,0°C`, `PSS 89,4 → 109,2 MB`.
