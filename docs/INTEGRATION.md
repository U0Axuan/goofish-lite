# 闲鱼接口接入说明

## 当前技术路径

Goofish Lite 是独立 Android 客户端。登录、商品、收藏、消息和发布请求均由 Android 设备直接发起，不经过 Goofish Lite 自有服务器。

| 能力 | 接口/通道 | 说明 |
|---|---|---|
| 二维码生成与轮询 | passport.goofish.com/newlogin/qrcode/* | 登录确认由用户在官方闲鱼 App 完成 |
| 首页推荐 | mtop.taobao.idlehome.home.webpc.feed | 个性化 Feed，pageNumber/pageSize/itemId 分页 |
| 商品搜索 | mtop.taobao.idlemtopsearch.pc.search | 关键词、分页、排序、价格区间、发布时间、个人闲置、包邮 |
| 商品编辑详情 | mtop.idle.pc.idleitem.editDetail | 获取完整商品编辑 DTO |
| 商品编辑提交 | mtop.idle.pc.idleitem.edit | 只修改标题/描述/售价，其余 DTO 字段保留 |
| 商品详情 | mtop.taobao.idle.pc.detail | 商品和卖家信息 |
| 用户信息 | mtop.idle.web.user.page.nav / mtop.idle.web.user.page.head | 当前账号资料和用户 ID |
| 账号收藏 | mtop.taobao.idle.web.favor.item.list | 分页读取远端收藏 |
| 我的商品 | mtop.idle.web.xyh.item.list | 读取账号商品列表 |
| IM 登录令牌 | mtop.taobao.idlemessage.pc.login.token | 获取消息服务短期 accessToken |
| IM 会话/消息 | wss://wss-goofish.dingtalk.com/ | 注册、同步、历史、建会话和文本发送 |
| 图片上传 | stream-upload.goofish.com/api/upload.api | 商品图片 multipart 上传 |
| 发布分类推荐 | mtop.taobao.idle.kgraph.property.recommend | 根据标题和图片推荐分类/属性 |
| 发布地址 | mtop.taobao.idle.local.poi.get | 使用用户授权的设备定位查询闲鱼常用地址 |
| 发布商品 | mtop.idle.pc.idleitem.publish | 明确确认后提交商品 |
| 商品下架 | mtop.taobao.idle.item.downshelf | 只下架，不删除 |

MTop 请求使用本机 Cookie 中的 _m_h5_tk 令牌和请求数据生成签名。接口返回的 Set-Cookie 会更新内存 Cookie Jar。登录成功后，Cookie 使用 Android Keystore 的 AES/GCM 密钥加密保存在应用私有存储。

## 推荐流

- 首页推荐调用 mtop.taobao.idlehome.home.webpc.feed，不是通过固定关键词伪装推荐结果。
- 每页默认请求 20 条，使用 nextPage 判断是否继续，并传入上一页末尾商品 ID。
- 客户端按商品 ID 去重，支持下拉刷新、触底分页和失败重试。
- 推荐数据由闲鱼服务端按账号行为生成；不建立自有推荐模型，也不上传用户浏览记录。
- Feed 为非公开接口，需真实账号回归。

## 商品编辑

- 编辑前调用 mtop.idle.pc.idleitem.editDetail 读取原始编辑 DTO。
- 只修改 itemTextDTO.title、itemTextDTO.desc 和 itemPriceDTO.priceInCent，图片、分类、SKU、地址、运费、标签和协议字段从原始 DTO 保留。
- 通过 mtop.idle.pc.idleitem.edit 提交；编辑前二次确认。
- 当前 UI 不开放图片、分类和运费编辑，避免字段缺失导致商品信息丢失。
- 尚需用真实测试商品完成写入回归；结果不明确时先到官方 App 核对，不自动重复提交。

## Android 设计

- Material 3 / Material 3 Expressive、动态色和深浅色主题。
- 手机底部 Navigation Bar，宽屏 Navigation Rail。
- Edge-to-edge、Insets、adjustResize、Lazy Staggered Grid 和 SearchBar。

## 消息通道

- IM accessToken 仅用于建立闲鱼消息长连接。
- WebSocket 连接直接从 Android 设备发往闲鱼消息服务。
- 会话列表与消息历史通过已注册连接请求；文本消息通过闲鱼消息发送通道提交。
- 服务端推送中的 MessagePack 数据在本机解码；不将会话内容转发到第三方服务器。
- 用户退出登录时关闭消息连接并清除本机登录凭证。

## 发布与定位

- 商品图片先上传至闲鱼图片上传接口，再提交商品信息。
- 分类和属性由闲鱼推荐接口返回；发布表单不自行猜测分类 ID。
- 设备定位只用于向闲鱼查询账号可用的常用发布地址；Goofish Lite 不保存坐标，也没有自有后端。
- 发布动作前展示标题、价格和地址，并要求用户再次确认。
- 下架操作单条确认，接口成功响应必须明确返回 data.success=true。
- 商品编辑仅开放标题、描述和售价；原始 DTO 其余字段保留，尚需真实测试商品回归。

## 非官方接口风险

闲鱼面向普通消费者没有可直接使用的通用 OAuth 开放接口。个人轻客户端目前只能尝试适配闲鱼网页/客户端实际使用的非公开接口。

因此：

- 接口字段、签名参数、登录流程可能随服务端变化。
- 登录、推荐、搜索、消息和写操作可能触发验证码、设备校验、限流或其他风控。
- 遇到安全验证时，提示用户到官方闲鱼 App 完成；不自动破解验证码、不伪造设备身份、不绕过风控。
- 不实现账号密码采集；用户只通过二维码在官方闲鱼 App 内确认登录。
- Cookie、二维码校验参数和 Token 不写入日志、不上传至自有服务器。
- 支付、退款和担保交易继续留在官方 App。
- 对发布结果无法明确确认时，先到官方 App 核对，避免重复发布。

## 参考资料与许可边界

- 闲鱼合作方服务端接入文档：https://open.goofish.com/doc/development/dev/server.html
- 公开协议研究资料 11273/goofish-client：https://github.com/11273/goofish-client。该项目采用 GPL-3.0；Goofish Lite 未直接复制其源代码，当前 Kotlin 消息实现为独立实现。
- 公开协议研究资料 cv-cat/catbus：https://github.com/cv-cat/catbus。该项目采用 MIT 许可；Goofish Lite 未直接复制其源代码。

如未来引入或移植第三方源代码，必须重新评估对应许可证的衍生作品和分发义务。

## 真机验收清单

1. 二维码登录成功，重启应用后登录态恢复。
2. 首页推荐 Feed 能加载、刷新和分页；商品图片、价格和卖家信息正确。
3. 搜索、详情、远端收藏列表和我的商品列表能正常加载。
4. 使用测试商品编辑标题、描述和售价，确认其他商品属性未丢失。
3. 从商品详情联系卖家，能建立会话、读取历史并发送一条文本消息；另一端能收到。
4. 收到的消息能刷新会话预览，聊天记录能正确排序。
5. 发布前可选择图片、读取常用地址、确认商品信息；测试发布后在官方 App 核对商品。
6. 下架测试商品后，官方 App 和客户端商品列表状态一致。
7. 如果出现安全验证或频繁限流，停止重复请求并记录错误码，不提交任何 Cookie 或登录二维码。
