# Caro Online Multiplayer

Dự án này là một trò chơi Caro online viết bằng Java Core, TCP Socket và Swing. Server quản lý toàn bộ trạng thái ván đấu để chặn gian lận, đồng thời lưu **tài khoản người chơi**, **bảng xếp hạng (Elo)** và **cửa hàng skin**. Client hiển thị giao diện đăng nhập/đăng ký, sảnh chờ, bàn cờ, chat và trạng thái lượt chơi theo thời gian thực.

## Tính năng chính

- Kiến trúc tách lớp `common`, `server`, `client`
- TCP socket đa luồng, ghép cặp 2 người chơi
- Handshake RSA, sau đó mã hóa AES và kiểm tra toàn vẹn bằng HMAC-SHA256
- **Đăng ký / đăng nhập có mật khẩu** (mật khẩu băm bằng PBKDF2-HMAC-SHA256 kèm salt, không lưu dạng rõ)
- **Tên hiển thị trong game** riêng, tách khỏi tên đăng nhập
- **Bảng xếp hạng** theo điểm Elo, mỗi người chơi mới có **điểm khởi điểm = 1000**
- **Hệ thống cửa hàng** skin quân X, quân O và bàn cờ; kiếm xu sau mỗi trận để mua và trang bị
- Tài khoản, điểm, xu, vật phẩm được **lưu bền trong SQL Server** (database `CaroOnline`), tự động **dự phòng sang XML** nếu không kết nối được CSDL
- Client Swing vẽ bàn cờ bằng custom painting, có hover, highlight nước cuối và đường thắng
- XML config cho host, port, kích thước bàn cờ, file lịch sử, file tài khoản và kết nối CSDL

## Tài khoản, bảng xếp hạng và cửa hàng

### Đăng ký & đăng nhập
- Tên đăng nhập hợp lệ theo regex `[A-Za-z0-9_]{3,16}` và phải là duy nhất.
- Mật khẩu tối thiểu 4 ký tự, được băm PBKDF2 (120.000 vòng) với salt ngẫu nhiên trước khi lưu.
- Mỗi tài khoản chỉ được đăng nhập ở một nơi tại một thời điểm.
- Đăng ký thành công sẽ tự động đăng nhập luôn.

### Điểm xếp hạng (Elo)
- Người chơi mới bắt đầu với **1000 điểm**.
- Sau mỗi trận, điểm hai bên được cập nhật theo công thức Elo (hệ số K = 32): người thắng tăng, người thua giảm; bỏ cuộc giữa trận bị tính là thua.
- Bảng xếp hạng hiển thị Top 20 theo điểm, kèm số trận thắng/thua và **hạng hiện tại của bạn**.

### Xu và cửa hàng
- Tài khoản mới có sẵn **300 xu**. Mỗi trận: thắng **+60**, hòa **+35**, thua **+20**.
- Cửa hàng có 3 nhóm skin: **quân X**, **quân O** và **bàn cờ**. Mua bằng xu rồi trang bị.
- Skin quân X/O và bàn cờ của hai người chơi được đồng bộ trên cả hai màn hình trong trận.
- Một số skin dùng **ảnh PNG tải từ internet** (bộ emoji Twemoji, giấy phép CC-BY 4.0) đặt trong `assets/skins/`; các skin còn lại được vẽ bằng Java2D. Nếu thiếu file ảnh, skin sẽ tự động vẽ lại bằng vector nên ứng dụng vẫn chạy bình thường khi offline.

## Cơ sở dữ liệu SQL Server (CaroOnline)

Server lưu tài khoản trong SQL Server, database **`CaroOnline`**, bảng `dbo.Accounts`.

**Thiết lập một lần** (cần SQL Server bật chế độ Mixed Mode authentication):

```bat
sqlcmd -S tcp:localhost,1433 -E -C -i sql\CaroOnline.sql
```

Script `sql/CaroOnline.sql` sẽ tạo database `CaroOnline`, bảng `Accounts`, và một login SQL `caro_app` (mật khẩu `Caro@2026!`, có quyền `db_owner` trên `CaroOnline`) để ứng dụng kết nối.

**Cấu hình kết nối** nằm trong `config/app-config.xml`, khối `<database>`:

```xml
<database>
  <storage>sql</storage>   <!-- "sql" hoặc "xml" -->
  <jdbcUrl>jdbc:sqlserver://localhost:1433;databaseName=CaroOnline;encrypt=true;trustServerCertificate=true</jdbcUrl>
  <user>caro_app</user>
  <password>Caro@2026!</password>
</database>
```

- Driver JDBC `lib/mssql-jdbc.jar` đã có sẵn và được nạp qua classpath trong `run-server.bat`.
- Nếu instance/cổng/mật khẩu của bạn khác, chỉ cần sửa khối `<database>` trên.
- Nếu server **không kết nối được** SQL Server lúc khởi động, nó sẽ in cảnh báo và **tự chuyển sang lưu trữ XML** (`data/accounts.xml`) để vẫn chạy được. Đặt `<storage>xml</storage>` nếu muốn dùng XML hẳn.
- Mật khẩu người chơi vẫn được băm PBKDF2 trước khi lưu — cột `PasswordHash`/`Salt` không chứa mật khẩu gốc.

## Cấu trúc thư mục

