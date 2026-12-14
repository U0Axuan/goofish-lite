# Goofish Lite 进度记录

更新时间：2026-12-14

## 当前阶段

0.2.0-alpha1 已作为 GitHub Pre-release 公开发布，APK 已上传。当前进入真机接口验证阶段。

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
- GitHub Actions 构建与自动预发布流程；自动计算并写入发布 APK 的 SHA-256。

## 构建与发布验收

- GitHub Actions Release Run：#15，结论 success。
- 单元测试：5 项通过，0 失败。
- Android Lint：0 错误、24 警告；主要包括目标 SDK 提示、依赖版本提示、缺少应用图标、Android 12+ 数据提取规则及未使用字符串资源。
- 公开预发布：v0.2.0-alpha1。
- 发布地址：https://github.com/U0Axuan/goofish-lite/releases/tag/v0.2.0-alpha1
- APK：Goofish-Lite-v0.2.0-alpha1-debug.apk，58,844,080 bytes。
- 发布 APK SHA-256：5eea03a934f4d0006281a71befe25f5caaf4b7b7b53e5be3878107a2d6c20705。
- 发布工作流：https://github.com/U0Axuan/goofish-lite/actions/runs/49230268773

## 尚未完成 / 风险

- 二维码登录、搜索和详情接口尚未在用户真机上验证；闲鱼非官方接口可能变化或触发安全验证。
- 当前远端收藏接口仅完成初步适配，尚未接入界面和验证。
- 消息会话、实时收发、发布商品和商品管理尚未接入。
- 当前交付为 Debug 测试包，未签名为正式发行版本。

## 下一步

1. 安装 0.2.0-alpha1，先测试二维码登录和登录态恢复。
2. 验证搜索、分页、详情和本机收藏；记录接口返回错误及设备信息，不要提交 Cookie 或二维码凭证。
3. 根据真机结果修复 API 参数和 JSON 字段映射。
4. 完成远端收藏同步，再推进消息会话与卖家商品管理。
5. 清理高优先级 Lint 警告，制作正式签名版本。

## 安全边界

不收集账号密码，不上传 Cookie，不自动处理验证码，不绕过平台风控。支付、退款和担保交易继续使用闲鱼官方 App。
