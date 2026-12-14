# Goofish Lite 进度记录

更新时间：2026-12-14

## 当前阶段

0.2.0-alpha1：买家核心功能已完成首轮代码接入，云端构建通过，等待真机验证闲鱼接口。

## 已完成

- 独立 Android APK，Kotlin + Jetpack Compose，最低 Android 11（API 30）。
- 二维码登录流程：生成二维码、轮询 NEW / SCANNED / CONFIRMED / CANCELED / EXPIRED 等状态。
- 登录 Cookie 使用 Android Keystore AES-GCM 加密后保存在本机；退出登录会清除本机凭证。
- MTop 请求签名、Cookie 更新、Token 失效重试和基础错误分类。
- 商品搜索：关键词、分页、综合/最新/价格排序。
- 商品详情：商品图片、价格、描述、卖家昵称、城市及已售数量字段映射。
- 本机收藏、浏览历史和搜索历史。
- 搜索结果、收藏页和商品详情的原生 Compose UI。
- 接口适配全部在 Android 端执行，不需要中间服务器。
- GitHub Actions 增加可编辑源码快照 Artifact，便于后续持续开发。

## 构建与测试

- GitHub Actions Run #13：2026-12-14，结论 success。
- 构建命令：:app:testDebugUnitTest、:app:lintDebug、:app:assembleDebug。
- 单元测试：5 项通过，0 失败。
- Android Lint：0 错误、24 警告；主要包括目标 SDK 提示、依赖版本提示、缺少应用图标、Android 12+ 数据提取规则及未使用字符串资源。
- Debug APK：58,844,080 bytes。
- APK SHA-256：7468bc058f46ae3b459a5987b0b796b19557ebcc9a90fcac810af60571f1b102。
- Actions Artifact ID：16724361141。

## 尚未完成 / 风险

- 二维码登录、搜索和详情接口尚未在用户真机上验证；闲鱼非官方接口可能变化或触发安全验证。
- 当前远端收藏接口仅完成初步适配，尚未接入界面和验证。
- 消息会话、实时收发、发布商品和商品管理尚未接入。
- 当前交付为 Debug 测试包，未签名发布。

## 下一步

1. 安装 0.2.0-alpha1，先测试二维码登录和登录态恢复。
2. 验证搜索、分页、详情和本机收藏；记录接口返回错误及设备信息，不要提交 Cookie 或二维码凭证。
3. 根据真机结果修复 API 参数和 JSON 字段映射。
4. 完成远端收藏同步，再推进消息会话与卖家商品管理。
5. 清理高优先级 Lint 警告，制作正式签名版本。

## 安全边界

不收集账号密码，不上传 Cookie，不自动处理验证码，不绕过平台风控。支付、退款和担保交易继续使用闲鱼官方 App。
