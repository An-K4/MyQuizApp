# T01 — Baseline trước cải tiến (chưa hoàn chỉnh)

## Startup — phép đo pilot

- Android source: `76d849f2c3ef8a4218b87a0c64b29993836fd11d` (`main`), APK debug được cài đè bằng `:app:installDebug`; người dùng xác nhận tài khoản demo vẫn đăng nhập sau cài đặt. Không đối chiếu hash APK.
- Thiết bị: Live 4, Android 11. Người dùng đo bằng VS Code/ADB; phiên bản backend **đang chạy chưa xác minh** (mã backend dùng đối chiếu là `37038f6`). Loại mạng, dataset, trạng thái màn hình và cache filesystem chưa ghi nhận đầy đủ.
- Trước đo: pin 12%, USB đang cấp nguồn, nhiệt độ pin 35,2°C theo `dumpsys battery`. Không xem đây là kết quả đo tiêu hao pin; điều kiện pin thấp/sạc có thể ảnh hưởng khả năng so sánh.
- Quy trình mỗi lần: `am force-stop`, chờ 2 giây, `am start -W -n android.kma.myquizzapp/.MainActivity`, chờ 10 giây. Không xóa dữ liệu hoặc cache. Cả 5 lần `Status: ok`, `LaunchState: COLD`. Đây là cold start tiến trình với cache filesystem không kiểm soát, không phải cold storage cache.

| Lần | TotalTime (ms) | WaitTime (ms) |
|---:|---:|---:|
| 1 | 2641 | 2648 |
| 2 | 2641 | 2644 |
| 3 | 2678 | 2681 |
| 4 | 2665 | 2668 |
| 5 | 2678 | 2681 |

`TotalTime` trung vị 2665 ms (N=5); khoảng 2641–2678 ms. N quá nhỏ để dùng p95 như ước lượng ổn định. Chỉ đo thời gian khởi chạy Activity, không suy ra thời gian Home sẵn sàng tương tác; không so với release hay các điều kiện khác.

## Warm relaunch — phép đo pilot

- Sau lần đo Home, người dùng đưa app ra nền bằng `input keyevent 3`, chờ 2 giây rồi gọi `am start -W` cùng MainActivity, chờ 5 giây và lặp 5 lần. Cả 5 lần `Status: ok`, `LaunchState: WARM`; pin/nhiệt độ chính xác lúc đo chưa được lấy lại.

| Lần | TotalTime (ms) | WaitTime (ms) |
|---:|---:|---:|
| 1 | 325 | 334 |
| 2 | 293 | 305 |
| 3 | 294 | 304 |
| 4 | 292 | 304 |
| 5 | 277 | 285 |

`TotalTime` trung vị **293 ms** (N=5), khoảng **277–325 ms**. Đây là kết quả relaunch Activity do Android phân loại warm, không phải thời gian Home sẵn sàng tương tác; không suy p95 ổn định từ 5 mẫu và không so trực tiếp với cold như hiệu quả tối ưu.

## RAM, CPU và đồ họa — phép đo pilot

- Người dùng xác nhận phép đo dùng máy Live 4 và app baseline như phiên trước. Kết quả do người dùng chạy ADB trong VS Code. Trước phép đo `dumpsys battery`: mức pin 3%, USB powered, status 2, nhiệt độ pin 31,2°C. Mức pin rất thấp và trạng thái sạc là yếu tố gây nhiễu; không suy ra mức tiêu hao pin từ số này. Người dùng xác nhận dùng Wi-Fi; dataset chưa được xác nhận. Một lần đọc `dumpsys display` sau đó cho mode 1080×2340, 60,000004 Hz; không chứng minh mode luôn giữ nguyên trong mọi phép đo.
- Trình tự yêu cầu: Home đã tải xong, `dumpsys meminfo`, `dumpsys gfxinfo ... reset`, thao tác cuộn khoảng 30 giây rồi `dumpsys gfxinfo`. Người dùng xác nhận đã cuộn Home khoảng 30 giây. Khoảng uptime giữa output reset và output sau là khoảng 33,6 giây, không đồng nghĩa thời gian cuộn chính xác.
- `meminfo` là một mẫu tức thời trước thao tác, không phải peak hoặc trung bình: TOTAL PSS **196504 KB**, TOTAL RSS trong App Summary **270408 KB**, TOTAL SWAP PSS **149 KB**. Các giá trị là số Android báo; không suy ra mức tiêu thụ riêng của thao tác cuộn.
- Sau phép đo Home, `dumpsys cpuinfo` lọc tiến trình app báo **0%** (0% user + 0% kernel); thiếu cửa sổ lấy mẫu vì output đã lọc, chỉ là một lần đọc, không đại diện CPU khi cuộn hay trung bình cả phiên.
- `gfxinfo` sau reset: **1334 frames**, **167 janky frames (12,52%)**; frame duration p50 **10 ms**, p90 **19 ms**, p95 **38 ms**, p99 **113 ms**; missed vsync 23, frame deadline missed 57. GPU p50/p90/p95/p99 lần lượt **13/19/20/22 ms**. Số liệu là histogram tổng hợp của một lần chạy, không phải FPS hay mẫu thống kê giữa các lần chạy.
- Output của lệnh `gfxinfo ... reset` còn hiển thị thống kê cũ (464 frames, 92 janky); không dùng nó làm kết quả sau reset hoặc so sánh với lần sau. Các giá trị chi tiết/histogram đầy đủ hiện nằm trong output người dùng gửi trong chat; bản ghi trên chỉ trích xuất các số chính, không phải bản lưu toàn bộ raw dump.