- `src/com/dmx/caro/common`: protocol, crypto (gồm `PasswordHasher`), model (gồm `PlayerProfile`), shop (`ShopCatalog`...), XML utility
- `src/com/dmx/caro/server`: server, client handler, room, `AccountStore` (interface) + `AccountRepository` (XML) + `SqlAccountStore` (SQL Server) + `AccountRules`, history repository
- `src/com/dmx/caro/client`: launcher, controller, network, model, view (gồm `SkinAssets` vẽ skin)
- `config/app-config.xml`: cấu hình server, game và kết nối CSDL
- `sql/CaroOnline.sql`: script tạo database `CaroOnline`, bảng `Accounts` và login `caro_app`
- `lib/mssql-jdbc.jar`: driver JDBC cho SQL Server (nạp qua classpath khi chạy server)
- `assets/skins/`: ảnh skin tải từ internet (dùng cho một số vật phẩm cửa hàng)
- `data/accounts.xml`: chỉ được tạo khi chạy ở chế độ dự phòng XML (không kết nối được SQL)
- `history/game-history.xml`: được tạo sau khi có trận đấu kết thúc
- `test/`: ba bộ kiểm thử headless cho luồng tài khoản/shop/ghép trận và dựng giao diện

## Yêu cầu

- Java 17 trở lên. Môi trường hiện tại đã có Java 25 LTS.
- SQL Server (đã thử nghiệm với SQL Server 2022) bật Mixed Mode authentication, để lưu tài khoản trong database `CaroOnline`. Không bắt buộc: nếu thiếu, server tự dùng XML.

## Cách chạy

1. Chạy server:

```bat
run-server.bat
```

2. Mở 2 cửa sổ client:

```bat
run-client.bat
```

3. Tại mỗi client: **Đăng ký** tài khoản mới (hoặc **Đăng nhập** nếu đã có), nhập tên hiển thị và mật khẩu.
4. Sau khi đăng nhập, bạn vào **Sảnh**: xem hồ sơ, bảng xếp hạng, mua/trang bị skin trong cửa hàng.
5. Bấm **Tìm trận**. Khi đủ 2 người, server tự động ghép cặp và bắt đầu trận.
6. Kết thúc trận: bấm **Tìm trận mới** để chơi tiếp hoặc **Về sảnh** để quay lại.

## Kiểm thử

Ba bộ kiểm thử headless trong thư mục `test/` xác minh toàn bộ luồng mới mà không cần thao tác GUI:

- `ProtocolSmokeTest`: đăng ký/đăng nhập, bảng xếp hạng, mua + trang bị skin, ghép trận và tính điểm Elo (qua socket trực tiếp, dữ liệu ghi vào SQL Server).
- `ClientStackTest`: kiểm tra tầng mạng phía client (`ClientConnection` + vòng đọc bất đồng bộ + callback) mà giao diện dựa vào.
- `UiSmokeTest`: dựng và vẽ toàn bộ màn hình Swing (sảnh, cửa hàng, bảng xếp hạng, bàn cờ) — không cần server.

Chạy nhanh (tự khởi động và dừng một server tạm):

```bat
run-test.bat
```

Hoặc chạy thủ công khi server đang bật:

```bat
javac -encoding UTF-8 -cp out -d out_test test\ProtocolSmokeTest.java test\ClientStackTest.java test\UiSmokeTest.java
java -cp "out;out_test" UiSmokeTest
java -cp "out;out_test" ProtocolSmokeTest
java -cp "out;out_test" ClientStackTest
```

## Giao thức tổng quan

- `HELLO` -> client mở kết nối
- `SERVER_HELLO` -> server gửi public key RSA và cấu hình
- `KEY_EXCHANGE` -> client gửi AES/HMAC đã mã hóa bằng RSA
- `KEY_ACK` -> server xác nhận kênh bảo mật
- `REGISTER` / `REGISTER_RESULT` -> đăng ký tài khoản (kết quả kèm hồ sơ)
- `LOGIN` / `LOGIN_RESULT` -> đăng nhập (kết quả kèm hồ sơ)
- `PROFILE_UPDATE` -> server đẩy hồ sơ mới (sau trận, mua hàng, trang bị)
- `FIND_MATCH` -> client xin vào hàng chờ ghép trận
- `LEADERBOARD` / `LEADERBOARD_RESULT` -> yêu cầu và nhận bảng xếp hạng
- `SHOP_BUY` / `SHOP_BUY_RESULT` -> mua vật phẩm
- `EQUIP` / `EQUIP_RESULT` -> trang bị vật phẩm
- `MATCH_FOUND` -> đã ghép trận (kèm skin X/O và điểm đối thủ)
- `MOVE`, `CHAT`, `GAME_STATE`, `GAME_OVER`, `REMATCH`, `HEARTBEAT`, `ERROR`

Sau handshake, tất cả packet đều đi qua `SecureChannel` (mã hóa AES + HMAC).

## Lưu trữ

- **SQL Server** (mặc định): database `CaroOnline`, bảng `dbo.Accounts` — mỗi dòng lưu tên đăng nhập, tên hiển thị, **salt + hash mật khẩu** (không có mật khẩu rõ), điểm, xu, thắng/thua/hòa, danh sách vật phẩm sở hữu và skin đang trang bị.
- `data/accounts.xml`: cùng dữ liệu trên dạng XML, **chỉ dùng khi dự phòng** (server không kết nối được SQL Server) hoặc khi đặt `<storage>xml</storage>`.
- `history/game-history.xml`: lưu lịch sử nước đi của các ván đã kết thúc.

## Lưu ý

- Mật khẩu chỉ được lưu dưới dạng băm PBKDF2 + salt; server không bao giờ lưu hay log mật khẩu gốc.
- GUI được cập nhật trên EDT thông qua `SwingUtilities.invokeLater`.
- Điểm, xu và vật phẩm được lưu ngay sau mỗi thay đổi nên không mất khi khởi động lại server.
