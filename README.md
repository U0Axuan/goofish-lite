# Goofish Lite

独立运行的非官方 Android 闲鱼轻客户端。当前发行目标 **0.11.0**。[下载正式版](https://github.com/U0Axuan/goofish-lite/releases/latest)

## 搜索、收藏与提醒交互优化

- 搜索中可以直接修改关键词或点「停止」，旧请求不再覆盖新结果。提交搜索后收起键盘。
- 在收藏列表点心形取消本机收藏后，可点「撤销」恢复原位置。浏览历史和对比管理返回后保留筛选。
- 提醒中心支持未读、降价和上新筛选。查看商品自动标为已读，也可以一次标记全部。收到新提醒后列表自动更新。旧版提醒首次显示为未读。
- 系统返回键可停止搜索或重置收藏筛选，在其他主页面返回首页。
## 提醒中心与收藏降价监测

- 登录后在「我的」开启订阅提醒。可另外开启本机收藏降价监测，默认关闭。需允许系统通知。
- 每小时按系统调度轮查一组订阅首页结果，开启降价监测后每轮再检查一件本机收藏。收藏越多，轮查周期越长。
- 单件通知打开商品详情，多件通知打开提醒中心。在搜索、收藏和我的页面右上角也能查看最近 100 件商品，每件保留最近一次提醒。
- 比较详情挂牌价与上次有效记录，首次以收藏价为参考。多规格商品请核对具体选项。后台调度、网络及登录状态会影响送达。
- 关闭订阅提醒或退出账号会清空提醒记录，手动清空不会删除收藏和订阅条件。

## 本机收藏找降价

- 在「收藏 → 本机收藏」搜索商品名、卖家或地区，可叠加「只看降价」。
- 支持按收藏时间、价格从低到高、降价金额从大到小排序。无结果时可一键重置。
- 打开详情时记录有效挂牌价，按最近两次不同的挂牌价比较。没有详情记录时沿用收藏时的展示价。多规格商品请核对具体选项。
- 默认使用本机记录，不代表实时售价或成交价。
## 产品边界
- Kotlin + Jetpack Compose 原生 Android 应用，最低 Android 11（API 30），目标 Android 17（API 37.1）。
- 单 APK，手机直接访问闲鱼服务；不依赖 NAS、电脑、Docker 或自建后端。
- 登录凭证通过 Android Keystore AES-GCM 加密保存在本机，不上传到 Goofish Lite 自有服务器。
- 不采集账号密码；二维码登录由用户在闲鱼官方 App 内确认。
- 支付、退款、担保交易继续使用闲鱼官方 App。

## MVP 功能

| 功能 | 当前状态 |
|---|---|
| 闲鱼二维码登录、登录态恢复 | 已接入；此前版本已完成真机登录验证 |
| 首页个性化商品推荐 Feed | 新增；闲鱼推荐接口、下拉刷新、分页和商品去重，需真实账号回归 |
| 商品搜索、分页、综合/最新/价格排序 | 已接入；本版升级 Material 3 SearchBar，并增加价格、发布时间、个人闲置和包邮筛选 |
| 商品详情、图片、价格、卖家信息 | 已接入 |
| 本机收藏、浏览历史、搜索历史 | 已接入 |
| 闲鱼账号远端收藏同步 | 已接入；需要公测用户回归 |
| 消息会话列表、聊天记录、文本发送 | 已接入 WebSocket/IM 协议；本版增加未读角标和下拉刷新，需公测回归 |
| 商品详情联系卖家 | 已接入 |
| 我的在售商品列表 | 已接入；本版增加分页 |
| 发布闲置、图片上传、发布地址解析 | 已接入；本版增加本机文字草稿自动保存，提交前二次确认 |
| 商品下架 | 已接入；逐条确认，需要公测用户回归 |
| 商品编辑 | 新增标题、描述和售价编辑；从 editDetail 读取原始 DTO 并保留其他字段，需测试商品回归 |
| 应用内检查更新、下载进度、SHA-256 与签名校验、系统覆盖安装 | 已接入；0.5.0-beta1 沿用相同应用 ID 和公测签名 |

## Android 原生体验

- Material 3 / Material 3 Expressive 主题、动态色和深浅色模式。
- 手机底部 Navigation Bar，宽屏 Navigation Rail。
- Edge-to-edge、系统 Insets 和键盘 adjustResize 适配。
- 首页和搜索采用 Lazy Staggered Grid 商品流。
- Compose BOM 2026.12.00、Kotlin 2.5.0、AGP 9.3.1、Gradle 9.5.0、Android SDK 37.1。

## 应用自升级
- 在「我的 → 版本与更新」中自动检查，也可以手动检查 GitHub 最新正式版。
- 应用内下载 APK，显示进度；下载完成后校验 GitHub Release 提供的 SHA-256。
- 安装前再校验 APK 包名、版本号和签名证书，避免安装错误或被替换的安装包。
- 通过 Android 系统安装程序覆盖升级。首次需要允许 Goofish Lite 安装未知应用；每次安装仍需用户确认，这是 Android 系统安全机制，不支持静默安装。
- 正式发行及后续版本沿用同一个应用 ID 和现有签名，正常情况下可直接覆盖升级，保留应用数据和登录状态。

### 从 0.3.0-beta1 迁移
0.3.0-beta1 是 CI Debug 包，应用 ID 为 `io.github.u0axuan.goofishlite.debug`。0.4.0-beta1 首个公开公测包使用正式应用 ID `io.github.u0axuan.goofishlite`，因此会与旧 Debug 包并存，不需要卸载旧版。两者应用数据相互独立，需要在新公测版中重新扫码登录。确认新版本正常后，再自行卸载旧 Debug 包即可。0.5.0-beta1 沿用 0.4.0-beta1 的正式应用 ID 和公测签名，可直接覆盖升级。

## 正式发行与已知限制
v0.11.0 是 GitHub 正式发行目标；正式版默认仅接收正式更新，公测版可覆盖升级。首页 Feed、商品编辑、远端收藏、消息收发、图片上传、发布和下架等非公开接口仍需在真实账号和设备上验证。非官方接口可能变化、限流或触发安全验证。遇到验证码、设备校验或风控时，请在官方闲鱼 App 中完成，不要连续重试。

## 许可与构建

Copyright © 2026 U0Axuan 及各自贡献者。

自 v0.8.1 起，本项目原创内容采用 [CC BY-NC-SA 4.0 国际许可](https://creativecommons.org/licenses/by-nc-sa/4.0/deed.zh-hans)（署名－非商业性使用－相同方式共享）。[许可全文](LICENSE) · [第三方声明](THIRD_PARTY_NOTICES.md)

仅限非商业使用。分享时须按许可要求署名、提供许可信息并注明修改。分享改编作品时须使用相同或许可允许的兼容许可。协议不要求公开私人修改，也不强制随 APK 提供源码。Creative Commons [不推荐将 CC 许可用于软件](https://creativecommons.org/faq/#can-i-apply-a-creative-commons-license-to-software)。第三方组件适用各自的许可，历史版本保留其随附许可。

从 0.8.0 起，直接检出仓库即可编译，app/src 为当前源代码。source 仅保留早期版本的构建档案，不参与编译。请勿把签名密钥或用户数据放入仓库。

使用 JDK 17、Gradle 9.5.0、Android SDK Platform 37.1 和 Build Tools 36.0.0。

~~~bash
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
gradle :app:connectedDebugAndroidTest
~~~

安装包在 app/build/outputs/apk/debug/。自编译发行版需通过 GOOFISH_BETA_KEYSTORE、GOOFISH_BETA_STORE_PASSWORD、GOOFISH_BETA_KEY_ALIAS、GOOFISH_BETA_KEY_PASSWORD 提供自己的签名，无法直接覆盖原版。原项目发布流程优先读取受保护的 GOOFISH_SIGNING_KEY_BASE64，原证书指纹检查保持启用。
