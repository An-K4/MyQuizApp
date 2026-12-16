# Kế hoạch triển khai — Bảo mật và Tối ưu MyQuizApp

> Người dùng đã duyệt phương án phân lô cân bằng L0–L4 và bổ sung T26–T27. Trạng thái thực hiện được theo dõi ở bảng dưới, không mặc định coi các task là đã nghiệm thu. Đây là nơi duy nhất theo dõi trạng thái task cho hai môn; các kế hoạch N1–N50 cũ là lịch sử, không tự động xem các gate cũ là đã PASS. Tri thức theo lô nằm trong `docs/knowledge/`.

## Bảng tổng quan checklist

Bảng thể hiện phân lô cân bằng L0–L4 thay cho số lô theo chuyên môn cũ; ID và tiêu chí các task hiện có không đổi. Dấu `[x]` chỉ dùng khi đã merge và hoàn tất nghiệm thu; BLOCKED/PARTIAL không đánh dấu x. Thứ tự thực tế tuân theo phụ thuộc, không suy các task cùng lô đều độc lập.

| Done | Mã | Lô | Task / kết quả ngắn | Phụ thuộc | Trạng thái |
|---|---|---:|---|---|---|
| [ ] | T01 | 0 | Khóa baseline và phương pháp đo before | — | Đã merge PR #7 (`dacf3bf`); PARTIAL: có đủ pilot & số liệu before/after T18–T21, T26–T27, riêng Socket ACK `ms` NOT RUN |
| [x] | T02 | 0 | Loại log PII/secret, kiểm thử redaction | — | Đã merge PR #8 (`5ea7fad`); Release `ad0847f` trên Live 4 (16/12/2026) xác nhận 20 dòng logcat PID có `0/0` chuỗi nhạy cảm |
| [x] | T03 | 0 | Chuẩn hóa và xác thực input theo hợp đồng | — | Đã merge PR #9 (`df1ba63`); kiểm thử unit & UI/endpoint trên thiết bị PASS |
| [x] | T04 | 0 | Sửa cold-start offline/session Unknown | T01 | Đã merge PR #10 (`a2d5cb8`) & PR #36 (`ea6c9e3`); smoke cold-start Guest/offline trên Release PASS |
| [x] | T05 | 0 | Khôi phục ngữ nghĩa chọn/lưu cookie | — | Đã merge PR #11 (`c8d9463`); test Room & giữ phiên nâng cấp trên Live 4 PASS |
| [x] | T06 | 0 | Chặn race refresh/logout/session | T05 | Đã merge PR #12 (`0938638`), PR #36 (`ea6c9e3`), PR #37 (`ad0847f`); `AuthAndHomeRaceRegressionTest` & Release E2E (Home/Guest/đổi mật khẩu) PASS |
| [x] | T07 | 2 | Mã hóa cookie bằng Keystore và migration | T05, T06 | Đã merge PR #27 (`ae18843`, commit `692f40a`); mã hóa `AES-256-GCM` qua Android Keystore + `MIGRATION_2_3`, `RoomCookieStoreEncryptionTest` (4/4), Database Inspector (`enc:v1:...`) & Release E2E giữ phiên PASS |
| [x] | T08 | 2 | Chính sách backup/restore dữ liệu bảo mật | T07 | Đã merge PR #28 (`c64b824`, commit `da0d209`); `BackupPolicyConfigTest` PASS & Release `ad0847f` trên Live 4 xác nhận `ALLOW_BACKUP=False` |
| [x] | T09 | 2 | Tích hợp C04 guestToken có bảo vệ | T07, B1 | Đã merge PR #37 (`ad0847f`); mã hóa AES-256-GCM `guestToken` trong `GuestIdentityStore` + `x-guest-token` (`/join`, `/history`, `/summary`, `/my-answers`, `/rotate`, `/revoke`), Guest UI xem lịch sử trên Release & chặn `run-as` PASS |
| [x] | T10 | 3 | Tách Dev/Production và kiểm soát HTTPS/WSS | — | Đã merge PR #21 (`f1dbd5d`); `TransportSecurityPolicyTest` + Release `usesCleartextTraffic="false"` & HTTPS/WSS E2E trên `ad0847f` PASS |
| [ ] | T11 | 3 | Pinning API và socket, chính sách host upload | T10, Backend | BLOCKED B2 (hoãn): cần SPKI/backup pin và chính sách xoay vòng từ Backend |
| [x] | T12 | 1 | Bảo vệ deep link/reset Intent | —, xác nhận domain | Đã merge PR #16 (`45f81aa`), PR #29 (`07dc8da`), PR #30 (`87dd305`), PR #36 (`ea6c9e3`); Backend `assetlinks.json` đã deploy -> Live 4 `domain-preferred-apps` trả `always : 20000004a`, mở thẳng đúng màn trên Release `ad0847f` PASS |
| [ ] | T13 | 1 | Audit permission/component/URI | — | PARTIAL: đã merge PR #15 (`a9d9b9d`), audit merged manifest debug/release & allowlist `content://` PASS; test gửi `file://` URI từ app ngoài trên thiết bị NOT RUN |
| [x] | T14 | 3 | Kiểm tra ảnh quiz trước upload | T03, T10 | Đã merge PR #22 (`66c5f58`) & PR #26 (`3497830`); kiểm tra magic bytes + nén ≤ 2 MiB & test Live 4 chặn file giả 0 request PASS |
| [x] | T15 | 3 | Kiểm tra ảnh avatar trước upload | T03, T10 | Đã merge PR #23 (`e72b96c`) & PR #26 (`3497830`); test Live 4 chặn `demo_payload.jpg` & `demo_oversize_fake_3mb.jpg` 0 request PASS |
| [ ] | T16 | 3 | Hợp đồng chống gian lận và xác thực môi trường | Backend | PARTIAL / BLOCKED B5 (hoãn attestation): `showLeaderboard=never` xác thực 2 lớp qua code Backend PR #26 (`game.service.ts#L457-L463`) + Android `FinalResultViewModel` + unit test PASS; Play Integrity / server attestation hoãn |
| [ ] | T17 | 3 | Tương thích tra phòng và lifecycle socket có kiểm chứng | T01, T10, T16 | PARTIAL: đã merge PR #24 (`64d70bb`), PR #36 (`ea6c9e3`), E2E chơi trọn luồng trên Release PASS; đo riêng độ trễ Socket ACK (`ms`) `N>=5` chưa chạy |
| [ ] | T18 | 1 | Đo và tối ưu Coil/cache ảnh | T01 | PARTIAL: đã merge PR #17 (`fc263fa`); đo Wi-Fi `N=5` trên Release `ad0847f` (16/12/2026): Run 1 `RX=2084.8 KB` -> Run 2–5 warm `21.5–26.3 KB` (p50 `24.8 KB`, `PSS p50=95.9 MB`); lặp `N>=5` cold-cache trim lỗi `Broken pipe (32)` trên Release chưa root |
| [ ] | T19 | 1 | Startup và Baseline Profile có benchmark | T01, T04 | PARTIAL: đo `N=5` trên Release `ad0847f` (16/12/2026): `verify` p50 `312 ms` → `speed-profile` p50 `244 ms` (`-21,8%`), Warm `87 ms`; tự sinh custom Macrobenchmark BLOCKED trên Android 11 chưa root (< API 33) |
| [x] | T20 | 1 | Đo/sửa điểm nghẽn Compose và frame | T01 | Đã merge PR #14 (`27e767e`); `atrace`/5 lượt `gfxinfo` PASS + Release `ad0847f` (16/12/2026, 45.6s): `1913 frames`, jank `8` (`0,42%`), p50/p95 `5/10 ms`, `PSS 140,6 MB` |
| [x] | T21 | 2 | Rà rò bộ nhớ theo lifecycle | T01 | Đã merge PR #19 (`d2b7307`); `GameSocketClientLifecycleTest` PASS + Release `ad0847f` xoay 4 lần/bg/fg (16/12/2026) ổn định về `Activities: 1`, `ViewRootImpl: 1`, `TOTAL PSS: 119,7 MB` |
| [x] | T22 | 4 | R8, signing và smoke test release | T07–T15 | Đã merge PR #31 (`f37fb4f`), PR #33 (`6e33d77`), PR #35 (`945ff62`); APK giảm `26,57 MB → 4,25 MB` (`-84,0%`), `release.yml` ký keystore thật qua GitHub Secrets, Release `latest` (`ad0847f`) smoke/UAT PASS |
| [ ] | T23 | 4 | Đo after và so sánh hiệu năng | T01, T04, T17–T21, T26–T27 | PARTIAL: đã tổng hợp đủ số liệu Before/After và đợt đo Release `ad0847f` (16/12/2026) cho T18–T21, T26–T27; còn thiếu Socket ACK `ms` (T17) & lặp `N>=5` cold-cache (T18) |
| [x] | T24 | 4 | Regression bảo mật và UAT | T02–T17, T22 | Đã hoàn tất UAT & kiểm tra bảo mật trên Release ký thật `ad0847f` (16/12/2026): `DEBUGGABLE=False`, `ALLOW_BACKUP=False`, `run-as` chặn, `0/0` log nhạy cảm, App Links `always`, Guest `x-guest-token`, Google Sign-In, đổi mật khẩu; T11/attestation hoãn theo phạm vi |
| [x] | T25 | 4 | Báo cáo hai môn, bằng chứng và giới hạn | T23, T24 | Đã tổng hợp và đồng bộ đầy đủ báo cáo, audit hồi quy `PR #36–#37`, demo runbook, knowledge Lô 5 & bảng roadmap theo số liệu thực tế 16/12/2026 |
| [x] | T26 | 3 | Đo và tối ưu request REST có bằng chứng | T01 | Đã merge PR #20 (`99da7e0`); debounce 300ms (7→1 req), unit test/lint & Network Inspector trên Live 4 PASS |
| [ ] | T27 | 3 | Đo và tối ưu tiêu hao năng lượng | T01, T17 | PARTIAL: đã đo 2 phiên 15 phút ADB Wi-Fi (`6e33d77`: `70%→69%`, `-40,18 mAh`, `33,2→32,0°C`; `ad0847f` 16/12/2026: `904s`, độ sáng `33`, `37%→37%`, `-80,5 mAh`, `23,9→23,0°C`, `PSS 89,4→109,2 MB`); còn bước nhảy fuel-gauge `~40,25 mAh` và khác độ sáng/build với T01 debug pilot |

