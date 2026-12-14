# Goofish Lite 任务台账

## P0：独立 Android 技术验证
- [x] Kotlin + Jetpack Compose 独立 Android 工程
- [x] 首页、搜索、收藏、消息、我的五个基础页面
- [x] Cookie 解析与 MTop MD5 签名工具
- [x] GitHub Actions 云端构建
- [x] 单元测试通过
- [x] Android Lint 通过
- [x] Debug APK 构建并上传 Artifact
- [ ] Android 11+ 真机安装、启动和页面切换验证
- [ ] 验证搜索框输入与空结果状态
- [ ] 评估闲鱼二维码登录、Token 更新及风控边界
- [ ] 验证 MTop 商品搜索和分页

## P1：日常买家 MVP
- [ ] 安全二维码登录
- [ ] 真实商品搜索、详情和图片展示
- [ ] 本地收藏、搜索历史和浏览历史

## P2：日常卖家能力
- [ ] 我的商品列表
- [ ] 商品发布与编辑（接口验证通过后）
- [ ] IM 会话与消息收发

## P3：质量与发布
- [ ] Android 11 / 15 / 16 设备回归
- [ ] 大字体、暗色模式、TalkBack 检查
- [ ] 签名 APK、SHA-256 和 GitHub Release

## 明确不做
- NAS / Docker / 自建服务端
- 依赖电脑或其他设备配对
- 内嵌完整闲鱼网页作为主客户端
- 广告、直播、社区和卖家自动化 ERP
- 自行处理支付、退款、担保交易
