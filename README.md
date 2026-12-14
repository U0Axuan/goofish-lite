# Goofish Lite

独立运行的 Android 闲鱼轻客户端。当前版本为 **0.1.0-alpha1**，用于验证原生界面与本地交互；真实闲鱼登录、商品搜索、收藏同步和消息收发尚未接入。

## 产品边界

- Kotlin + Jetpack Compose 原生 Android 应用，最低 Android 11（API 30）。
- 单 APK，手机直连闲鱼服务；不依赖 NAS、电脑、Docker 或自建后端。
- 当前包含首页、搜索、收藏、消息、我的五个基础页面。
- 当前不采集账号密码或 Cookie，不展示伪造商品数据。
- 支付、退款、担保交易仍使用闲鱼官方 App。

## 源码与构建

源码压缩包以分段 Base64 文件存储，CI 会自动合并、解码、解压，再执行单元测试、Lint 和 Debug APK 构建。

本地获取源码：

```bash
cat source/goofish-lite-source.tar.gz.b64.part* | base64 --decode > /tmp/goofish-lite-source.tar.gz
tar -xzf /tmp/goofish-lite-source.tar.gz -C .
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

构建环境：JDK 17、Gradle 8.9、Android SDK Platform 35 / Build Tools 35.0.0。

GitHub Actions 构建成功后，会上传 `goofish-lite-debug-apk` Artifact，可在 Actions 对应运行记录中下载。

## 当前可测试范围

- 应用启动与五个底部页面切换。
- 首页搜索入口、分类入口。
- 搜索框输入和提交状态。
- “我的”页面登录说明弹窗。
- Cookie 解析与 MTop MD5 签名单元测试。

**注意：** 搜索提交目前只展示“接口尚未接入”提示，不会发起真实闲鱼请求。登录按钮也只是说明弹窗。

## 声明

本项目为非官方第三方项目，与闲鱼及阿里巴巴集团无关联。非官方接口可能变化或触发平台安全验证；不尝试绕过验证码、风控或访问限制。
