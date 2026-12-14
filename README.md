# Goofish Lite

独立运行的 Android 闲鱼轻客户端。当前开发版本 **0.2.0-alpha1**，目标是为个人日常买卖闲置提供轻量原生入口。

## 产品边界

- Kotlin + Jetpack Compose 原生 Android 应用，最低 Android 11（API 30）。
- 单 APK，手机直接访问闲鱼服务；不依赖 NAS、电脑、Docker 或自建后端。
- 当前实现：二维码登录流程、MTop 请求签名、商品搜索、商品详情、本机收藏、搜索历史和浏览历史。
- 登录凭证使用 Android Keystore 的 AES-GCM 加密后保存在本机，不上传到 Goofish Lite 服务器。
- 当前不采集账号密码，不要求用户复制或粘贴 Cookie。
- 支付、退款、担保交易仍使用闲鱼官方 App。

## 当前功能状态

| 功能 | 状态 |
|---|---|
| 闲鱼二维码登录 | 已实现协议流程，待真机验证接口可用性 |
| 登录态加密保存与退出 | 已实现 |
| 关键词商品搜索、分页、排序 | 已实现，待真机验证 |
| 商品详情、图片、卖家信息 | 已实现，待真机验证 |
| 本机收藏、浏览历史、搜索历史 | 已实现 |
| 闲鱼远端收藏同步 | API 适配已写，尚未接入界面和验证 |
| 消息会话与实时收发 | 下一阶段 |
| 发布、编辑、下架商品 | 下一阶段 |

闲鱼相关接口属于非官方协议适配，接口、签名要求和安全策略可能变化。遇到验证码、风控或登录失效时，应用会提示用户，不尝试绕过验证。

## 源码与构建

源码压缩包以分段 Base64 文件存储，GitHub Actions 会自动恢复源码并执行单元测试、Lint 和 Debug APK 构建。

本地获取源码：

```bash
cat source/bundle/part* | base64 --decode > /tmp/goofish-lite-source.tar.gz
tar -xzf /tmp/goofish-lite-source.tar.gz -C .
cat source/patch/part* | base64 --decode | xz -dc | tar -xf - -C .
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

构建环境：JDK 17、Gradle 8.9、Android SDK Platform 35 / Build Tools 35.0.0。

GitHub Actions 成功后会上传 Debug APK 和可编辑源码快照 Artifact。

## 声明

本项目为非官方第三方项目，与闲鱼及阿里巴巴集团无关联。请遵守闲鱼服务条款和适用法律法规。不要向他人分享账号 Cookie、二维码登录凭证或设备验证信息。
