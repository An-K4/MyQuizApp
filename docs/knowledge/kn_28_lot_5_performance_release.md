# Lô 5 — Hiệu năng, phát hành và báo cáo

> Tri thức chuẩn bị T18–T25 trong [roadmap hai môn](../roadmap/04_security_performance_plan.md); chưa có số đo before/after mới.

## Bối cảnh và bẫy

- Đo trước/sau cùng thiết bị, OS, build, dataset, mạng, thời gian, trạng thái cache và Backend; ghi mẫu thô, p50/p95, sai số và thất bại. FPS, CPU, RAM, pin, traffic và latency cần cách đo/đơn vị rõ.
- Coil, Baseline Profile và tối ưu Compose chỉ là giả thuyết đến khi chứng minh; profileinstaller đơn lẻ không tạo Baseline Profile. LeakCanary không thay đo RAM.
- R8 đã bật trong release source nhưng release minified/signed chưa được smoke-test; APK debug từ workflow không phải bản phát hành ký production.
- Khóa ký và secrets ở ngoài repo, không đưa vào log/báo cáo. Quyền mở rộng cho profile, release, profiler hoặc test device phải xin riêng khi cần.

## Khi thực hiện

Lưu phương pháp, quyết định tối ưu hoặc không tối ưu, chi phí bảo mật và hạn chế đo; số trạng thái và evidence theo task nằm tại roadmap.

### Đã kiểm chứng sau T20 & T18 (`fc263fa`)

- **T20 (PR #14):** Phân tích `atrace` gốc (73,5 MB) cho thấy `compose:lazy:prefetch:measure` tốn 19,0–35,57 ms/đợt do `BoxWithConstraints` (`SubcomposeLayout`) trong `RemoteImagePlaceholder` và thiếu `contentType` ở `LazyColumn`/`LazyRow`. Thay bằng `Box` + `Modifier.layout` và thêm `contentType`/`remember` giúp `Compose:recompose` trong measure giảm 36→20, `Compose:deactivate` giảm 57%, `outOfFrameExecutor` giảm 57%, khoảng gián đoạn >30 ms giảm 11→2. Lưu ý khi báo cáo `gfxinfo` (jank trung vị 8,98%→0,37%) phải tách caveat `High input latency` (548–586 vs 0–32) và nhiệt độ máy (32,1°C vs 29,0°C).
- **T18 (PR #17):** Ảnh S3/OCI trong `cache/image_cache/*.0` không có `Cache-Control`/`Expires`; `AppImageLoader` đặt tại `core:ui` (gọi từ `MyQuizzApplication.onCreate()` để không thêm dependency Gradle) giới hạn 20% heap / 50 MiB disk, tắt crossfade, dùng OkHttp riêng không cookie và đặt `respectCacheHeaders(false)`. Mẫu kiểm chứng warm-disk (N=1) giữ nguyên cache cũ 5,2 MB và PSS 201,750 → 198,979 KB.

### Đã kiểm chứng sau T22 (`f37fb4f`)

- **T22 — R8 / ProGuard Release Hardening:**
  - Bật đồng thời `isMinifyEnabled = true` và `isShrinkResources = true` trong `app/build.gradle.kts`, loại bỏ `DebugProbesKt.bin` & metadata bản quyền thừa; ký release đọc từ biến môi trường `MYQUIZZ_STORE_*` (không commit keystore) và hỗ trợ cờ opt-in `-PdemoReleaseSigning=true` cho smoke test cục bộ.
  - `app/proguard-rules.pro` cấu hình `-renamesourcefileattribute SourceFile`, cắt lệnh `Timber.v/d/i` & `android.util.Log.v/d/i` khỏi Release DEX (`-assumenosideeffects`), giữ rule tối thiểu cho `kotlinx.serialization`, Retrofit và Socket.IO.
  - Kết quả thực tế trên cùng commit: `after-debug.apk` **26,57 MB** (`27,859,810 B`) → `after-release-r8.apk` **4,25 MB** (`4,458,835 B`, **giảm 84,0%**), tạo `mapping.txt` 65,1 MB; `ReleaseHardeningConfigTest`, `:app:lintDebug`, `:app:lintVitalRelease`, `:app:assembleRelease` đều PASS.
  - Lưu ý phương pháp đo: mọi số đo hiệu năng runtime (frame/RAM/mạng) vẫn so `debug` với `debug`; bản `after-release-r8.apk` chỉ dùng để đối chiếu dung lượng APK, làm rối `classes.dex` và cắt log trên cùng mã nguồn bằng **Build → Analyze APK**.