## RAM — 5 mẫu bổ sung trên Home

- Cài lại debug bằng `:app:installDebug` thành công từ nhánh T01 `9e60094` (so với Android baseline `76d849f` chỉ khác tài liệu); Live 4 / Android 11. Người dùng báo Home tải đủ dữ liệu và tài khoản vẫn đăng nhập. Yêu cầu kịch bản Wi-Fi, màn hình Home sáng và cuộn khoảng 30 giây; người dùng xác nhận có cuộn theo hướng dẫn. Dataset và trạng thái cache chưa được xác nhận.
- `dumpsys battery` trước phép đo: 16%, USB powered, status 2, 31,4°C; đang sạc và pin thấp nên không suy ra tiêu hao pin. Mỗi mẫu là `dumpsys meminfo` cùng PID 21645, `Start-Sleep 6` giữa các lần; khoảng uptime mẫu đầu–cuối 24,916 giây. Lệnh và thao tác mất thêm thời gian; không xem khoảng này là chính xác thời lượng cuộn.

| Mẫu | TOTAL PSS (KB) | TOTAL RSS (KB) | Swap PSS (KB) |
|---:|---:|---:|---:|
| 1 | 180733 | 257516 | 160 |
| 2 | 189545 | 267928 | 101 |
| 3 | 196856 | 275592 | 101 |
| 4 | 197564 | 276784 | 101 |
| 5 | 205692 | 285012 | 101 |

- PSS trung vị 196856 KB, giá trị lớn nhất trong 5 mẫu 205692 KB; RSS lớn nhất trong 5 mẫu 285012 KB. Đây là mẫu tức thời, không chứng minh peak thực tế; output thô nằm trong chat, không khẳng định đã lưu raw vào repo.

## CPU — mẫu top trên Home

- Cùng tiến trình 21645 trên bản baseline, sau đợt RAM. Home tải xong; người dùng xác nhận có cuộn theo hướng dẫn trong khi chạy `adb shell top -b -n 6 -d 5 -p <pid>`. Pin trước đợt RAM 16%, USB đang sạc; chưa lấy lại pin và nhiệt độ ngay trước đợt CPU.
- Sáu giá trị `%CPU` theo `top`: 0,0; 39,0; 40,2; 44,4; 42,0; 38,8. Bỏ mẫu đầu khi tóm tắt do chưa rõ khoảng đo khởi tạo; 5 mẫu sau có trung vị 40,2%, khoảng 38,8–44,4% theo thang `top` trên máy 8 lõi (`800%cpu`). Đây là mức CPU tiến trình trong các khoảng lấy mẫu, không phải phần trăm tổng công suất 8 lõi hay peak liên tục. Output đầy đủ nằm trong chat.

## Lượt script tổng hợp T01 — 24/11/2026

- Script chạy 16:27:58–16:30:43 (Asia/Saigon) trên Live 4 / Android 11, repo HEAD `9e60094`. Người dùng xác nhận app ở Home và tự cuộn trong lúc script chạy. Script không xác minh hash APK, dataset hay Wi-Fi trong lượt này. Kết quả thô nằm ngoài Git trong `C:\Users\admin\.aki\handoffs\myquiz-baseline\t01-20261124-162758`.
- Năm lần force-stop và khởi chạy đều `Status: ok`, `LaunchState: COLD`: `TotalTime` lần lượt 2737, 2753, 2783, 2770, 2743 ms; trung vị 2753 ms. Đây là khởi chạy Activity, không phải Home sẵn sàng; cache filesystem không kiểm soát.
- Năm lần đưa app ra nền bằng phím Home rồi gọi `am start -W` đều được Android báo `LaunchState: HOT`, không phải WARM: `TotalTime` 82, 160, 119, 80, 83 ms; trung vị 83 ms. Không gộp với loạt WARM pilot ở trên.
- Sau mỗi lượt 6 swipe tự động xen kẽ, lấy một `meminfo` và hai mẫu `top` cách một giây. Năm PSS lần lượt 178860, 183099, 191799, 190528, 191000 KB; trung vị 190528 KB, cao nhất trong các mẫu 191799 KB, không phải peak liên tục. CPU được lấy **sau** lượt swipe, không phải mẫu liên tục trong khi vuốt; không gộp với phép CPU người dùng cuộn thủ công.
- `gfxinfo` sau reset và toàn bộ các lượt swipe xen đo: 1874 frames, 28 janky (1,49%), frame duration p50 5 ms, p90 7 ms, p95 8 ms, p99 27 ms. Kịch bản có các khoảng nghỉ để đo RAM/CPU, không tương đương cuộn thủ công liên tục ở pilot và không suy ra FPS.
- Pin trước/sau đều 95%, USB powered, status 2; nhiệt độ lần lượt 31,9°C/32,0°C. Script bỏ qua phép tiêu hao pin vì đang sạc; mức pin giữ nguyên không phải số đo tiêu hao. REST, socket ACK, tổng traffic và thời gian Home tương tác không được script đo. Năm mẫu REST Network Inspector đã có ở mục dưới; chưa xác nhận đo socket và traffic.

