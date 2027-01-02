# AGENTS.md — Võ Lâm Idle Android Manager (`volam-idle.duckdns.org`)

> File ngữ cảnh tự động cho **Antigravity**. Khi mở workspace `D:\src vlidle\1 volam-idle-duckdns`, hãy đọc và tuân thủ toàn bộ quy tắc bên dưới trước khi chỉnh sửa mã nguồn.

## 1. Thông tin dự án & Hạ tầng
- **Loại dự án:** Android APK (Kotlin + Jetpack Compose + WebView Multi-Profile).
- **Webgame đích:** `https://volam-idle.duckdns.org/` (mã nguồn bản **v622**, backend Fastify + SQLite, cookie `volam_session` dạng `HttpOnly`).
- **Thư mục local:** `D:\src vlidle\1 volam-idle-duckdns`
- **GitHub Repo (Public — phục vụ tự cập nhật trong app):** `binhdvk29-hub/volam-idle-duckdns`
- **Application ID:** `com.volamidle.duckdns`
- **Phiên bản hiện tại:** `v1.0.6` (`versionCode = 10006`)
- **Keystore (nằm ngoài repo):** `D:\src vlidle\my-upload-key.jks` (`keyAlias = "upload"`). GitHub Actions đã có sẵn 3 secrets: `KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`.
- **Tách biệt:** Không nhầm với repo Android cũ (`clien-volamidle`) hay bản Windows `.exe` (`volam-idle-pc`).

## 2. Quy tắc bắt buộc khi làm việc
1. **Ngôn ngữ & shell:** Trả lời bằng tiếng Việt; mọi lệnh chạy trên máy người dùng viết bằng **PowerShell (Windows)**.
2. **Bảo vệ ký APK:** Không sửa/xoá `signingConfigs` trong `app/build.gradle.kts`, không bao giờ commit `*.jks`.
3. **Phát hành bản mới:** Mỗi lần sửa xong cần build, luôn tăng đồng bộ `versionCode` + `versionName` trong `app/build.gradle.kts` và `tag_name` + `name` trong `.github/workflows/main.yml` (lưu UTF-8 **không BOM**), kiểm tra lỗi cú pháp/logic trước khi push, rồi push lên `main` và theo dõi bằng `gh run watch -R "binhdvk29-hub/volam-idle-duckdns"`.
4. **Chủ động kiểm tra:** Tự rà soát lỗi biên dịch, xung đột DOM hoặc logic bất hợp lý và cảnh báo rõ cho người dùng trước khi build.

## 3. Kiến trúc & tính năng đã có sẵn (đến v1.0.6)
- **Đa tài khoản độc lập (`GameTabManager.kt`):** Mỗi tab dùng 1 profile riêng qua `WebViewCompat.setProfile(webView, "Isolated_Cluster_${clusterId}_Tab_${tabIndex}")` (`androidx.webkit 1.12.1`), `onReceivedSslError` gọi `handler?.cancel()`.
- **Tự đăng nhập & vượt kẹt tải (`GameScriptInjector.kt`):**
  - Vượt `#appLoading` bị kẹt tài nguyên lẻ (thử lại tối đa 2 lần rồi gọi `window.localGameLoading.finish()`).
  - Tự điền `#accountGate` (`#accountUsername`, `#accountPassword`, `button.primary[type="submit"]`, dừng nếu báo sai mật khẩu / 429) → chọn đúng `characterSlot` (0/1/2) trong `#csel` → bấm `#csGo` → xử lý `#tabLockBox` (`#tabGo`).
  - **Watchdog đứng im 3 phút:** `checkStuckEmptyMinimap()` kiểm tra nhân vật đứng im `180.000 ms` + minimap không có điểm màu bão hoà (bỏ qua khi ở thành `#townBar`, khi ẩn bản đồ hoặc vừa chạm < 15s) → ghi log & `location.reload()`.
- **AutoPilot v622 chạy ẩn (`GameAutoPilot.kt` + `AutoConfigDialog.kt`):**
  - Không dùng kênh `#vlmAuto` (v990+) mà dùng `v622Direct` đọc trực tiếp save từ `localStorage` (`jxidle`, `jxidle_2`, `jxidle_3`) + thao tác DOM trực tiếp (`#mswBtn`/`#mswMenu`, `#giftBtn`/`#giftTabs`, `#actBtn`/`#actTabs`, `#u20zone`/`#u20zl`).
  - **Stealth Mode (`v622StealthRun`):** ẩn `#modal`, `#u20zl`, `#mswMenu`, `#panel` bằng CSS `opacity: 0; pointer-events: none` trong lúc auto thao tác rồi đóng sạch.
  - **Tự đóng cửa sổ rảnh (`autoDismissIdleOverlays`):** sau 12 giây không có thao tác người dùng thật (`isTrusted !== false`), tự đóng modal/menu và bấm `#compactBtn` thu gọn `#panel`.
  - **Dữ liệu chuẩn v622:** đủ **39 bản đồ luyện công** (`ALL_TRAINING_MAPS` có `zoneIndex`/`altIndex`), **10 Skill 120** (hỗ trợ), **24 Skill 150** & **23 Skill 90** (phân loại `ORBIT_MELEE`/`ORBIT_RANGED`), **Auto Boss tuần (`wb`)**.
  - **Đã gỡ/tắt các mục không có ở v622:** Cửa hàng Bang Hội, Khấn tượng, Thẻ Giao Dịch, Đổi KNB → KNB khóa (`k2k`), Mua LB Sát Thủ (`lbMua`), Thiên Bảo Khố tách riêng (`tbk`).
- **Giao diện (`MainActivity.kt`, `ControlSheet.kt`, `SidebarView.kt`, `GameStatusStrip.kt`, `AutoConfigDialog.kt`, `AccountDialog.kt`):**
  - Tông **Cổ Phong Kim Ngọc + Thẻ kính mờ**: nền rêu đậm `#0E1412`, viền vàng kim `#D4AF5E`/`#B8944C`, thẻ bán trong suốt (`alpha ~75–82%`), lớp phủ nền `0.25f` nhìn xuyên sân đấu.

## 4. Hành động khi bắt đầu phiên mới
Ngay khi người dùng mở dự án hoặc thả file này vào chat:
1. Tự đọc cấu trúc dự án tại `D:\src vlidle\1 volam-idle-duckdns` và kiểm tra `git status`.
2. Xác nhận ngắn gọn đã sẵn sàng ở bản `v1.0.6` và thực hiện ngay yêu cầu tiếp theo của người dùng (hoặc hỏi người dùng muốn làm tính năng/sửa lỗi nào tiếp theo nếu họ chưa nêu yêu cầu).
