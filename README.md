# Goofish Lite

独立运行的 Android 闲鱼轻客户端。当前开发版本 **0.4.0-beta1**，首个公开公测版。

## 产品边界
- Kotlin + Jetpack Compose 原生 Android 应用，最低 Android 11（API 30）。
- 单 APK，手机直接访问闲鱼服务；不依赖 NAS、电脑、Docker 或自建后端。
- 登录凭证通过 Android Keystore AES-GCM 加密保存在本机，不上传到 Goofish Lite 自有服务器。
- 不采集账号密码；二维码登录由用户在闲鱼官方 App 内确认。
- 支付、退款、担保交易继续使用闲鱼官方 App。

## MVP 功能

| 功能 | 当前状态 |
|---|---|
| 闲鱼二维码登录、登录态恢复 | 已接入；此前版本已完成真机登录验证 |
| 商品搜索、分页、综合/最新/价格排序 | 已接入 |
| 商品详情、图片、价格、卖家信息 | 已接入 |
| 本机收藏、浏览历史、搜索历史 | 已接入 |
| 闲鱼账号远端收藏同步 | 已接入；需要公测用户回归 |
| 消息会话列表、聊天记录、文本发送 | 已接入 WebSocket/IM 协议；需要公测用户回归 |
| 商品详情联系卖家 | 已接入 |
| 我的在售商品列表 | 已接入 |
| 发布闲置、图片上传、发布地址解析 | 已接入；提交前二次确认，需要公测用户回归 |
| 商品下架 | 已接入；逐条确认，需要公测用户回归 |
| 商品编辑 | 尚未接入，后续迭代 |
| 应用内检查更新、下载进度、SHA-256 与签名校验、系统覆盖安装 | 0.4.0-beta1 新增 |

## 应用自升级
- 在「我的 → 版本与更新」中自动检查，也可以手动检查 GitHub 最新公测版。
- 应用内下载 APK，显示进度；下载完成后校验 GitHub Release 提供的 SHA-256。
- 安装前再校验 APK 包名、版本号和签名证书，避免安装错误或被替换的安装包。
- 通过 Android 系统安装程序覆盖升级。首次需要允许 Goofish Lite 安装未知应用；每次安装仍需用户确认，这是 Android 系统安全机制，不支持静默安装。
- 后续公测版沿用同一个应用 ID 和公测签名，正常情况下可直接覆盖升级，保留应用数据和登录状态。

### 从 0.3.0-beta1 迁移
0.3.0-beta1 是 CI Debug 包，应用 ID 为 `io.github.u0axuan.goofishlite.debug`。0.4.0-beta1 首个公开公测包使用正式应用 ID `io.github.u0axuan.goofishlite`，因此会与旧 Debug 包并存，不需要卸载旧版。两者应用数据相互独立，需要在新公测版中重新扫码登录。确认新版本正常后，再自行卸载旧 Debug 包即可。

## 测试版说明
0.4.0-beta1 是首个公开公测版，不是稳定版。远端收藏、消息收发、图片上传、发布和下架等接口仍需在真实账号和设备上验证。非官方接口可能变化、限流或触发安全验证。遇到验证码、设备校验或风控时，请在官方闲鱼 App 中完成，不要连续重试。

## 源码与构建
源码压缩包以分段 Base64 文件存储，GitHub Actions 会自动恢复源码并执行单元测试、Lint、Debug APK 和签名公测 APK 构建。

本地获取源码：

~~~bash
cat source/bundle/part* | base64 --decode > /tmp/goofish-lite-source.tar.gz
tar -xzf /tmp/goofish-lite-source.tar.gz -C .
for patch in source/patch source/patch2 source/patch3 source/patch4 source/patch5 source/patch6 source/patch7 source/patch8; do
  if compgen -G "$patch/part*" > /dev/null; then
    cat "$patch"/part* | base64 --decode | xz -dc | tar -xf - -C .
  fi
done
cat source/patch9/part* | base64 --decode | xz -dc | patch -p1 --batch --forward
gradle :app:testDebugUnitTest :app:lintDebug :app:lintRelease :app:assembleRelease
~~~

构建环境：JDK 17、Gradle 8.9、Android SDK Platform 35 / Build Tools 35.0.0。

## 声明
本项目为非官方第三方项目，与闲鱼及阿里巴巴集团无关联。请遵守闲鱼服务条款和适用法律法规。不要向他人分享账号 Cookie、二维码登录凭证或设备验证信息。
