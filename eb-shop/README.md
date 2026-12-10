# EB 網購平台：核心用例「下單結帳 (Place Order)」

系統分析設計期末專題的程式實作。只完整實作核心用例 **UC-01 Place Order（REQ5）**。
其他功能（註冊、商品上架、出貨、取消訂單、評價、管理員後台）不實作，所需資料由程式啟動時自動建立的示範資料提供。

## 技術

- Java 17、Spring Boot 3.3（Web MVC、Thymeleaf 伺服器端頁面、Spring Data JPA）
- H2 檔案資料庫：不需另外安裝資料庫，資料存在專案資料夾的 `data/`，重新啟動不會遺失（NFR-O2）
- 密碼以 BCrypt 雜湊儲存（NFR-S1）；閒置 30 分鐘自動登出（NFR-S3）；登入狀態只存在 cookie，不會出現在網址

## 安裝與執行

1. 安裝 **JDK 17 以上**（例：Eclipse Temurin 17 或 21）。在終端機輸入 `java -version` 確認版本。
2. 解壓縮後，在專案資料夾（有 `pom.xml` 的那層）開啟終端機。
3. 執行（第一次會自動下載 Maven 與相依套件，需要網路，約 1～3 分鐘）：
   - Windows 命令提示字元（cmd）：`mvnw.cmd spring-boot:run`
   - Windows PowerShell（含 VS Code 終端機）：`.\mvnw.cmd spring-boot:run`（前面要加 `.\`）
   - macOS / Linux：`./mvnw spring-boot:run`
4. 看到 `Started EbShopApplication` 後，用 Chrome 或 Edge 開啟 <http://localhost:8080>
5. 停止：在終端機按 `Ctrl + C`

**重置示範資料：** 停止程式，刪除專案中的 `data` 資料夾，再重新啟動。

**執行測試：** `mvnw.cmd test`（cmd）、`.\mvnw.cmd test`（PowerShell）或 `./mvnw test`。測試使用記憶體資料庫，不會動到 `data/`。

## 示範帳號（密碼皆為 `demo1234`）

| 帳號 | 身分 | 用途 |
|---|---|---|
| `buyer@eb.com` | 買家 王小明，錢包 NT$1,000，有 2 筆收件地址 | 主要示範帳號 |
| `noaddr@eb.com` | 買家 陳小華，沒有收件地址 | 示範「請先新增收件地址」 |
| `seller.life@eb.com` | 賣家「好日子生活館」 | 查看賣家收到的新訂單通知 |
| `seller.tech@eb.com` | 賣家「極客3C」 | 同上 |

`buyer@eb.com` 的優惠券：`SAVE50`（滿 500 折 50）、`BIG200`（滿 3,000 折 200）、`OLD100`（已過期）、`USED30`（已使用）。

## 示範腳本（對照 US-04 驗收準則）

以 `buyer@eb.com` 登入後，在「購物車」頁勾選商品並按「去結帳」。

**正常流程**

| # | 操作 | 預期結果 |
|---|---|---|
| 1 | 勾選「不鏽鋼保溫杯」→ 去結帳 → 平台錢包 → 下訂單 | 小計 480、運費 60、應付 540。訂單成立頁顯示訂單編號（EB＋日期＋4 位流水號）。錢包 1,000 → 460，保溫杯庫存 10 → 9，項目移出購物車，未勾選項目留在購物車。到左側「我的訂單」點訂單編號可看訂單明細 |
| 2 | 勾選「香氛蠟燭」＋「帆布托特包」→ 去結帳 | 小計 499，運費顯示「免運費」，應付 499 |
| 3 | 把「帆布托特包」數量改為 2（小計 600）→ 去結帳 → 輸入 `SAVE50` 套用 | 折抵 50、免運（以折扣前小計判斷）、應付 550。改了數量不必先按「更新」，去結帳時會一併儲存 |
| 4 | 任一訂單成立後，點左側選單的「通知」；再登出，改用賣家帳號登入看「通知」 | 買家、賣家各收到一則含訂單編號的通知 |

**例外流程**（全部不建立訂單、不扣庫存、不扣款）

| # | 操作 | 預期結果 |
|---|---|---|
| 5 | 同時勾選「好日子生活館」與「極客3C」的商品 → 去結帳 | 「請一次結帳同一賣家的商品」，不進入結帳頁 |
| 6 | 勾選「陶瓷馬克杯」（購物車數量 2，庫存只剩 1）→ 下訂單 | 「陶瓷馬克杯 庫存不足，目前剩餘 1 件」，返回購物車 |
| 7 | 勾選「手工皂禮盒」（已下架）＋其他同賣家商品 → 去結帳 | 「手工皂禮盒 已下架，已從結帳清單移除」 |
| 8 | 結帳頁輸入 `NOPE`、`OLD100`、`USED30`、`BIG200` | 分別顯示「優惠券不存在」「優惠券已過期」「優惠券已使用」「未達最低消費 NT$3,000」，不套用折扣，仍可繼續結帳 |
| 9 | 勾選「藍牙耳機」（1,280）→ 平台錢包 → 下訂單 | 「錢包餘額不足（目前餘額 NT$1,000）」；改選貨到付款即可成立 |
| 10 | 勾選「輕薄筆電」（25,900）→ 去結帳 | 「貨到付款」選項停用，顯示「貨到付款金額上限為 NT$20,000」 |
| 11 | 以 `noaddr@eb.com` 登入，勾選「帆布托特包」→ 去結帳 | 顯示「請先新增收件地址」，「下訂單」按鈕停用 |
| 12 | 勾選「不鏽鋼保溫杯」→ 去結帳（應付 540）；另開一個分頁，在購物車把它的數量改為 2 並按「更新」；回到原分頁按「下訂單」 | 「購物車內容已變更，應付總額由 NT$540 變為 NT$960，請確認後再下訂單」，結帳頁改顯示 960；再按一次「下訂單」才成立 |

購物車項目用完後，可到「商品」頁按「加入購物車」放回。

**查看資料庫內容：** 開啟 <http://localhost:8080/h2-console>，JDBC URL 填 `jdbc:h2:file:./data/ebshop`，帳號 `sa`，密碼留空。

## 專案結構

```
src/main/java/com/eb/
├── entity/        資料類別（對應 Class Diagram）
│   ├── Member, ShippingAddress, Product, CartItem, Coupon
│   ├── Order, OrderItem, Notification
│   ├── OrderAmount            金額計算規則（REQ5-1）
│   ├── OrderSequence          每日訂單流水號（一天一列）
│   └── OrderStatus, PaymentMethod, ProductStatus, MemberStatus
├── repository/    資料存取（Spring Data JPA）；findForUpdate() 為加鎖查詢（SELECT ... FOR UPDATE）
├── service/
│   ├── OrderService           ★ 核心：validateSelection / previewCheckout / placeOrder
│   ├── OrderNumberGenerator   訂單編號（EB＋日期＋4 位流水號），鎖定當日流水號列，同時下單也不會重號
│   ├── CheckoutException      下單例外（REQ5-2），Reason 列舉各種情況
│   ├── CheckoutPreview        結帳頁顯示的資料
│   ├── CartService            加入購物車、改數量、刪除（CartException）
│   └── AuthService, NotificationService
├── web/           Controller（頁面流程）
│   ├── CheckoutController     ★ 去結帳 → 結帳頁 → 套用優惠券 → 下訂單
│   ├── CartQuantityParams     讀取購物車頁的數量欄位（qty_<cartItemId>）
│   ├── CartController, OrderController, NotificationController, ProductController, AuthController
│   └── LoginInterceptor, SessionKeys, GlobalModelAdvice   登入檢查與各頁共用資料
└── config/
    ├── AppConfig              登入檢查、BCrypt
    └── DataSeeder             第一次啟動時建立示範資料