## Phân lô cân bằng và mốc báo cáo gần

Người dùng đã duyệt phân lô này và T26–T27. Theo người dùng, lịch báo cáo môn tối ưu gần nhất là **thứ Sáu tuần sau**; ngày cụ thể chưa được xác nhận. Dùng thứ tự ưu tiên thay vì hứa ngày hoàn thành hoặc thay đổi tiêu chí nghiệm thu. Các nhánh vẫn theo từng task; các mục dưới đây là kế hoạch, không phải kết quả đã đạt. Kịch bản trình diễn và bằng chứng: [demo bằng công cụ và log](../optimization-report/03_benchmark_metrics_scenarios.md#kịch-bản-demo-báo-cáo-gần).

| Lô mới | Task | Phạm vi và thứ tự |
|---|---|---|
| **L0 — nền đã triển khai** | T01–T06 | Đã merge; T01 và một số nghiệm thu còn PARTIAL. Xác nhận smoke T06 trên bản mới, không coi merge là hoàn tất. |
| **L1 — bằng chứng sớm cả hai môn** | T20, T18, T19; T12, T13 | Ưu tiên T20: đo lại baseline cuộn Home trên main hiện tại → tìm hotspot → sửa nếu có căn cứ → đo lại. T12/T13 audit và fix an toàn theo phạm vi đã xác minh; T18 và T19 là mở rộng nếu còn thời gian/hạ tầng. Bản báo cáo gần trình bày kết quả đã đo và các mục NOT RUN, không chờ toàn lô. |
| **L2 — bảo mật dữ liệu và bộ nhớ** | T07 → T08/T09; T21 | Sau T06: mã hóa/migration, backup và guest token; T09 còn phụ thuộc B1. Đo/rà rò nhớ T21 có thể làm riêng sau khi có baseline phù hợp. Không song song các nhánh chồng lấn migration. |
| **L3 — kết nối, game và đầu vào** | T10 → T11/T14/T15; T16 → T17 → T27; T26 | T10 trước pinning và upload; T17 còn phụ thuộc T01, T10, T16. Ưu tiên sửa DTO BUG-ANDROID-01 trước đo ACK; lifecycle chỉ thay khi contract và đo đạc cho phép. T26 đo/sửa REST, T27 đo năng lượng sau T17 nếu điều kiện cho phép. |
| **L4 — release và tổng hợp** | T22–T25 | T22 sau T07–T15; T23 sau T01, T04, T17–T21 và T26–T27; T24 sau T02–T17 và T22; T25 sau T23/T24. Báo cáo gần là bản tạm, không thay gate cuối. |

**Đường găng đến báo cáo:** T01 là PARTIAL; chỉ dùng từng lát cắt T01 đã thu thập lại đủ điều kiện để làm before cho lát cắt tương ứng (ví dụ T20), không đánh dấu cả T01 hoàn tất hay bỏ gate các task khác. Trước deadline: (1) khóa kịch bản/dataset và đo before; (2) một cải tiến hiệu năng có chứng cứ hoặc ghi không tìm thấy; (3) một minh chứng bảo mật có bằng chứng từ T02/T06 hoặc T12/T13 nếu hoàn thành; (4) soạn demo + ghi rõ các tiêu chí còn NOT RUN/BLOCKED. T18/T19 và phần audit bổ sung là stretch, không cam kết hoàn thành cả L1. Không dùng T23/T25 đầy đủ để mô tả báo cáo tạm.

## Mục tiêu, baseline và nguyên tắc

- **Mục tiêu:** cung cấp thay đổi Android kiểm thử được và bằng chứng cho cả hai đề tài; so sánh CPU, RAM, FPS/frame, pin, network, độ trễ và bảo mật, bao gồm trade-off thực tế.
- **Kiến trúc:** giữ Clean Architecture và hệ thống module hiện có; phân quyền, chấm điểm và xác thực phía server vẫn do Backend quyết định. Công nghệ hiện tại: Kotlin, Compose, Hilt, Room, DataStore, Retrofit/OkHttp, Socket.IO và Coil. API/chi tiết thiết kế chưa được quyết định phải đối chiếu source và chốt trong task, không mặc định thư viện mới.
- **Nguồn yêu cầu:** mô tả hai môn trong yêu cầu người dùng ngày 21/11/2026; tham khảo [kế hoạch tối ưu trước đó](../optimization-report/01_optimization_plan_4_sprints.md), [kịch bản đo](../optimization-report/03_benchmark_metrics_scenarios.md) và [17 bug Backend](../backend-audit/01_backend_17_bugs_status.md). File cá nhân `my_notes.md` không phải tài liệu repo và tuyệt đối không commit/push.
- **Mốc tham chiếu đã đọc:** Tại thời điểm lập roadmap, Android `main` `31f8fbf`, Backend local `37038f6`. **Cập nhật đối chiếu 16/12/2026:** Android `main` ở `ad0847f` (đã merge PR #7–#37), Backend live/repo ở `a06cc1c` (đã deploy SHA-1 Release trên Project `808588686055`, Brevo SMTP, `/.well-known/assetlinks.json`, BUG-16 `/summary` PR #26, rate limit auth 3 bucket PR #24, và `guestToken` PR #25). Trước mỗi lô kiểm tra HEAD, contract, quyền và deployment; không sửa Backend.
- **Thời gian:** ước lượng lịch sử khoảng 2 tuần nếu gấp, 25 ngày lý tưởng và mốc giữa kỳ khoảng 05–15/12/2026; không dùng thay ngày báo cáo gần chưa xác nhận. 25 nhánh là phạm vi lịch sử; người dùng đã duyệt bổ sung T26–T27, **không phải cam kết chắc chắn hoàn tất trong 2 tuần**. Sau baseline và khảo sát Backend, người dùng duyệt phạm vi/công sức; nếu thiếu thời gian phải nêu rõ task chưa đạt, không tự xóa tiêu chí đã đăng ký.
- **Thiết kế:** một roadmap chung theo L0–L4 cân bằng hai môn, mỗi task một nhánh/review độc lập. Trong cùng lô, chỉ tách nhánh song song nếu không có phụ thuộc hoặc chồng lấn đáng kể; các tiêu đề nhóm chuyên môn phía dưới chỉ để tra cứu task, không chỉ thứ tự lô mới.

## Quy tắc thực thi, trạng thái và nghiệm thu

1. **Chỉ bắt đầu code sau khi người dùng duyệt plan.** Tên nhánh `work/tNN-ten-ngan`, tạo từ `main` đã cập nhật; T05→T06→T07→T08/T09 tuần tự. Với nhánh phụ thuộc chưa merge, có thể stack trên nhánh cha khi thống nhất rõ base PR, không giả định được merge trực tiếp vào main. Khi cha merge, cập nhật/rebase nhánh con theo quy tắc repo và chạy lại test; nếu chưa có quyền/lệnh phù hợp, hỏi người dùng.
2. Một task = một nhánh, commit cụ thể và PR riêng; chỉ stage các đường dẫn được phép, kiểm tra `git diff --cached` và `git status` trước commit/push. Không dùng `git add .` và không track `my_notes.md`. Agent tiếp tục task độc lập sau khi push; dừng khi cần người dùng test, tạo/duyệt/merge PR, cấp quyền hoặc khi bị chặn. Người dùng quyết định và thực hiện merge; không tự merge. Có thể nghiệm thu theo lô, không đợi để báo blocker nghiêm trọng.
3. Để giảm xung đột, các nhánh task **không cùng sửa bảng tiến độ hoặc knowledge lô trong lúc phát triển song song**. Khi user merge, cập nhật tập trung roadmap và bài học theo lô tuần tự trên một nhánh tài liệu/PR riêng nếu main được bảo vệ; đây là nhánh quản trị tài liệu, không phải task code. Bổ sung kiến trúc chịu ảnh hưởng trong PR của task khi cần, điều phối các file chồng lấn tuần tự.
4. Mỗi task: tái hiện/viết test → xác nhận test thất bại đúng lý do nếu phù hợp → thay đổi nhỏ → test lại → lint/test/build theo phạm vi và CI → ghi lệnh, commit, kết quả → bàn giao. Với audit/đo/manual test, thay bằng fixture, bước tái hiện và kết quả quan sát. Tên test trong task là **hành vi cần kiểm**, không tuyên bố test đã tồn tại.
5. `Android CI` job `build` chạy lint, unit test và assemble debug khi PR vào main. Xác nhận ruleset thực tế; local Gradle qua `aki-gradle-start` theo allowlist, đối chiếu task/exit code; thay đổi Gradle/thư viện phải chạy `clean` trước build theo yêu cầu. `clean` không xóa dependency cache. Không tự mở rộng quyền: nếu cần release/profile/instrumentation/adb shell hoặc công cụ đo vượt allowlist, nêu lệnh, mục đích và xin user chạy/cho phép.
6. Trạng thái hợp lệ: **Chưa bắt đầu → Đang làm → Chờ kiểm thử/PR → Đã merge, chờ nghiệm thu → Hoàn tất**, hoặc **Blocked / Partial** kèm lý do. Ghi commit, PR, người test, thiết bị/môi trường, ngày, lệnh, PASS/FAIL/NOT RUN/BLOCKED và evidence đã che dữ liệu ngay dưới task. Chỉ `[x]` khi mọi tiêu chí bắt buộc đạt hoặc người dùng duyệt ngoại lệ ghi rõ; không thay PASS bằng build thành công.
7. Test Backend/giả mạo chứng chỉ chỉ ở môi trường và tài khoản được phép. Không ghi token, cookie, credentials, private key, PII hay payload nhạy cảm vào Git, log hoặc screenshot. Đo và báo cáo phải phân biệt việc Android làm, Backend đã có, và điều chưa kiểm chứng.

**Nghiệm thu mỗi lô:** Agent giao từng nhánh/PR, lệnh và checklist; người dùng chạy test thiết bị và xem CI, tạo/duyệt/merge theo thứ tự phụ thuộc. Sau merge, smoke test tích hợp trên `main`, cập nhật bảng và knowledge tuần tự. Không chuyển task phụ thuộc nếu gate liên quan chưa đạt; task độc lập có thể tiếp tục. Lô được chốt khi từng task đạt hoặc blocker được ghi và người dùng quyết định, không tự gán PASS.

## Phản hồi Backend cần đối chiếu

- **Nguồn:** phản hồi người dùng chuyển từ thành viên Backend; chưa tự kiểm thử deployment. Các chỗ ghi trong ngoặc vuông ở phản hồi về host, nhà cung cấp SSL và môi trường test vẫn là placeholder, không phải giá trị được xác nhận. Không sao chép bí mật vào tài liệu.
- **App Link:** roadmap lịch sử ghi team Backend từng thêm `assetlinks.json`, trong khi phản hồi mới nói hiện domain chưa có. Source Android đã có intent-filter, handler và verify token đổi ticket; Backend local `37038f6` tạo URL `${FRONTEND_URL}/reset-password/link?token=...`. Người dùng cho biết đã trực tiếp test và mở link email thật vào app; chưa có ngày, phiên bản APK, kết quả complete hay trạng thái domain verification kèm theo. Chưa xác minh URL/tệp live hiện tại; cần hỏi team đã đổi domain/deployment hay xóa file, kiểm tra fingerprint và test lại email. Xem T12/B3; giữ `/reset-password/link` khi hardening.
- **Upload:** Backend báo object `public-read` có thể tồn tại/truy cập trước khi `assertOwnedUpload` từ chối; hiện chưa xóa khi fail hay có job dọn mồ côi. Xác minh triển khai, nhờ team đánh giá xóa file sai/lifecycle hoặc vùng tạm private; không nhầm khắc phục sau upload với ngăn upload từ đầu.
- **Xác thực môi trường:** Backend báo chưa có attestation/Play Integrity; nhận diện root/emulator/debug cục bộ chỉ là tín hiệu dễ bị vượt qua, không phải xác thực đáng tin cậy hay xác minh server. T16 cần quyết định mức đáp ứng yêu cầu báo cáo cùng người dùng/giảng viên; Play Integrity + xác minh Backend là một lựa chọn, chưa tự xem là bắt buộc.
- **Cập nhật 16/12/2026 (Backend `a06cc1c`, Android `ad0847f`):** Backend đã hoàn tất `/.well-known/assetlinks.json` (B3, App Links trên Live 4 xác nhận `Status: always : 20000004a`), cơ chế `guestToken` 32-byte random hash DB (B1/C04, PR #25 -> Android hoàn tất T09 ở PR #37), và `BUG-16` trả `leaderboard: []` tại `GET /games/:id/summary` khi `showLeaderboard=never` (PR #26). Các mục B2 (`T11` Certificate Pinning) và B5 phần Play Integrity / server attestation (`T16`) vẫn giữ trạng thái hoãn/BLOCKED.

## Audit tĩnh Backend theo các phụ thuộc

- **Mốc:** đã `git fetch origin`, local Backend `main` sạch và trùng `origin/main` tại `37038f6`. Đây là audit tĩnh có phạm vi theo B1–B5, không chứng minh bản đang triển khai, cấu hình runtime hay kết quả test.
- **B1 — session và C04:** `auth.controller.ts`, `auth.repository.ts`, `auth.service.ts`, `shared/utils/cookie.ts` cho thấy login/refresh trả cookie HttpOnly, SameSite=Lax, Secure khi `NODE_ENV=production`; refresh xoay vòng trong transaction theo family, reuse trong 10 giây vẫn bị từ chối nhưng chưa thu hồi family; sau đó reuse thu hồi family. Logout cần access và refresh cookie. TTL thực tế là cấu hình: `backend/.env.example` ghi 15m/7d, `.env.example` gốc ghi 1d/7d; không suy ra TTL production. Đổi/reset mật khẩu tăng session_version, xóa refresh session và gọi ngắt socket theo source.
- **C04:** `game.controller.ts`, `game.service.ts`, `socket.middleware.ts`, `game.route.ts` cho thấy join guest cấp JWT có ký theo guest ID do client gửi, hạn theo `JWT_REFRESH_EXPIRES_IN`; `/history`, `/:id/summary`, `/:id/my-answers` nhận `x-guest-token`, user đã đăng nhập được ưu tiên. Đường kiểm tra token không thấy cơ chế thu hồi riêng từng guest token. **Rủi ro cần Backend đánh giá:** vì join nhận UUID client cung cấp và ký token cho UUID đó, người biết UUID của guest khác và vào được một phòng cho guest có thể có đường xin token mang UUID ấy rồi truy cập lịch sử tương ứng. Đây là suy luận tĩnh có điều kiện, chưa thử khai thác; việc từ chối header UUID thô không tự chứng minh an toàn cấp token. Cần kiểm thử trên môi trường disposable và thiết kế định danh guest/chứng minh sở hữu trước khi khẳng định C04 an toàn.
- **B2/B3 — cấu hình và App Link:** cấu hình host/TTL phụ thuộc biến môi trường; Android manifest khai báo host `myquizz.dpdns.org`, backend tạo link từ `FRONTEND_URL`, không thể suy hai host runtime luôn trùng. Cây git frontend tại commit trên không có `frontend/public/.well-known/assetlinks.json`; `frontend/nginx.conf` có SPA fallback, nhưng server/proxy live có thể cấu hình khác. Người dùng đã mở email link thật trong app; điều đó không tự chứng minh trạng thái Android verified.
- **B4 — upload:** `storage.route.ts`, `storage.schema.ts`, `storage.service.ts` và chỗ gọi trong `quiz.service.ts`/`user.service.ts` xác nhận presign cần auth, size tối đa 2 MiB, MIME allowlist, URL 300 giây và ACL `public-read`; lúc gắn ảnh mới kiểm tra key theo user, HEAD size/MIME và chữ ký 16 byte. Nhánh xác thực thất bại không gọi xóa object; không thấy job dọn trong cây mã được duyệt. Chữ ký đầu file không phải kiểm tra toàn vẹn đầy đủ hay xác minh ảnh giải mã an toàn. Upload rate limit dùng cặp user+IP, chỉ tính request thành công và fail-open khi Redis lỗi theo middleware.
- **B5 — game:** `game.socket.ts`/`game.cache.ts` có xử lý server deadline, chấm điểm, index và ghi chống trùng bằng Redis; có ngoại lệ theo cấu hình `allowAnswerLate` và grace 1 giây cho host-paced, không tuyên bố mọi câu trả lời trễ đều bị chặn. `/results`/`leaderboard` kiểm tra `never` với người không phải host; `getHistorySummary` cho participant vẫn trả leaderboard không xét `never`. Chưa tìm thấy triển khai Play Integrity/attestation trong source đã tìm; client-only không tương đương server attestation. `tests/integration/docker-game-smoke.mjs` là kịch bản tham khảo cần database disposable localhost; chưa chạy trong đợt audit này.

## Phụ thuộc bên ngoài còn cần xử lý

- **B1 — phiên/C04:** không cần hỏi lại contract cơ bản đã đọc trong code. Nhờ Backend đánh giá/sửa hoặc chấp nhận có ghi nhận rủi ro cấp guestToken theo UUID nêu trên; test auth/expiry/replay/logout ở môi trường được phép. T09 có thể phát triển contract client, nhưng không đánh dấu end-to-end an toàn khi rủi ro server chưa được xử lý hoặc chấp nhận minh bạch. Sinh trắc/MFA là *chuẩn bị khi có yêu cầu*; MFA thực sự cần Backend.
- **B2 — TLS/pinning:** cần host API/Socket/upload **đang triển khai**, môi trường test, CA, public SPKI hiện tại/dự phòng, chủ sở hữu/rotation và quyền test; không yêu cầu private key. T11 BLOCKED phần pin an toàn nếu chưa có backup và quy trình xoay vòng thống nhất.
- **B3 — assetlinks:** chỉ cần kiểm tra live `/.well-known/assetlinks.json`, package `android.kma.myquizzapp`, fingerprint certificate bản cài và trạng thái domain verification trên thiết bị; không mặc định file live vắng chỉ vì không nằm trong repo. Hỏi Backend nếu cần đối chiếu cấu hình live hoặc sửa. Giữ link reset người dùng đã test; không gửi private key.
- **B4 — upload:** không cần hỏi lại presign/ACL/MIME đã đọc từ code. Đề nghị Backend quyết định private quarantine trước công khai và/hoặc dọn object lỗi/mồ côi; xóa sau fail không xóa khoảng public trước đó. T14–T15 vẫn làm được kiểm tra client, nhưng không thể một mình bảo đảm server chặn client độc hại; ghi rõ giới hạn nếu chưa sửa Backend.
- **B5 — game/môi trường:** không cần hỏi lại contract cơ bản trong code. Nhờ Backend xem lỗ hổng tiềm năng leaderboard `/summary` khi `never` và test response thật; chọn mức xác thực môi trường phù hợp tiêu chí báo cáo, nếu cần verdict đáng tin cậy phải có xác minh Backend. Cần môi trường và dữ liệu test được phép; không tự kết luận triển khai live giống local.

## Nhóm tra cứu — Baseline và vệ sinh client

Knowledge: [kn_24](../knowledge/kn_24_lot_1_baseline_client.md). Gate: baseline có thể tái hiện, redaction/input/offline có regression; chưa có thiết bị thì giữ T01 PARTIAL và cố định commit để đo về sau.

### T01 — Baseline trước thay đổi
**Phạm vi:** [kịch bản đo](../optimization-report/03_benchmark_metrics_scenarios.md); không thay code sản phẩm. **Phụ thuộc:** thiết bị, môi trường thử và user hỗ trợ profiler.

**Pilot:** [báo cáo baseline before](../optimization-report/04_baseline_before.md); T01 còn PARTIAL. Socket ACK NOT RUN do [BUG-ANDROID-01](../backend-audit/01_backend_17_bugs_status.md); người dùng chọn hoãn sửa và đo lại sau, đã xếp vào T17. Việc chốt lô với phần hoãn cần ghi rõ ngoại lệ và quyết định nghiệm thu, không gọi số đo thiếu là PASS hay tự gán gate đã đạt.
- [x] Ghi nhận các phép đo pilot startup, RAM/CPU, frame, REST, traffic và pin cùng điều kiện, giới hạn và nơi lưu bằng chứng trong báo cáo baseline.
- [ ] Ghi commit/APK, thiết bị/OS, màn hình, nhiệt độ, pin, mạng, backend, dataset và trạng thái cache; pilot Classic hoặc Solo không shuffle, chỉ chọn kịch bản thực sự chạy được.
- [ ] Thống nhất cold/warm startup, cuộn Home/Discover, upload/API và phiên socket; lấy mẫu CPU, RAM/PSS, frame time/jank/FPS, pin, traffic/request và latency REST/socket. Tối thiểu 5 lần cho startup/latency, báo N/p50/p95 khi đủ mẫu; pin chạy phiên cố định và nêu độ phân giải. Nếu công cụ/thiết bị không đủ, ghi NOT RUN và xin hỗ trợ, không bịa.
- [ ] Lưu dữ liệu thô đã che vào nơi được duyệt, phương pháp/công cụ và baseline trước code. **Đạt:** chạy lại được, từng chỉ số có đơn vị hoặc NOT RUN kèm lý do; không dùng debug so với release.

### T02 — Log an toàn
**Kiểm thử sau merge:** Đã merge PR #8 (`5ea7fad`); đợt kiểm chứng Release `ad0847f` trên Live 4 (16/12/2026) ghi nhận `0/0` chuỗi nhạy cảm trong `logcat`.

**Vị trí:** `core/network/.../di/SafeHttpLogger.kt`, `feature/auth/.../domain/usecase/ForgotPasswordUseCase.kt`, `AuthRepositoryImpl` và các log exception/ACK tìm được. **Phụ thuộc:** không.
- [x] Bổ sung test logger với chuỗi giả ở path, header, query, body, response và exception; rà và giảm log nhạy cảm tại các điểm auth/session/socket trong code T02 `8133c7d`.
- [x] Xác minh build release R8 (`-assumenosideeffects` `Timber.v/d/i` & `Log.v/d/i`) và kiểm tra `adb logcat` trên Live 4 (16/12/2026: 20 dòng PID, `0` chuỗi nhạy cảm).

### T03 — Chuẩn hóa input
**Kiểm thử sau merge:** Đã merge PR #9 (`df1ba63`), unit test và kiểm thử luồng auth/đổi mật khẩu/tạo phòng trên thiết bị PASS.

**Vị trí:** `feature/auth/.../presentation/validation/AuthValidator.kt`, `app/.../domain/security/SecurityValidation.kt`, `core/common/.../validator/`. **Phụ thuộc:** không.
- [x] Lập bảng trường, giới hạn và quy tắc Backend trong [kn_24](../knowledge/kn_24_lot_1_baseline_client.md); bổ sung validation và test input trong T03 `fb39375`, giữ nguyên nội dung mật khẩu.
- [x] Xác minh lỗi hiển thị và tương thích endpoint thật trên thiết bị.

### T04 — Offline boot
**Kiểm thử sau merge:** Đã merge PR #10 (`a2d5cb8`) & PR #36 (`ea6c9e3`); smoke cold-start Guest & offline→online trên Release `ad0847f` PASS.

**Vị trí:** `app/.../presentation/splash/SplashViewModel.kt`, `app/.../domain/activity/ObserveActivitySessionUseCase.kt`, `app/.../domain/profile/ObserveProfileSessionUseCase.kt`, `core/network/.../repository/SessionRepositoryImpl.kt`. **Phụ thuộc:** T01.
- [x] Tái hiện cold start offline với phiên cũ; bổ sung regression và sửa retry có giới hạn, không thay lỗi mạng bằng Guest (T04 `5bc51d9`).
- [x] User test trên nhánh T04: Activity/Profile offline→online không logout nhầm; xác nhận retry và reconnect trên bốn màn hình.
- [x] Smoke test tích hợp trên `main` (PR #36 `ea6c9e3` + PR #37 `ad0847f`): mở Home Guest nhiều lần liên tiếp & kiểm tra kịch bản mạng chậm PASS.

## Nhóm tra cứu — Cookie, phiên và lưu trữ

Knowledge: [kn_25](../knowledge/kn_25_lot_2_session_keystore.md). Merge T05→T06→T07, sau đó T08/T09; tránh cùng sửa migration/schema song song. Gate: migration và phiên không mất/khôi phục sai; test thiết bị/Backend B1 được xác nhận.

### T05 — Cookie scope
**Trạng thái:** Đã merge PR #11 (`c8d9463`) & kiểm chứng xuyên suốt qua PR #27 (`692f40a`), PR #37 (`ad0847f`): `:core:database:connectedDebugAndroidTest` (migration v1→v2) và nâng cấp phiên trên Live 4 PASS.

**Vị trí:** `core/common/.../cookie/CookieStore.kt`, `core/database/.../cookie/RoomCookieStore.kt`, `core/database/.../entity/CookieEntity.kt`, `core/network/.../cookie/PersistentCookieJar.kt`. **Phụ thuộc:** không.
- [x] Viết test cookie host-only/domain, path khác nhau cùng tên, Secure/HTTP, expires và xóa; xác định migration schema từ bản cũ.
- [x] Bảo toàn thuộc tính và chọn bằng quy tắc tương đương `Cookie.matches(url)`; test migration + vòng đời, không làm rơi phiên đang hợp lệ.

### T06 — Chống race phiên
**Vị trí:** `core/network/.../cookie/TokenAuthenticator.kt`, `CredentialLifecycle.kt`, `CredentialCookieInterceptors.kt`, `core/network/.../repository/SessionRepositoryImpl.kt`, `core/network/src/test/.../N44CookieRaceReproductionTest.kt`, `AuthAndHomeRaceRegressionTest.kt`. **Phụ thuộc:** T05.

**Trạng thái:** Đã merge PR #12 (`0938638`), PR #36 (`ea6c9e3`, fix `AutoStampedEpoch` & `RefreshErrorException`), và PR #37 (`ad0847f`, đồng bộ `ChangePasswordUseCase` với `session_version` backend).
- [x] Tái hiện các ca race N44 + race cold-start `Splash/Home` và `401/429` Guest (`AuthAndHomeRaceRegressionTest`) trong regression suite.
- [x] Thiết kế generation/epoch guard ở ranh giới ghi cookie và logout/đổi mật khẩu; 771/771 unit test & E2E trên Release `ad0847f` PASS.

### T07 — Keystore và migration cookie
**Vị trí:** `core/database/.../cookie/RoomCookieStore.kt`, `CookieEntity.kt`, `CookieDao.kt`, `CookieCipher.kt`. **Phụ thuộc:** T05–T06.
**Trạng thái:** Đã merge PR #27 (`ae18843`, commit `692f40a`). Mã hóa `AES-256-GCM` qua Android Keystore + `MIGRATION_2_3` + RAM cache, `RoomCookieStoreEncryptionTest` (4/4), Database Inspector trên Live 4 (`enc:v1:...`, `encrypted = 1`) và giữ phiên nâng cấp lên Release R8 PASS.
- [x] Chốt threat model, AES-GCM/Android Keystore, nonce và version; di chuyển cookie plaintext và fail-closed khi khóa mất/hỏng, không đưa key vào repo.
- [x] Viết test dữ liệu cũ→mới, logout, corruption, key invalidation; triển khai migration có transaction, không ghi secret vào log.

### T08 — Backup và restore
**Vị trí:** `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml`. **Phụ thuộc:** T07.
**Trạng thái:** Đã merge PR #28 (`c64b824`, commit `da0d209`); `BackupPolicyConfigTest` PASS và kiểm chứng trên Release `ad0847f` (Live 4, 16/12/2026) xác nhận `ALLOW_BACKUP=False`.
- [x] Tắt `allowBackup="false"` và loại trừ `myquizz.db`, `datastore/`, `sharedpref` ở cả `backup_rules.xml` & `data_extraction_rules.xml`, xác minh merged manifest/rules.
- [x] Xác minh `BackupPolicyConfigTest` và kiểm tra runtime flag `ALLOW_BACKUP=False` trên bản Release.

### T09 — Guest token C04
**Vị trí:** `core/datastore/.../GuestTokenCipher.kt`, `GuestIdentityStore.kt`, `core/network/.../dto/GameDtos.kt`, `api/GameApiService.kt`, `repository/GameSessionRepositoryImpl.kt`, `feature/lobby/.../JoinGameUseCase.kt`. **Phụ thuộc:** T07, B1.
**Trạng thái:** Đã merge PR #37 (`ad0847f`, đồng bộ Backend PR #25 `a06cc1c`).
- [x] Test join nhận `guestToken`, user-cookie ưu tiên; `/history`, `/summary`, `/my-answers` gửi `x-guest-token`; test hết hạn/thu hồi (`GAME_AUTH_REQUIRED`/`GAME_FORBIDDEN`), rotation/revoke và mã hóa Keystore AES-256-GCM (`GuestIdentityStoreEncryptionTest`, `JoinGameUseCaseGuestTokenTest`, `GameHistoryApiTest`).
- [x] Kiểm thử E2E trên Release `ad0847f`: chơi Guest, đóng/mở lại vào tab Hoạt động xem được lịch sử; OS chặn `run-as` trên Release.

## Nhóm tra cứu — Transport và bề mặt Android

Knowledge: [kn_26](../knowledge/kn_26_lot_3_transport_components.md). Gate: Dev/release tách biệt, TLS/Socket/Intent test đúng môi trường; T11 phụ thuộc B2.

### T10 — Dev/Production và HTTPS/WSS
**Vị trí:** `core/network/build.gradle.kts`, `core/network/.../di/NetworkModule.kt`, `socket/GameSocketClient.kt`, manifest/network security config theo variant. **Phụ thuộc:** không.
**Trạng thái:** Đã merge PR #21 (`f1dbd5d`), cài kiểm chứng Release `ad0847f` (`usesCleartextTraffic="false"`).
- [x] Xác định URL cho từng variant và API/public/upload/socket, tránh bí mật trong BuildConfig; production từ chối cleartext, Dev CA chỉ debug.
- [x] `TransportSecurityPolicyTest` xác nhận HTTP bị từ chối trên release stack, HTTPS/WSS hoạt động trên Release thật (`ad0847f`).

### T11 — Certificate pinning
**Vị trí:** `core/network/.../di/NetworkModule.kt`, `socket/GameSocketClient.kt`, cấu hình network security theo thiết kế T10. **Phụ thuộc:** T10, B2.
- [ ] Có SPKI hiện hành/dự phòng đã được chủ sở hữu xác nhận, chính sách rotation/release và host; xác định pinning trên API và Socket.IO, upload áp chính sách phù hợp host khác.
- [ ] Test CA hợp lệ/sai, pin đúng/sai, backup/rotation, WSS và debug override bằng endpoint test; đo latency so baseline. **BLOCKED (B2 — đã hoãn):** thiếu SPKI dự phòng và chính sách rotation từ Backend.

### T12 — Intent và App Link
**Vị trí:** `app/src/main/AndroidManifest.xml`, `app/src/main/java/android/kma/myquizzapp/MainActivity.kt`, `AppNavGraph.kt` và navigation reset/join/discover. **Phụ thuộc:** B3 cho domain verification.
**Trạng thái:** Đã merge PR #16 (`45f81aa`), PR #29 (`07dc8da`), PR #30 (`87dd305`), PR #36 (`ea6c9e3`). Backend đã deploy `/.well-known/assetlinks.json`; kiểm tra trên Live 4 (16/12/2026) xác nhận `dumpsys package domain-preferred-apps` trả `Status: always : 20000004a` và user đã test mở thẳng đúng màn trên Release `ad0847f`.
- [x] Test action, scheme, host, path theo hợp đồng thật (`/reset-password/link`, `/join`, `/discover`, `/quizzes/`, `/history/`, `/library`), token rỗng/độc hại/hết hạn, `launchMode="singleTask"` + gating rời `Splash`; xóa `intent.data` sau consume.
- [x] App Links `assetlinks.json` `Status: always` và mở link thật vào đúng màn trên Release `ad0847f` PASS.

### T13 — Permissions, components và chia sẻ URI
**Vị trí:** manifest app + merged manifest của dependencies, luồng Photo Picker/URI tại profile và quiz. **Phụ thuộc:** không.
**Trạng thái:** Đã merge PR #15 (`a9d9b9d`, commit `a9f5506`). Đã audit merged manifest debug/release (`processDebugMainManifest`/`processReleaseMainManifest`): không có quyền storage rộng; release chỉ export `MainActivity`, `RevocationBoundService` (guarded by `REVOCATION_NOTIFICATION`), `ProfileInstallReceiver` (guarded by `DUMP`); `PreviewActivity` chỉ nằm trong debug. Đã thêm allowlist chỉ nhận `content://` trước `ContentResolver.openInputStream` tại `AvatarImagePreparer` và `ImageCompressor` kèm unit test. `:app:testDebugUnitTest`, `:feature:quiz-manage:testDebugUnitTest`, lint PASS.
- [x] Liệt kê permission và exported component ở debug/release merged manifest, xác minh tính cần thiết; không thêm quyền lưu trữ tổng quát.
- [ ] Kiểm thử explicit Intent và URI grant/truy cập chéo app thực tế trên thiết bị với fixture an toàn (chưa chạy trên thiết bị).

## Nhóm tra cứu — Input ảnh, game và socket

Knowledge: [kn_27](../knowledge/kn_27_lot_4_upload_socket.md). Gate: file sai bị client từ chối trước presign/PUT, anti-cheat được đối chiếu Backend; socket không phá trận.

### T14 — Ảnh quiz
**Vị trí:** `feature/quiz-manage/.../domain/util/ImageCompressor.kt`, `domain/usecase/UploadImageUseCase.kt`, `core/common/.../ImageUploadValidation.kt`. **Phụ thuộc:** T03, T10; Backend B4.
**Trạng thái:** Đã merge PR #22 (`66c5f58`) & PR #26 (`3497830`); test thiết bị trên Live 4 chặn file giả 0 request PASS.
- [x] Test ảnh hợp lệ, rỗng/hỏng, MIME khác bytes, file giả và cuối nén >2 MiB kể cả tại quality tối thiểu; xác minh không gọi presign/PUT khi sai.
- [x] Kiểm tra kích thước bytes cuối, MIME/chữ ký 12-byte hợp lệ, decode an toàn và test thiết bị; không tuyên bố client thay server ownership B4.

### T15 — Ảnh avatar
**Vị trí:** `app/.../presentation/profile/AvatarImagePreparer.kt`, `core/common/.../ImageUploadValidation.kt` và use case update avatar. **Phụ thuộc:** T03, T10; Backend B4.
**Trạng thái:** Đã merge PR #23 (`e72b96c`) & PR #26 (`3497830`); test trên Live 4 chặn `demo_payload.jpg` & `demo_oversize_fake_3mb.jpg` 0 request PASS.
- [x] Test URI không đọc được, ảnh hỏng, MIME/signature sai, ảnh lớn, output JPEG vượt 2 MiB và giải phóng stream/bộ nhớ; kiểm tra không gọi upload khi lỗi.
- [x] Unit test và test thiết bị chặn ảnh giả/quá lớn 0 request PASS.

### T16 — Chống gian lận và môi trường
**Vị trí:** `core/network/.../socket/`, `feature/game-player/`, `feature/leaderboard/`. **Phụ thuộc:** B5.
- [x] Đối chiếu contract `showLeaderboard=never` 2 lớp: Backend PR #26 (`game.service.ts#L457-L463` trả `leaderboard: []`) và Android (`FinalResultViewModel` + unit test DTO/VM) PASS.
- [ ] Play Integrity / server attestation (BLOCKED B5 — đã hoãn phía Backend; chỉ ghi rõ giới hạn hệ thống).

### T17 — Lifecycle Socket.IO
**Vị trí:** `core/network/.../socket/GameSocketClient.kt`, DTO/API tra phòng, repository socket và lifecycle tiêu thụ; **phụ thuộc:** T01, T10, T16.
**Trạng thái:** Đã merge PR #24 (`64d70bb`, commit `9710a30`) & PR #36 (`ea6c9e3`); `GameSocketClientLifecycleTest` & E2E chơi trọn luồng trên Release PASS.
- [x] Sửa `BUG-ANDROID-01`, wire `answer:submit`/`game:next`, listener cleanup & reconnect (`GameSocketClientLifecycleTest`) PASS, E2E chơi đủ luồng trên Release PASS.
- [ ] Đo riêng độ trễ Socket ACK (`ms`, `N>=5`) có kiểm chứng điều kiện trên máy thật (NOT RUN / PARTIAL).

## Nhóm tra cứu — Hiệu năng, release và tổng hợp

Knowledge: [kn_28](../knowledge/kn_28_lot_5_performance_release.md). Gate: từng tối ưu chứng minh bằng đo hoặc kết luận không tối ưu; release/security/UAT và hai báo cáo có evidence và giới hạn.

### T18 — Coil và cache ảnh
**Vị trí:** `app/.../MyQuizzApplication.kt`, `core/ui/.../image/AppImageLoader.kt`. **Phụ thuộc:** T01.
**Trạng thái:** Đã merge PR #17 (`fc263fa`, commit `a1b4693`). Đợt đo Wi-Fi `N=5` trên Release `ad0847f` (16/12/2026): Run 1 `RX=2084.8 KB` (`TX=41.3 KB`, `PSS=110.9 MB`) → Runs 2–5 warm disk cache giảm còn `RX=26.3 / 24.8 / 21.6 / 21.5 KB` (**p50 `24.8 KB`**, mean `435.8 KB`, `PSS p50=95.9 MB`).
- [x] Khảo sát header/cache đĩa thực tế, cấu hình `ImageLoader`/cache và kiểm chứng warm-disk `N=5` + 1 mẫu cold-cache trên Release không sạc PASS.
- [ ] Lặp `N>=5` cold-cache sau khi xóa cache đĩa (PARTIAL: `pm trim-caches` trả `Broken pipe (32)` trên Release Android 11 chưa root, không thể xóa `image_cache` nếu không `pm clear`).

### T19 — Startup/Baseline Profile
**Vị trí:** startup `app/`, `app/proguard-rules.pro`. **Phụ thuộc:** T01, T04.
**Trạng thái:** Đã đo `N=5` trên `6e33d77` (`318 → 237 ms`, `-25,5%`) và đo lại trên Release ký thật `ad0847f` (16/12/2026): `verify` p50 `312 ms` → `speed-profile` (`baseline.prof` 5,4 KB) p50 **`244 ms`** (`-21,8%`), Warm p50 **`87 ms`**.
- [x] Benchmark startup cold/warm (`N=5`) `verify` vs `speed-profile` trên Release R8 PASS.
- [ ] Tự sinh custom Macrobenchmark Baseline Profile (BLOCKED thiết bị: Android 11 chưa root, yêu cầu API 33+).

### T20 — Giao diện và frame
**Vị trí:** Compose Home/Discover và màn hotspot thực tế, `core/ui/`. **Phụ thuộc:** T01.
**Trạng thái:** Đã merge PR #14 (`27e767e`, commit `2d545f4`). Đã phân tích trace before (`tools/output/t20-trace-20261128-183850-446`), sửa `RemoteImage.kt` (bỏ `BoxWithConstraints` sang `Box` + `Modifier.layout`), `HomeScreen.kt` (`contentType` + `remember(uiState.homeSections)`), `HomeSectionRow.kt` (`contentType`), thêm unit test `RemoteImagePlaceholderSizingTest`. Đã chạy `:core:ui:testDebugUnitTest`, `:feature:home:testDebugUnitTest`, `:core:ui:lintDebug`, `:feature:home:lintDebug`, `:app:assembleDebug` PASS và cài đè debug (`APK SHA-256: 9F1376ED...`) đo 5 lượt after + trace after trên Live 4 (Android 11); chi tiết và caveat (`High input latency` 548–586 vs 0–32, nhiệt độ 32,1°C vs 29,0°C) ghi tại [04_baseline_before.md](../optimization-report/04_baseline_before.md#t20--phân-tích-trace-tối-ưu-và-đo-after-28112026). Chưa đo bản release/profileable và chưa smoke visual trên mọi màn hình khác dùng `RemoteImage`.
- [x] Dùng cùng kịch bản scroll đo frame time/jank và xác định hotspot recomposition/layout qua system trace (`compose:lazy:prefetch:measure` 19–35,6 ms, `BoxWithConstraints` subcomposition, `Compose:deactivate` thiếu `contentType`); bổ sung unit test sizing trước khi bàn giao.
- [x] Chỉnh điểm nghẽn có bằng chứng và thu dữ liệu after 5 lượt + trace after (`Compose:recompose` trong measure 36→20, `Compose:deactivate` 89,55→38,81 ms, `outOfFrameExecutor` 63,52→27,38 ms, gián đoạn >30 ms 11→2; `gfxinfo` jank trung vị 8,98%→0,37% kèm caveat môi trường). **Đạt:** chờ user review, CI PR và smoke test xác nhận trước khi merge.

### T21 — Rò bộ nhớ
**Vị trí:** lifecycle Activity/Compose/socket, `GameSocketClient.kt`. **Phụ thuộc:** T01.
- [x] Đo RAM/PSS qua mở/đóng, xoay màn 4 lần + bg/fg trên Debug (`Activities: 1`, `PSS: 166,024 KB`) và Release `ad0847f` (16/12/2026: ổn định về `Activities: 1`, `ViewRootImpl: 1`, `TOTAL PSS: 119,738 KB`).
- [x] Sửa cleanup socket cũ và khóa bằng `GameSocketClientLifecycleTest` PASS.

### T22 — Release/R8/signing
**Vị trí:** `app/build.gradle.kts`, `app/proguard-rules.pro`, `.github/workflows/release.yml`. **Phụ thuộc:** T07–T15.
- [x] Build minified release (PR #31, PR #33 fix `Result<T>`), giảm `26,57 MB → 4,25 MB` (`-84,0%`), `ReleaseHardeningConfigTest` & smoke trên Live 4 PASS.
- [x] PR #35 cập nhật `release.yml` ký keystore thật qua GitHub Secrets (`MYQUIZZ_STORE_*`), xuất bản tag `latest`, UAT trên `ad0847f` (16/12/2026) PASS.

### T23 — Đo after và so sánh hiệu năng
**Vị trí:** theo [kịch bản đo](../optimization-report/03_benchmark_metrics_scenarios.md) và [04_baseline_before.md](../optimization-report/04_baseline_before.md). **Phụ thuộc:** T01, T04, T17–T21, T26–T27.
- [x] Đo lại đầy đủ T18–T21, T26–T27 (kể cả đợt Release ký thật `ad0847f` ngày 16/12/2026), lưu raw kèm giới hạn môi trường.
- [ ] Kiểm tra phần còn thiếu: Socket ACK latency `ms` (T17) & lặp `N>=5` cold-cache trim (T18) vẫn ở trạng thái PARTIAL/NOT RUN.

### T24 — Regression bảo mật và UAT
**Vị trí:** theo [kịch bản đo](../optimization-report/03_benchmark_metrics_scenarios.md) và [06_post_optimization_regression_audit.md](../optimization-report/06_post_optimization_regression_audit.md). **Phụ thuộc:** T02–T17, T22.
- [x] Chạy ma trận security & UAT trên Release ký thật `ad0847f` (16/12/2026): `DEBUGGABLE=False`, `ALLOW_BACKUP=False`, `run-as` bị chặn, `0/0` log nhạy cảm, App Links `always`, Guest `x-guest-token`, Google Sign-In, đổi mật khẩu, `771/771` unit test PASS.
- [x] Ghi minh bạch các mục hoãn (T11 pinning B2, Play Integrity B5).

### T25 — Báo cáo và minh chứng hai môn
**Vị trí:** báo cáo trong `docs/optimization-report/` và [kn_28](../knowledge/kn_28_lot_5_performance_release.md); **phụ thuộc:** T23–T24.
- [x] Lập bảng truy vết yêu cầu → task/commit/test/kết quả/Backend/giới hạn, đồng bộ `04_baseline_before.md`, `06_post_optimization_regression_audit.md` và `04_security_performance_plan.md`.
- [x] Phân tích trade-off bảo mật/hiệu năng, so before/after, chuẩn bị demo runbook và ghi rõ hạn chế.

### T26 — Phản hồi và lưu lượng REST
**Phụ thuộc:** T01, với baseline theo từng kịch bản phù hợp. Chọn một thao tác API có tần suất cao, đo request count, độ trễ và traffic trước/sau trên cùng mạng, backend, dataset và build; tìm call trùng/chờ thừa trước khi sửa. Chỉ cache/gộp request khi contract, quyền và thời hạn dữ liệu cho phép; không chia sẻ dữ liệu riêng giữa tài khoản. Unit/regression và smoke xác nhận chức năng; không sửa backend. Nếu không có cơ hội, ghi số đo và quyết định không đổi.

### T27 — Năng lượng phiên sử dụng
**Phụ thuộc:** T01, T17 cho kịch bản socket. Đo phiên có thời lượng, thao tác, độ sáng, mạng, pin và nhiệt kiểm soát trước/sau; phân biệt power trace/ước lượng với mức tiêu thụ toàn máy. Xác định nguyên nhân có bằng chứng trước khi giảm tải CPU/network/wakeups; không tự tắt socket hoặc đổi presence gây lỗi. Regression trò chơi và reconnect; thiếu công cụ hoặc kết quả nhiễu thì ghi BLOCKED/PARTIAL, không tự kết luận tiết kiệm pin.

## Ma trận bao phủ tiêu chí

| Tiêu chí đã đăng ký | Task / phụ thuộc |
|---|---|
| Keystore, refresh/phiên/logout; chuẩn bị sinh trắc/MFA | T05–T09, B1, T24–T25 |
| HTTPS, WSS, pinning, Dev/Production | T10–T11, B2, T24 |
| Permissions, Intent, Deep Link, chia sẻ file | T12–T13, B3, T24 |
| Input, ownership, kích thước, MIME, chữ ký ảnh trước upload | T03, T14–T15, B4, T24; quyền sở hữu tin cậy cần server |
| Anti-cheat, thời gian/quyền/đáp án, xác thực môi trường | T16–T17, B5, T24; thiếu backend phải báo |
| R8, ký, log, backup | T02, T08, T22, T24 |
| Startup, UI, latency, RAM, pin, traffic/API/Socket | T01, T04, T17–T21, T23, T26–T27 |
| CPU, RAM, FPS, pin, traffic, latency và security before/after | T01, T23–T25 |
| Cân bằng bảo mật/hiệu năng, hạn chế và báo cáo | T07, T11, T17–T19, T23–T25 |

## Review focus trước khi thực thi

- Phiên cũ đến sau login/logout, cookie cùng tên khác path → test T05–T06.
- Upgrade từ DB plaintext, mất khóa/restore → test T07–T08.
- TLS hợp lệ nhưng sai pin; upload host khác và WSS → test T10–T11.
- Intent explicit/path giả, URI grant quá rộng và ảnh giả bytes/vượt giới hạn → test T12–T15.
- ACK không chắc chắn, deadline/role/privacy và so sánh sai điều kiện → test T16–T17, T01/T23.

**Kết quả thực hiện:** xem bảng trạng thái và evidence từng task; T01–T06 đã merge nhưng một số gate còn PARTIAL hoặc chờ test. Các task còn lại không tự coi là PASS. Không ghi bí mật.