## Pin toàn thiết bị — script không dây

- Ngày 24/11/2026, chế độ `-BatteryOnly` của `measure-t01.ps1`, Live 4 / Android 11, ADB qua Wi-Fi; repo HEAD `2f1d949`, không xác minh hash APK. Script vuốt xen kẽ khoảng mỗi 20 giây trong 900,4 giây; người dùng xác nhận Home vẫn mở và tự cuộn trong suốt lượt chạy. Không reset batterystats. Độ sáng, dataset và các hoạt động nền chưa được ghi nhận.
- Trước: 96%, `Charge counter` 3851300 µAh, 31,6°C; sau: 94%, 3770220 µAh, 30,0°C. Cả hai thời điểm AC/USB/wireless powered false, status 3 (đang xả). Chênh lệch bộ đếm báo 81080 µAh (81,08 mAh), pin hiển thị giảm 2 điểm phần trăm. Đây là một mẫu toàn thiết bị, độ phân giải và sai số tùy bộ đo; không quy phần chênh lệch riêng cho app, không suy kết quả pin dài hạn. Không xác minh trạng thái sạc liên tục giữa hai đầu đo.
- Raw được lưu ngoài Git tại `C:\Users\admin\.aki\handoffs\myquiz-baseline\t01-20261124-165034`; muốn so after phải lặp cùng máy, kịch bản, độ sáng, kết nối, dữ liệu và điều kiện pin/nhiệt, và ghi nhận các thay đổi không kiểm soát được.

## Network Inspector — pilot Thư viện

- Người dùng cung cấp ảnh chụp Network Inspector khi kiểm tra bộ lọc Thư viện trên bản baseline. Hai dòng hiển thị bộ lọc `all`: GET, status 200, thời gian 142 ms và 161 ms, response lần lượt 396 B và 395 B. Chưa xác nhận dòng đầu do chọn bộ lọc hay tải ban đầu; chỉ là 2 request, không phải 5 mẫu cùng thao tác.
- Đợt chụp tiếp theo có 5 dòng `all` GET cùng tham số hiển thị, status đều 200; người dùng được yêu cầu chuyển Công khai → Tất cả và chờ tải. Không suy được riêng thao tác trước dòng đầu từ ảnh. Ghi theo thứ tự hiển thị:

| Mẫu | Thời gian Network Inspector (ms) | Response (B) |
|---:|---:|---:|
| 1 | 265 | 398 |
| 2 | 126 | 396 |
| 3 | 167 | 396 |
| 4 | 161 | 397 |
| 5 | 187 | 396 |

- Trung vị thời gian 167 ms, khoảng 126–265 ms; N=5 quá nhỏ để suy p95 ổn định. Các dòng bộ lọc khác không gộp vào loạt `all`. Kích thước response không phải tổng byte truyền trên mạng. Chưa xác nhận cấu hình cache, dataset hay phiên bản backend triển khai. Ảnh gốc nằm trong chat; không đưa URL đầy đủ hoặc payload vào repo. REST tiếp tục PARTIAL; xem lượt instrumented bên dưới để biết kết quả traffic và trạng thái Socket.

## Đồ họa và traffic — lượt instrumented 24/11/2026

- Bản debug nhánh T01 tại HEAD `46ec14c` có gắn probe tạm; Live 4 / Android 11, ADB Wi-Fi. Script bật log trước khi mở app; người dùng xác nhận Home sẵn sàng qua bước Enter. Kịch bản tự gửi 22 swipe, nhưng chưa xác nhận độc lập danh sách Home thực sự cuộn. Dataset, cache và hash APK chưa xác minh; backend triển khai chưa xác minh. Probe có thể ảnh hưởng kết quả.
- `gfxinfo` sau reset: 1328 frames trong khoảng script đo 31,246 giây, tương đương khoảng 42,5 frame app render/giây, **không phải FPS hiển thị thực tế**. Janky 137 frames (10,32%); histogram frame duration p50 10 ms, p90 16 ms, p95 20 ms, p99 61 ms. Một lượt pilot, không phải phân vị giữa nhiều lượt; số frame và thời gian không hoàn toàn đồng bộ tuyệt đối.
- `TrafficStats` theo UID app: giữa mẫu log đầu và cuối cách nhau 91,397 giây, RX tăng 55.609 byte, TX tăng 9.579 byte, tổng 65.188 byte. Gồm khởi chạy, Home và giai đoạn thử phòng cùng mọi traffic của UID trong khoảng đó; không phải tổng riêng 30 giây Home hay riêng Socket, cũng không nhất thiết bao gồm mọi loại traffic. Các bộ đếm tăng liên tục trong 92 mẫu. Không dùng netstats bucket để suy lưu lượng chính xác trong khoảng đo.
- Socket ACK **NOT RUN / chưa có mẫu**: không có dòng ACK được probe ghi lại trong lượt đo. Sau đó debug ngày 24/11/2026 xác nhận Socket kết nối và nhận trạng thái, nhưng khi mở cấu hình phòng, lookup thất bại với `MissingFieldException`: thiếu `quiz_snapshot_id` tại `$.data.session.session`. Điều này chặn luồng lưu cấu hình dùng cho phép đo, không chứng minh toàn bộ luồng ACK lỗi. Xem [BUG-ANDROID-01](../backend-audit/01_backend_17_bugs_status.md), đã hoãn xử lý sang T17 theo người dùng; đo lại sau khi sửa và test. Không ghi 0 ms hay coi là pass; backend deployment chưa xác minh.
- Raw log và mốc script ngoài Git: `C:\Users\admin\.aki\handoffs\myquiz-baseline\instrumented-20261124-175453`; gfxinfo/summary: `C:\Users\admin\.aki\handoffs\myquiz-baseline\frame-network-20261124-175504`. Không ghi token hay payload vào báo cáo. Đo lại sau khi nối đúng giao tiếp và giữ điều kiện so sánh.

