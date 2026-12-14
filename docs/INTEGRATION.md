# 闲鱼接口接入说明

## 当前技术路径

Goofish Lite 是独立 Android 客户端。登录、商品搜索和商品详情请求均由 Android 设备直接发起，不经过 Goofish Lite 自有服务器。

当前接入的非官方协议端点：

| 能力 | 接口路径 |
|---|---|
| 二维码生成 | `passport.goofish.com/newlogin/qrcode/generate.do` |
| 二维码状态查询 | `passport.goofish.com/newlogin/qrcode/query.do` |
| 商品搜索 | `mtop.taobao.idlemtopsearch.pc.search` |
| 商品详情 | `mtop.taobao.idle.pc.detail` |
| 用户导航信息 | `mtop.idle.web.user.page.nav` |
| 远端收藏列表（尚未接入 UI） | `mtop.taobao.idle.web.favor.item.list` |

MTop 请求使用本机 Cookie 中的 `_m_h5_tk` 令牌和请求数据生成签名。接口返回的 Set-Cookie 会更新内存 Cookie Jar。登录成功后，Cookie 使用 Android Keystore 的 AES/GCM 密钥加密保存在应用私有存储。

## 非官方接口风险

闲鱼面向普通消费者没有可直接使用的通用 OAuth 开放接口。官方合作方接口存在合作方授权及聚石塔环境要求；个人轻客户端目前只能尝试适配闲鱼网页/客户端实际使用的非公开接口。

因此：

- 接口字段、签名参数、登录流程可能随服务端变化。
- 登录、搜索或详情请求可能触发验证码、设备校验、限流或其他风控。
- 遇到安全验证时，提示用户到官方闲鱼 App 完成；不自动破解验证码、不伪造设备身份、不绕过风控。
- 不实现账号密码采集；用户只通过二维码在官方闲鱼 App 内确认登录。
- Cookie、二维码校验参数和 Token 不写入日志、不上传至自有服务器。
- 支付、退款、担保交易和高风险写操作继续留在官方 App。

## 参考资料与许可边界

- [闲鱼合作方服务端接入文档](https://open.goofish.com/doc/development/dev/server.html)：官方合作方接入与授权说明。
- [11273/goofish-client](https://github.com/11273/goofish-client)：公开的非官方协议研究资料，用于核对接口路径、参数和响应字段。该项目采用 GPL-3.0；Goofish Lite 未直接复制其源代码，当前 Kotlin 网络层为独立实现。若未来引入或移植其源代码，必须重新评估 GPL-3.0 的衍生作品和分发义务。

## 真机验证清单

1. 二维码能正常生成，闲鱼官方 App 能识别。
2. 扫码后能正确显示“已扫码”，确认后能验证用户态。
3. 关闭并重新打开应用，登录态能恢复；退出登录后本机 Cookie 被清除。
4. 搜索关键词能返回商品，分页不重复或明显漏项。
5. 商品详情的标题、价格、图片、描述和卖家信息能正确显示。
6. 如果出现安全验证或频繁限流，停止重复请求并记录错误码，不提交任何 Cookie 或登录二维码。
