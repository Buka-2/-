# EB 網購平台

系統分析設計期末專題。核心用例為 **UC-01 Place Order（下單結帳，REQ5）**。

| 位置 | 內容 |
|---|---|
| [`01_需求描述與使用者故事.md`](01_需求描述與使用者故事.md) | 需求描述與使用者故事 |
| [`eb-shop/`](eb-shop/) | 核心用例的 Java 程式（Spring Boot） |
| [`eb-shop/README.md`](eb-shop/README.md) | 安裝與執行、示範帳號、示範腳本、程式與需求的對照 |

## 快速開始

需要 JDK 17 以上。在 `eb-shop` 資料夾執行：

- Windows PowerShell：`.\mvnw.cmd spring-boot:run`
- macOS / Linux：`./mvnw spring-boot:run`

啟動後開啟 <http://localhost:8080>，以 `buyer@eb.com`／`demo1234` 登入。詳細步驟見 [`eb-shop/README.md`](eb-shop/README.md)。