## Cold start offline — tái hiện trước T04

- Kịch bản yêu cầu tắt Wi-Fi và dữ liệu di động; người dùng chạy `am force-stop` rồi `am start -W` bản baseline và báo giao diện mất kết nối. Android báo `Status: ok`, `LaunchState: COLD`, `TotalTime: 7600 ms`, `WaitTime: 7604 ms`; đây là một mẫu offline, không dùng so sánh hiệu năng với loạt startup online.
- Người dùng quan sát cả Hoạt động và Hồ sơ quay loading liên tục; Home và Thư viện hiển thị badge mất kết nối. Sau bật lại Wi-Fi, người dùng xác nhận hai màn hình không tự phục hồi. Chưa xác nhận tình trạng phiên hay kết quả sau khởi động lại app.
- Đối chiếu tĩnh với mã: `SessionRepositoryImpl` giữ nguyên trạng thái khi `getCurrentUser` trả lỗi không thuộc nhóm kết thúc phiên; Activity hiển thị loading khi `Unknown` và Profile xác định `isLoading` theo `Unknown`. `AppNavGraph` làm mới phiên khi vào graph hoặc app trở lại foreground; `NetworkStatusViewModel` chỉ phơi bày trạng thái mạng, không gọi refresh khi mạng phục hồi. Điều này phù hợp hiện tượng, nhưng chưa xác minh riêng loại lỗi thực tế tại thiết bị.

## T20 — baseline cuộn Home tự động 28/11/2026

- Live 4 / Android 11, Home đã tải và đăng nhập, Wi-Fi theo người dùng, bản debug cài đè bằng `:app:installDebug` từ source `83dfb7a`; không đối chiếu hash APK. HEAD lúc đo `6ac4c97` chỉ phản ánh repo, không chứng minh APK đang chạy. Màn hình 1080×2340, vuốt dọc tại x=540 giữa y=1591 và y=866, mỗi swipe 700 ms; làm nóng 12 swipe xen kẽ. Trước mỗi lượt cố gắng đưa về đầu bằng 8 swipe và nghỉ 2 giây; reset `gfxinfo` rồi vuốt xen kẽ trong khoảng 30 giây. Người dùng xác nhận danh sách thực sự cuộn và trở về đầu giữa các lượt.
- Mỗi lượt 18 swipe, thời gian vòng vuốt lần lượt 31,209; 31,247; 31,058; 31,178; 31,026 giây. `gfxinfo` thống kê frame toàn app trong khoảng đo, không phải FPS hiển thị hay chỉ riêng lúc ngón tay di chuyển.

| Lượt | Tổng frame | Janky frame | Jank theo gfxinfo | Frame p50 (ms) | Frame p95 (ms) | Frame p99 (ms) |
|---:|---:|---:|---:|---:|---:|---:|
| 1 | 958 | 96 | 10,02% | 11 | 19 | 73 |
| 2 | 1038 | 86 | 8,29% | 11 | 18 | 57 |
| 3 | 1074 | 72 | 6,70% | 11 | 17 | 22 |
| 4 | 971 | 93 | 9,58% | 12 | 18 | 24 |
| 5 | 1002 | 90 | 8,98% | 12 | 18 | 26 |

- Trung vị tỷ lệ jank do `gfxinfo` báo trên 5 lượt: 8,98%, khoảng 6,70–10,02%. Các p50/p95/p99 trong bảng là phân vị frame của từng lượt, không phải phân vị giữa 5 lượt. Mẫu ít, không suy luận mức cải thiện hay nguyên nhân. Refresh rate, dataset cụ thể, cache, độ sáng và backend đang triển khai chưa được khóa/đo; giới hạn khả năng so sánh. Pin 43%/44%, nhiệt độ 32,1°C/31,9°C tại hai đầu đo, USB đang cấp nguồn; không suy tiêu hao pin.
- Bản gốc raw nằm ngoài Git; bản sao và xác nhận quan sát nằm cục bộ trong `tools/output/t20-before-20261128-181053-519/`, thư mục này bị Git ignore và không đi kèm clone. Sau cải tiến cần đo lại cùng máy, build type, dataset, điều kiện và kịch bản, ghi rõ các yếu tố chưa kiểm soát. Không gộp với pilot T01 khác kịch bản.