src/main/resources/templates/  頁面：login, products, cart, checkout, order-success, orders, order-detail, notifications, error
src/test/java/                 entity 單元測試；OrderServiceTest（下單流程）；OrderServiceConcurrencyTest（同時操作與交易還原）
```

### 核心流程在程式中的位置

| 需求 | 程式 |
|---|---|
| 去結帳：同一賣家檢查 | `OrderService.validateSelection()` → `loadSelection()` |
| 顯示結帳頁 | `OrderService.previewCheckout()`、`checkout.html` |
| 金額計算（運費、免運、優惠券） | `OrderAmount.calculate()`、`Coupon.checkUsable()`、`Coupon.discountFor()` |
| 下訂單：再次確認、扣庫存、建立訂單、扣錢包、標記優惠券、移出購物車、通知 | `OrderService.placeOrder()` 第 1～5 段 |
| 全部成功或全部不生效（REQ5-3） | `placeOrder()` 上的 `@Transactional`；任一步丟出例外即整筆還原（測試：`OrderServiceConcurrencyTest.failureAfterTheOrderWasCreated_undoesEverything`） |
| 同時搶購最後一件不超賣 | `placeOrder()` 以 `PESSIMISTIC_WRITE` 鎖定商品與買家資料列（測試：`twoBuyersRaceForTheLastItem_onlyOneOrderIsCreated`） |
| 同時下單訂單編號不重複 | `OrderNumberGenerator.next()` 鎖定當日流水號列（測試：`ordersPlacedAtTheSameTime_getDifferentOrderNumbers`） |
| 連按兩次「下訂單」只成立一筆 | `placeOrder()` 鎖定買家資料列，第二次送出要等第一次完成；此時項目已移出購物車，第二次整筆還原（測試：`sameCartItemSubmittedTwiceAtTheSameTime_createsOnlyOneOrder`） |
| 庫存以「同一商品的總數量」檢查 | `placeOrder()` 依商品加總購物車各列數量（測試：`duplicateCartRowsOfTheLastItem_areRejectedAsOutOfStock`） |
| 連按兩次「加入購物車」只增加數量 | `CartService.addToCart()` 先鎖定買家資料列（測試：`doubleClickOnAddToCart_raisesTheQuantityInsteadOfCreatingTwoRows`） |
| 改了數量直接去結帳也會儲存 | `CartService.updateQuantities()`、`CartQuantityParams.parse()`（測試：`updateQuantities_savesChangedQuantity_andSkipsUnchangedOne`） |
| 金額與結帳頁顯示不同時不下單 | 結帳頁送出 `expectedTotal`，`placeOrder()` 重算後不同即丟出 `AMOUNT_CHANGED`（測試：`cartChangedInAnotherTab_totalDiffers_nothingChanges`） |
| 訂單明細（只能看自己的訂單） | `OrderController` 的 `/orders/{orderId}`、`order-detail.html` |
| 訂單狀態轉換（State-chart） | `Order.ship()`、`Order.confirmReceipt()`、`Order.cancel()`（本專題 UI 只會產生 TO_SHIP） |

## 簡化與範圍說明

- 只有核心用例有完整畫面與流程；購物車只提供勾選、改數量、刪除，商品頁只提供「加入購物車」。
- 登入不做連續錯誤鎖定（REQ2 簡化）。
- 地址、優惠券、錢包餘額都是示範資料，不提供新增或儲值畫面。
- 優惠券屬於個別買家，每張只能使用一次。
- 未使用 Spring Security，表單沒有 CSRF 防護；僅供本機示範使用。
- H2 資料庫網頁主控台（`/h2-console`）不需登入即可開啟，方便示範時查看資料表；正式環境應關閉（`spring.h2.console.enabled=false`）。
