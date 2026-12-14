# Goofish Lite 进度记录

更新时间：2026-12-14

## 当前阶段

0.4.0-beta1 首个公开公测版开发中。已完成应用内自升级功能、更新包校验、公测签名和 CI 发布流水线改造；等待 GitHub Actions 构建验证及公开预发布。

## 本轮已完成

### 应用内自升级
- 在「我的」页面加入自动/手动检查更新。
- 通过 GitHub Releases API 查询最新公测版本。
- 下载显示百分比进度，保存到应用缓存目录。
- 校验 GitHub Release SHA-256。
- 校验 APK 包名、版本号和签名证书，阻止错误包或不兼容签名覆盖。
- 使用 FileProvider 交给 Android 系统安装程序，支持原位覆盖升级。
- 首次安装需允许本应用安装未知来源应用；安装确认仍由 Android 系统完成。

### 发布身份
- 0.3.0-beta1 Debug 包 ID 为 `io.github.u0axuan.goofishlite.debug`。
- 0.4.0-beta1 公测包使用 `io.github.u0axuan.goofishlite`，可与旧 Debug 包并存，不要求先卸载旧版。
- 公测包采用持续复用的签名密钥缓存；CI 主分支每周维护缓存，Release 工作流复用同一密钥。
- 迁移到新包需要重新扫码登录一次；后续公测版同包名同签名覆盖升级，应用数据与登录态保留。

### 质量
- 新增 SemVer 比较单元测试。
- CI 增加签名 Release APK、Release Lint 和公测包 Artifact。

## 构建与发布状态

- 0.3.0-beta1 CI 和 GitHub Pre-release 已通过。
- 0.4.0-beta1 本地源代码已修改；尚未提交到 GitHub，等待 Actions 构建。
- 本地容器无法直接访问 GitHub 网络，构建和发布通过 GitHub Actions 验证。

## 风险与未完成

- 新增更新流程尚未完成真实设备安装测试；尤其需验证未知来源授权、签名匹配和覆盖升级，远端收藏、会话列表、双向文本消息。
- 从 0.3.0-beta1 Debug 包迁移到 0.4.0-beta1 公测包，新旧包并存，需要在新版重新登录一次。
- 公测签名使用 GitHub Actions 持久缓存，适用于当前公测流程；正式商店发布前必须改用受保护的正式签名密钥/安全凭据。
- 闲鱼远端收藏、IM、图片上传、发布和下架仍需真机验证。
- 商品编辑暂缓，需先完整读取 editDetail，防止全量覆盖丢失属性。

## 下一步

1. 将 0.4.0-beta1 源码和工作流提交到 main，等待 CI 构建。
2. 确认主分支缓存已创建，再创建 release/v0.4.0-beta1 分支触发签名公测构建。
3. 验证 Release APK 签名与包名，发布 GitHub Pre-release。
4. 在 Android 真机安装并测试检查更新、下载、校验和覆盖安装。
5. 发布 beta2 验证升级闭环，确认应用数据和登录态保留。

## 安全边界

不收集账号密码，不上传 Cookie，不自动处理验证码，不绕过平台风控。不要把 Cookie、二维码校验参数或 IM accessToken 发给任何人。支付、退款和担保交易继续使用官方 App。