## T20 — phân tích trace, tối ưu và đo after 28/11/2026

### Phân tích trace chẩn đoán (before vs after)

- **Trace before:** thu bằng `tools/trace-t20-home.ps1` lúc 18:38 (30,48 giây, 18 swipe, TGID `5260`, raw cục bộ tại `tools/output/t20-trace-20261128-183850-446/home-trace.txt`, bị Git ignore). Đây là trace chẩn đoán có overhead, không thay thế `gfxinfo`.
  - Điểm nghẽn chính: mỗi chu kỳ cuộn xuống prefetch `HomeSectionRow`, `compose:lazy:prefetch:measure` mất **19,0–35,57 ms** (trung bình ~22,8 ms trên 9 đợt đo nặng, tổng 207,49 ms trên 18 lần) nối ngay sau `compose:lazy:prefetch:compose` (~6 ms), gây **11 khoảng gián đoạn >30 ms** (tối đa 47,02 ms do prefetch) giữa các `Choreographer#doFrame`.
  - Đối chiếu mã nguồn xác nhận hai nguyên nhân trực tiếp: (1) `RemoteImagePlaceholder` dùng `BoxWithConstraints` (`SubcomposeLayout`), tạo thêm lượt `Compose:recompose` lồng trong `AndroidOwner:measureAndLayout` (36 lượt trên 18 prefetch, 85,19 ms) khi `LazyRow` đo `DiscoveryQuizCard`; (2) `LazyColumn` trong `HomeScreen` và `LazyRow` trong `HomeSectionRow` chưa khai báo `contentType` giữa các item khác cấu trúc (`RoomCodeEntryCard`, `HomeSectionRow`, `CustomClickableText`), dẫn tới `AndroidOwner:outOfFrameExecutor` tốn 63,52 ms (tối đa 8,83 ms) cho `Compose:deactivate`/`Compose:onForgotten`, đồng thời `uiState.discoverySections` (`filterNot`) bị tính lặp lại trong item lambda.
- **Thay đổi áp dụng (nhánh `work/t20-home-frame`):**
  1. Thay `BoxWithConstraints` trong `core/ui/.../RemoteImage.kt` bằng `Box` + `Modifier.layout` (giữ nguyên tỉ lệ `0,9f` theo cạnh nhỏ, trần `192.dp`), thêm unit test `RemoteImagePlaceholderSizingTest`.
  2. Thêm `contentType` cho toàn bộ item của `LazyColumn` (`HomeScreen.kt`) và `LazyRow` (`HomeSectionRow.kt`), đồng thời `remember(uiState.homeSections)` cho `continueSection`, `discoverySections` và `onSeeMore`.
- **Trace after:** thu cùng `tools/trace-t20-home.ps1` lúc 23:01 sau cài đè debug mới (30,73 giây, TGID `8962`, raw cục bộ tại `tools/output/t20-trace-20261128-230112-795/home-trace.txt`).

| Chỉ số trace chẩn đoán (UI thread) | Trace before (TGID 5260) | Trace after (TGID 8962) | Ghi chú |
|---|---:|---:|---|
| `Compose:recompose` trong `prefetch:measure` | 36 lượt (85,19 ms) | 20 lượt (74,70 ms) | Giảm từ 2,0 xuống 1,0 subcomposition/prefetch (loại bỏ `BoxWithConstraints`) |
| `Compose:applyChanges` | 63 lượt (67,35 ms, p95 2,71 ms) | 50 lượt (46,96 ms, p95 1,34 ms) | Giảm 30% tổng thời gian, giảm 51% p95 |
| `AndroidOwner:outOfFrameExecutor` | 18 lượt (63,52 ms, max 8,83 ms) | 18 lượt (27,38 ms, max 3,03 ms) | Giảm 57% tổng thời gian, giảm 66% max nhờ `contentType` |
| `Compose:deactivate` / `onForgotten` | 89,55 ms / 78,10 ms | 38,81 ms / 32,11 ms | Giảm 57% / 59% |
| Khoảng cách giữa 2 `doFrame` >30 ms (trong lúc cuộn) | 11 lần | 2 lần | Giảm mạnh số lần trễ VSync do prefetch |

### Đo after cuộn Home tự động (5 lượt `gfxinfo`)

- Thiết bị: Live 4 / Android 11, cùng tài khoản đăng nhập (không xóa dữ liệu/session), bản debug cài đè bằng `:app:installDebug` (APK SHA-256: `9F1376ED47900FC955FB890C796B3A47E2EEAE4239FBFEFD3AE5732908B83115`), chạy cùng script `tools/measure-t20-home.ps1 -Phase after` (1080×2340, x=540, y=1591↔866, 700 ms/swipe, 12 warmup, 5 lượt ~30 giây). Trước và sau loạt đo đã xác minh bằng `uiautomator` màn hình bật, Home đang hiển thị, cuộn xuống hiện `QUIZ NỔI BẬT`/`Xem thêm`/thẻ quiz và cuộn lên về đầu. Raw lưu cục bộ tại `tools/output/t20-after-20261128-225544-244/` (bị Git ignore).
- Mỗi lượt 19 swipe, thời gian vòng vuốt lần lượt 30,840; 30,814; 30,687; 30,701; 30,700 giây. Pin 20%/20%, nhiệt độ 29,0°C/30,0°C, USB đang cấp nguồn (không suy tiêu hao pin).

