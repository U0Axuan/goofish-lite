# Goofish Lite 任务台账

## P0：买家核心闭环
- [x] Kotlin + Jetpack Compose 独立 Android 工程
- [x] 二维码登录与本机加密保存凭证
- [x] MTop 签名、Cookie 更新和错误分类
- [x] 首页个性化推荐 Feed、分页、下拉刷新（待真机回归）
- [x] 商品搜索、分页、综合/最新/价格排序、价格/时间/个人闲置/包邮筛选
- [x] 商品详情、图片、价格和卖家信息
- [x] 本机收藏、浏览历史、搜索历史
- [x] 闲鱼远端收藏列表与分页
- [x] 商品详情联系卖家
- [x] IM 登录令牌、WebSocket 注册与同步初始化
- [x] 会话列表、聊天历史、文本消息发送
- [x] MessagePack 推送解码
- [x] 消息未读总数与导航角标、会话下拉刷新

## P1：卖家核心闭环
- [x] 我的在售商品列表与分页
- [x] 商品图片选择与压缩、闲鱼图片上传
- [x] 发布分类/属性推荐、地址解析
- [x] 发布闲置（提交前二次确认）
- [x] 单条商品下架（提交前二次确认）
- [x] 编辑商品：读取 editDetail 并保留原始 DTO，只开放标题/描述/售价编辑（待真实商品回归）
- [x] 发布表单文字草稿本机自动保存

## P2：Android 体验与公测质量
- [x] Material 3 / Material 3 Expressive 主题、动态色和深浅色
- [x] 手机底部导航、宽屏 Navigation Rail
- [x] Edge-to-edge、键盘 Insets 适配
- [x] 首页/搜索 Lazy Staggered Grid 与商品卡片
- [x] Material 3 SearchBar 与搜索历史清理
- [x] GitHub Actions 自动恢复源码、单元测试、Lint 和 APK 构建
- [x] 0.3.0-beta1 MVP 公开预发布
- [x] 应用内版本检查、下载进度、SHA-256 校验
- [x] APK 包名、版本号和签名证书校验
- [x] Android 系统安装程序覆盖升级
- [x] 独立正式应用 ID，与旧 Debug 包并存迁移
- [x] 稳定公测签名与 Release APK 构建流水线
- [x] 0.4.0-beta1 首个公开公测版已发布（GitHub Pre-release）
- [ ] 0.4.0-beta1 → 0.5.0-beta1 真机覆盖升级并保留登录状态
- [ ] 真机验证首页 Feed、商品编辑、远端收藏、消息、图片上传、发布和下架
- [ ] Android 11 / 15 / 16 回归
- [ ] 0.5.0-beta1 CI、Release Lint、签名 APK 构建
- [ ] 正式商店发行签名与稳定版发布

## 明确不做
- NAS / Docker / 自建服务端
- 依赖电脑或其他设备配对
- 内嵌完整闲鱼网页作为主客户端
- 自动破解验证码、绕过风控或批量采集
- 广告、直播、社区和卖家自动化 ERP
- 自行处理支付、退款、担保交易
