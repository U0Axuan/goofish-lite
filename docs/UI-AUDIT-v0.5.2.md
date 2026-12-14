# UI 走查 v0.5.2

依据 Android Developers Compose accessibility API defaults（48dp 触控目标）、Pager in Compose、Adaptive apps / window-size classes 及 Material 3 theme tokens。

- 导航：保留 600dp rail 切换、Scaffold insets；取消误导性已登录顶栏。
- 首页/搜索：16dp 边距、统一卡片；FilterChip 选中态、原商品 48dp 入口。
- 详情/图片：Fit 不裁切、全屏 Pager、可访问关闭/翻页、固定原商品入口。
- 收藏：筛选栏横向滚动、去重、联系卖家。
- 消息：卡片间距、昵称截断、气泡形状。
- 发布/编辑：主题形状、滚动和提交确认。
- 我的：全宽统一卡片、准确的会话提示。
- 价格使用 primary，错误色保留错误。

待验收：320/360/411/600/840dp、横屏、字体 1.0/1.3/2.0、浅/深色、三键/手势导航、TalkBack、软键盘、官方 App 跳转。当前为源码静态走查，未完成实机视觉验收。