| Lượt | Tổng frame | Janky frame | Jank theo gfxinfo | Frame p50 (ms) | Frame p95 (ms) | Frame p99 (ms) | Slow UI | Missed Vsync | Deadline missed | High input latency |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 1159 | 13 | 1,12% | 5 | 8 | 18 | 5 | 10 | 12 | 32 |
| 2 | 1065 | 10 | 0,94% | 5 | 7 | 16 | 5 | 5 | 10 | 32 |
| 3 | 1072 | 4 | 0,37% | 5 | 5 | 11 | 3 | 2 | 4 | 0 |
| 4 | 1173 | 2 | 0,17% | 5 | 5 | 8 | 2 | 0 | 2 | 0 |
| 5 | 1270 | 1 | 0,08% | 5 | 5 | 8 | 1 | 0 | 1 | 0 |

- **So sánh trung vị 5 lượt (before → after):** jank `gfxinfo` **8,98% (6,70–10,02%) → 0,37% (0,08–1,12%)**; `Slow UI thread` **17 → 3**; `Frame deadline missed` **26 → 4**; p50 **11 → 5 ms**; p95 **18 → 5 ms**; p99 **26 → 11 ms**.
- **Giới hạn và yếu tố gây nhiễu cần nêu rõ:** Ở đợt before (18:10, 32,1°C), `Number High input latency` là 548–586, trong khi đợt after (22:55, 29,0°C) chỉ là 0–32; đồng thời `Choreographer#doFrame` p50 cũng giảm (4,15 → 2,26 ms), có thể chịu ảnh hưởng của nhiệt độ/trạng thái nền thiết bị và bộ nhớ cache ảnh ấm. Vì vậy **không quy toàn bộ mức giảm jank `gfxinfo` cho riêng thay đổi code**; bằng chứng nhân quả trực tiếp cho thay đổi code nằm ở bảng so sánh trace (`Compose:recompose` trong measure giảm đúng từ 36→20, `Compose:deactivate` giảm 57%, `outOfFrameExecutor` giảm 57%, gián đoạn >30 ms giảm 11→2). Kiểm thử tự động đã chạy: `:core:ui:testDebugUnitTest`, `:feature:home:testDebugUnitTest`, `:core:ui:lintDebug`, `:feature:home:lintDebug`, `:app:assembleDebug` đều PASS; chưa chạy full CI trên GitHub hoặc bản release/profileable.

## T24 — Smoke test bản Release R8 trên Live 4 (05/12/2026)

