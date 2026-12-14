# v0.5.3 UI 验收门禁

本轮从 v0.5.2 成功构建源码开始，聚焦商品价格语义与列表/详情的真实布局。依据 Android Developers adaptive app quality tier 2、Compose accessibility API defaults、testing different screens。

- 商品列表所有未核实价格明确标注展示价；不将最低价宣传为整机价；移除容易混淆的原价对比。
- 详情改为全屏 Scaffold，独立滚动区、返回、原商品按钮，规格价格选中态与库存明确。
- 首页和搜索共用卡片、价格组件、自适应列宽；大字体加宽列宽；操作从图片叠层移到独立 48dp 操作区域。
- 搜索历史和过滤同一行，排序明确为展示价；大字体导航文字避免拥挤。
- UI 自动化门禁：API 35 模拟器、真实 Compose 组件 320dp 宽/2倍字体、价格与按钮布局、选择规格与库存、不完整规格提示。CI/发布必须运行 connectedDebugAndroidTest，失败不发布。
- 待补充：全页面真实账号流程、320/360/411/600/840dp 截图、深色/横屏、TalkBack、软键盘、导航栏、真实闲鱼多 SKU 样本。不能以编译或静态检查代替全量视觉验收。