- **Phát hiện & sửa lỗi R8 thực tế (PR #33, `6e33d77`):** Khi cài `after-release-r8.apk` lần đầu lên `Live 4`, app crash lúc khởi chạy (`IllegalStateException: Result phải có generic` trong `ResultCallAdapterFactory`) vì R8 full mode xóa thuộc tính generic `Signature` của `android.kma.myquizzapp.core.common.result.Result`. Đã bổ sung rule tối thiểu `-keep,allowobfuscation,allowshrinking interface android.kma.myquizzapp.core.common.result.Result` trong `app/proguard-rules.pro` và khóa bằng `ReleaseHardeningConfigTest`.
- **Kết quả build & cài đặt lại:** `after-release-r8.apk` giữ nguyên dung lượng **4,25 MB** (`4,458,835 B`), SHA-256 `E8898C9A2F6BD262E01ED8CDAED287D3FC3C691408FD117C27A26E83261F4B34`. `dumpsys package` xác nhận `flags=[ HAS_CODE ALLOW_CLEAR_USER_DATA ]` (không có `DEBUGGABLE`, không có `ALLOW_BACKUP`).
- **UAT & kiểm tra logcat:** Cài đè giữ phiên đăng nhập từ bản debug (Keystore AES-256-GCM giải mã mượt), tải dữ liệu Home thật, chuyển qua cả 4 tab (`Trang chủ`, `Thư viện`, `Hoạt động`, `Hồ sơ`), thử deep link web-only bị chặn (`https://myquizz.dpdns.org/admin/users` bị OS từ chối trước khi gọi Activity). Tiến trình ổn định (PID `15549`), `logcat` ghi nhận **0 dòng crash/exception/Timber/Set-Cookie/Authorization/Bearer**.

## T19 — Startup & ART Baseline Profile trên Release R8 (05/12/2026)

- **Cấu hình thực tế trong APK:** `after-release-r8.apk` (`6e33d77`) đã chứa sẵn `assets/dexopt/baseline.prof` (`5,417 B`), `baseline.profm` (`787 B`) từ AndroidX/Compose cùng `androidx.profileinstaller`. Tự sinh custom Baseline Profile bằng Macrobenchmark bị **BLOCKED** trên `Live 4` (Android 11 / API 30 chưa root; Macrobenchmark không root yêu cầu API 33+).
- **Loạt đo kiểm soát trên cùng `after-release-r8.apk` (Live 4 / Android 11, raw tại `tools/output/t19-startup-release-20261205-205204/` và `tools/output/t19-art-profile-20261205-205344/`, bị Git ignore):**

| Kịch bản (N=5, `am start -W`) | Các mẫu `TotalTime` (ms) | Trung vị (ms) | Phạm vi (ms) | Ghi chú |
|---|---|---:|---|---|
| Release R8 Cold (mặc định sau cài) | 303, 294, 375, 287, 294 | **294** | 287–375 | Không so trực tiếp với Debug T01 (`2665–2753 ms`) |
| Release R8 Hot relaunch | 91, 87, 86, 73, 73 | **86** | 73–91 | `LaunchState: HOT` |
| Release R8 Cold — `cmd package compile -m verify -f` (không AOT) | 319, 307, 305, 318, 323 | **318** | 305–323 | Đối chứng không dùng ART profile |
| Release R8 Cold — `cmd package compile -m speed-profile -f` (`baseline.prof` AOT) | 241, 228, 237, 245, 226 | **237** | 226–245 | **Giảm 81 ms (-25,5%)**, hai khoảng không chồng lấn |

## T23 — Mẫu kiểm chứng Home scroll & RAM trên Release R8 (05/12/2026)

- Kịch bản 30 giây cuộn Home (`21 swipe`, `30,11 s`) trên `after-release-r8.apk` đã biên dịch `speed-profile` (raw tại `tools/output/t23-release-home-20261205-205528/`): **1262 frames**, janky `82` (`6,50%`), `p50/p90/p95/p99 = 9 / 15 / 18 / 23 ms`, **`Missed Vsync: 0`**, `Slow UI thread: 9`, `Frame deadline missed: 15`, `High input latency: 328` (yếu tố nhiễu từ `input swipe`).
- `dumpsys meminfo` ngay sau cuộn: **`TOTAL PSS: 126,478 KB`** (~123,5 MB), `TOTAL RSS: 213,620 KB`, `Activities: 1`, `ViewRootImpl: 1`.

## T27 — Pin toàn thiết bị After (15 phút không cắm sạc, 07/12/2026)

- Thiết bị: `Live 4` / Android 11, ADB qua Wi-Fi (`192.168.1.12:5555`), cài `after-release-r8.apk` (`6e33d77`). Độ sáng khóa tay **`39`** (`mode = 0`), `screen_off_timeout = 300000 ms`, màn hình bật liên tục trên Trang chủ; vuốt dọc xen kẽ mỗi ~20 giây trong **900,9 giây** (`42 swipe`, `PID 25829` không restart). Raw tại `tools/output/t27-battery-after-20261207-204933/` (bị Git ignore).
- Kiểm tra nguồn đầu, giữa (304,4 s; 607,0 s) và cuối phiên đều xác nhận `AC/USB/Wireless powered = false`, `status = 3` (đang xả):
  - **Trước:** `70%`, `Charge counter: 2,892,960 µAh`, `33,2°C`, `TOTAL PSS: 91,609 KB`, `Activities: 1`, `ViewRootImpl: 1`.
  - **Sau (900,9 s):** `69%`, `Charge counter: 2,852,780 µAh`, `32,0°C`, `TOTAL PSS: 139,485 KB`, `Activities: 1`, `ViewRootImpl: 1`.
  - **Chênh lệch toàn máy:** **`-1%`**, **`-40,180 µAh` (`-40,18 mAh`)** (so với T01 pilot `-2%`, `-81,08 mAh` trong 900,4 s).
- **Giới hạn khoa học cần nêu rõ:** (1) T01 pilot chạy trên bản `debug` và chưa ghi độ sáng màn hình, còn T27 chạy trên `after-release-r8.apk` ở độ sáng khóa `39`; (2) cảm biến `Charge counter` trên `Live 4` nhảy theo bước lượng tử thô (~40 mAh/bước ~1% pin). Do đó chỉ ghi nhận đây là bằng chứng định hướng toàn thiết bị ổn định nhiệt/pin/RAM trong 15 phút, không quy kết toàn bộ mức giảm cho riêng thay đổi mã nguồn.

## Đợt kiểm chứng tổng hợp bản Release ký thật sau PR #37 (`ad0847f`, 16/12/2026)

- **Thiết bị & bản cài:** `Live 4` (Android 11, màn `1080x2340`, UID `10625`), cài APK Release ký thật (`latest` từ GitHub Actions PR #37 `ad0847f`), giữ nguyên phiên đăng nhập Google (`pm clear` KHÔNG chạy). Raw lưu cục bộ tại `tools/output/release-suite-20261216-170230/`, `release-suite-20261216-171626/` và `t27-battery-20261216-200329/` (bị Git ignore).
- **Bảo mật & phát hành (T02 / T08 / T12 / T24):**
  - `dumpsys package android.kma.myquizzapp`: `pkgFlags=[HAS_CODE ALLOW_CLEAR_USER_DATA]` (`DEBUGGABLE=False`, `ALLOW_BACKUP=False`).
  - `run-as android.kma.myquizzapp id`: bị OS từ chối (`package not debuggable`).
  - `dumpsys package domain-preferred-apps`: `myquizz.dpdns.org` → `Status: always : 20000004a`.
  - `logcat` (20 dòng PID app khi khởi động + cuộn Home): **`0/0`** chuỗi nhạy cảm/debug.
- **T19 — Startup `N=5` trên Release ký thật:**
  - Cold `verify`: Min `304`, **p50 `312 ms`**, p95 `447`, Max `447`, Mean `339 ms` (`304, 310, 312, 322, 447 ms`).
  - Cold `speed-profile`: Min `241`, **p50 `244 ms`** (**`-21,8%`** so với `verify`), p95 `254`, Max `254`, Mean `246 ms` (`241, 241, 244, 250, 254 ms`).
  - Warm start (`KEYCODE_HOME` + relaunch): Min `72`, **p50 `87 ms`**, p95 `109`, Max `109`, Mean `88,8 ms` (`72, 87, 87, 89, 109 ms`).
- **T18 — Coil Cache & lưu lượng UID qua ADB Wi-Fi không sạc (`N=5`):**
  - Run 1 (sau phiên/cache cũ hết hoặc tải mới): `RX = 2084,8 KB`, `TX = 41,3 KB`, `PSS = 110,9 MB`, Start `840 ms`.
  - Runs 2–5 (warm disk cache): `RX = 26,3 / 24,8 / 21,6 / 21,5 KB` (**p50 `24,8 KB`**, mean `435,8 KB`), `TX p50 = 7,0 KB`, `PSS p50 = 95,9 MB` (`95,8–103,6 MB`), Start p50 `294 ms`.
  - *Giới hạn:* `pm trim-caches` trên Live 4 Android 11 chưa root trả `cmd: Failure calling service package: Broken pipe (32)`, nên không thể lặp xóa `image_cache` `N>=5` lần mà không `pm clear` làm mất phiên đăng nhập.
- **T20 — Cuộn Home tự động `45,6 s` (`36 swipe`, `30,5°C → 30,5°C`) trên Release `ad0847f`:**
  - `1913 frames`, janky **`8` (`0,42%`)**, Frame `p50/p90/p95/p99 = 5 / 9 / 10 / 14 ms`, GPU `p50/p95/p99 = 10 / 19 / 20 ms`, `Slow UI: 3`, `Missed Vsync: 0`, `Frame deadline missed: 4`, `High input latency: 358`.
  - `TOTAL PSS` sau cuộn: **`140,6 MB`** (`140,580 KB`), `Activities: 1`, `ViewRootImpl: 1`.
- **T21 — Xoay màn 4 lần + bg/fg + `RUNNING_LOW`:** sau khi ART hoàn tất GC, tiến trình ổn định ở **`Activities: 1`, `ViewRootImpl: 1`, `TOTAL PSS: 119,7 MB`** (`119,738 KB`).
- **T27 — Pin 15 phút không cắm sạc qua ADB Wi-Fi (`192.168.1.3:5555`, `904 s`, độ sáng khóa `33`):**
  - Mức pin `37% → 37%` (`0%`), `Charge counter`: `1650,25 mAh → 1569,75 mAh` (**`-80,5 mAh`**, cảm biến fuel-gauge nhảy theo nấc `~40,25 mAh`), nhiệt độ `23,9°C → 23,0°C`, `TOTAL PSS: 89,4 MB → 109,2 MB` (`Activities: 1`, `ViewRootImpl: 1` ở cả 15 mẫu), network delta `RX = 57 KB`, `TX = 21,1 KB`.

## Các số liệu còn thiếu

| Nội dung | Trạng thái | Lý do / bước tiếp |
|---|---|---|
| Startup & Baseline Profile tùy chỉnh (T19) | PARTIAL | Đã đo `verify` vs `speed-profile` + Warm (`N=5`) trên cả `6e33d77` và `ad0847f`; tự sinh custom Macrobenchmark Profile bị **BLOCKED** trên Live 4 (Android 11 chưa root, cần API 33+). |
| Coil cold-cache `N>=5` (T18) | PARTIAL | Đã đo Wi-Fi không sạc `N=5` trên `ad0847f` (Run 1 `2084,8 KB` → Runs 2–5 warm `21,5–26,3 KB`); lặp `N>=5` cold-cache trim cần máy root hoặc bản Debug (`run-as`) vì `pm trim-caches` báo `Broken pipe (32)` trên Release. |
| Độ trễ Socket ACK `ms` (T17 / T01) | PARTIAL | Đã sửa `BUG-ANDROID-01` (PR #24), sửa wire contract `answer:submit`/`game:next` (PR #36) và E2E chơi đủ luồng PASS trên Release `ad0847f`; chưa đo riêng bảng độ trễ ACK (`ms`, `N>=5`). |
| Tiêu hao pin (T27) | PARTIAL | Đã đo 2 phiên 15 phút không sạc trên `6e33d77` (`-40,18 mAh`, độ sáng `39`) và `ad0847f` (`-80,5 mAh`, độ sáng `33`); không so trực tiếp với T01 debug pilot vì khác build/độ sáng và bước nhảy fuel-gauge `~40,25 mAh`. |
| After tổng thể | PASS (trừ các mục PARTIAL trên) | Đã có số liệu đo sau tối ưu cho T18–T22, T24, T26–T27 trên Live 4 (cập nhật 16/12/2026). |

Chỉ cập nhật tiến độ chính thức trong [roadmap](../roadmap/04_security_performance_plan.md); phương pháp và giới hạn xem [03](03_benchmark_metrics_scenarios.md).
