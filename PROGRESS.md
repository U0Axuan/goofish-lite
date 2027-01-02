# Goofish Lite 进度记录

更新时间：2026-12-14

## 当前阶段

0.4.0-beta1 首个公开公测版已发布，当前进入真机验收阶段。应用内自升级功能、签名校验、公测签名和 CI 发布流水线均已完成；真实设备的安装与后续版本覆盖升级尚待验证。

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
- 公测包采用持续复用的签名密钥缓存；主分支定期维护缓存，Release 工作流复用同一密钥。
- 主分支 CI 与 Release 工作流日志中的证书 SHA-256 一致：`6fdeeaa7f9e40867d901e8f8f8fe0cece05106ea3458a184925c68c7830d5304`。
- 迁移到新包需要重新扫码登录一次；后续公测版同包名同签名覆盖升级，应用数据与登录态保留。

### 质量
- 新增 SemVer 版本比较单元测试。
- CI 增加签名 Release APK、Release Lint 和公测包 Artifact。

## 构建与发布状态

- 0.3.0-beta1 CI 和 GitHub Pre-release 已通过。
- 0.4.0-beta1 Android CI Run ID：49251609638，结论 success。
- 0.4.0-beta1 Release Run ID：49253052276，结论 success。
- 单元测试、Debug Lint、Release Lint、Debug APK 和签名 Release APK 均构建成功。
- GitHub Pre-release：https://github.com/U0Axuan/goofish-lite/releases/tag/v0.4.0-beta1
- APK：`Goofish-Lite-v0.4.0-beta1.apk`，43,328,729 bytes。
- APK SHA-256：`24409e2903f5e95787290f0418900787cc6a5505a2089a4756fe84425cb423b7`。
- 公测签名证书 SHA-256：`6fdeeaa7f9e40867d901e8f8f8fe0cece05106ea3458a184925c68c7830d5304`。Release 工作流确认从 main 的 Actions cache 恢复同一密钥。

## 风险与未完成

- 新增更新流程尚未完成真实设备安装测试；尤其需验证未知来源授权、签名匹配。真正的覆盖升级需等 beta2 发布后由 beta1 进行端到端验证。
- 从 0.3.0-beta1 Debug 包迁移到 0.4.0-beta1 公测包，新旧包并存，需要在新版重新登录一次。
- 公测签名使用 GitHub Actions 持久缓存，适用于当前公测流程；正式商店发布前必须改用受保护的正式签名密钥/安全凭据。
- 闲鱼远端收藏、IM、图片上传、发布和下架仍需真机验证。
- 商品编辑暂缓，需先完整读取 editDetail，防止全量覆盖丢失属性。

## 下一步

1. 安装 0.4.0-beta1，验证首次启动、二维码登录和版本检查。
2. 验证远端收藏、会话列表、双向文本消息。
3. 用测试商品验证图片上传、地址选择、发布和下架。
4. 发布 beta2 后，验证应用内下载、SHA-256/签名校验、系统安装确认及覆盖升级。
5. 确认升级后应用数据和登录态保留，再评估商品编辑。

## 安全边界

不收集账号密码，不上传 Cookie，不自动处理验证码，不绕过平台风控。不要把 Cookie、二维码校验参数或 IM accessToken 发给任何人。支付、退款和担保交易继续使用官方 App。


## v0.5.0-beta1 迭代记录（2026-12-14）

当前状态：**开发实现已提交到功能分支，等待 CI 编译与测试；尚未发布。**

### 已实现
- 首页接入闲鱼个性化 Feed：mtop.taobao.idlehome.home.webpc.feed，商品瀑布流、下拉刷新、分页和去重。
- Material 3 / Material 3 Expressive 主题、动态色、深浅色模式、手机底部导航和宽屏 Navigation Rail。
- Edge-to-edge、系统 Insets、键盘 adjustResize。
- 搜索改用 Material 3 SearchBar，新增价格区间、7 天内、个人闲置和包邮筛选。
- 商品编辑读取 editDetail 原始 DTO，只修改标题、描述和售价；图片、类目、SKU、地址、运费等字段保留。
- 我的商品分页；发布文字草稿自动保存在本机；消息未读角标和会话下拉刷新。
- 版本升级至 0.5.0-beta1 / versionCode 5，applicationId 与 0.4.0-beta1 保持一致。

### 尚未验证
- GitHub Actions 单元测试、Debug/Release Lint 和签名 APK 构建。
- 首页 Feed、商品编辑接口必须用真实账号和测试商品回归。
- 0.4.0-beta1 → 0.5.0-beta1 应用内覆盖升级及登录态保留。
- Android 11 / 16 / 17 真机 UI 与兼容性。

### 下一步
1. 合并功能分支，运行主分支 CI。
2. 修复所有编译、测试和 Lint 问题。
3. CI 通过后触发 release/v0.5.0-beta1，发布 GitHub Pre-release。
4. 使用原有 0.4.0-beta1 在应用内升级本版，验证签名、数据和登录态保留。

### 构建恢复断点
- 2026-12-14：主分支 CI 49267833674 失败，定位为 HomeScreen.kt 和 MessagesScreen.kt 错误导入 PullToRefreshBox。根据 Android 官方 API 修正为 androidx.compose.material3.pulltorefresh.PullToRefreshBox，并保留下拉刷新。
- CI/Release 增加原有公测证书指纹锁定及 APK 签名校验；缓存缺失或证书不符时停止发布，不自动生成新签名。
- 本次修复已提交，构建结果和真机验收仍待核实。


## v0.5.1-beta1 断点
静态走查成功构建的 0.5.0 源码。提交会话管理、过滤与布局修复；CI、签名和真机验证待核实。源码在 source/v051，执行 apply.py 恢复至项目。


## v0.5.2-beta1
基于 0.5.1 已通过 CI 的源码快照，提交图片、跳转、提示分类、搜索历史及 UI 走查修复。源码 source/v052；CI/发布/真机验证待完成。详见 docs/UI-AUDIT-v0.5.2.md。


## v0.5.3-beta1
基于 0.5.2 成功构建源码，提交 SKU 价格语义、规格详情及 UI 改进与模拟器门禁。参考 11273/goofish-client item.ts 及公开的 SKU 分单位说明。CI、模拟器、发布、真实账号和多屏幕回归待验收。


## v0.5.3 正式发行断点
- v0.5.3-beta1 已成功发布；CI 49314626147、Release 49314692770 均 success，含 API 35 模拟器回归、Lint 和签名检查。
- 正式版 versionCode 9 / versionName 0.5.3，沿用原应用 ID 和证书；正式版只接收正式更新。
- 发布增加原公测 APK SHA-256 校验和模拟器 adb install -r 覆盖安装门禁。
- 当前正式发行构建及 Release 待验证；真机全量验收、原签名长期受保护存储仍未完成。

## 0.5.4
source/v054/android.patch 在 stable053 后应用。参考 android/compose-samples 的 Jetsnack 列表筛选与 android/nowinandroid 的 UI 状态测试。本地验证补丁及图标 XML。构建、模拟器与覆盖安装结果见 Publish Android Release。

## 0.5.5
source/v055/android.patch 接续 v054。共用 TopAppBar，页面边距 16/12 dp，控件、卡片、弹层圆角 12/16/24 dp。测试 allTabsShareTitleOrigin 覆盖五个页签与首页滚动。发布验证见 GitHub Actions。

## v0.6.0
source/v060/android.patch 接续 v055。versionCode 12。检查 BrowseTest、ProductUiTest、八张模拟器截图、0.5.5 覆盖安装及签名，结果以 Publish Android Release 为准。真实账号待复核。

## 0.6.1
source/v061/android.patch 接续 v060，新增官方包名与链接限制测试、临时图片删除测试。覆盖安装起点为 0.6.0。

## 0.7.0
source/v070/android.patch 接续 v061。versionCode 14。新增过滤、订阅、价格、对比测试，发布工作流检查十张截图及 0.6.1 升级。

## 0.8.0
app/src 为当前源码，旧还原脚本已退出工作流。scripts/verify-upgrade.sh 检查 0.7.0 升级和冷启动。发布结果见 Actions。签名优先读取仓库密钥，缺失时只读原缓存。

## 0.8.1
SPDX CC-BY-NC-SA-4.0 标准许可正文，未增加附加条款。根目录与应用资产逐字节比对。升级起点为 0.8.0。

## 0.9.0 · 2026-12-19
已实现本机收藏筛选与排序，保留历史价格记录兼容。新增单测和模拟器交互测试，发布流程验证 0.8.1 覆盖安装，结果见对应 Actions 运行。后续优先处理订阅提醒直达。

## 0.10.0 · 2026-12-21
沿用 WorkManager 每小时轮查，新增独立降价开关与 100 件提醒上限。新增本地模拟数据回归，升级基线 0.9.0。发布检查结果见 Actions。待验证 Android 16 真机后台调度。

发布运行 50735355329 通过 14 项仪器测试、签名和 0.9.0 升级。针对弹窗过早截屏，主线 CI 增加内容可见性检查、窗口稳定等待与截图归档。

## 0.11.0 · 2027-01-02
SearchScreen 取消旧请求，FavoritesScreen 恢复误删，AlertCenter 持久化已读和筛选。ProductUiTest 覆盖撤销、分类、已读与新事件。升级基线 0.10.0，执行结果见发布流水线。

发布运行 53170412757 通过 14 项模拟器测试与签名覆盖升级，线上 APK 回下载比对一致。主线补充截图等待，避免合成器保留上一帧。

## 0.12.0 · 2027-01-02
HomeScreen 默认折叠历史和收藏，SearchScreen 支持首页聚焦，Components 优化详情，ItemGallery 双击缩放。ProductUiTest 增加首页预览、输入焦点与复制反馈验证。覆盖安装基线 v0.11.0。

## 0.13.0 · 2027-01-02
BrowseState 保存当前搜索选择，DiscoveryControls 复用对比页。新增 ComparisonTest 与 compareAcrossSearches，覆盖安装基线 0.12.0。

## 0.14.0 · 2027-01-02
CompareItems 共享规格与详情路径。ComparisonTest 检查库存和非正价格，compareActualOption 模拟手机与配件的价差、收藏和清除。升级基线 0.13.0。

## 0.15.0 · 2027-01-02
InboxState 由账号作用域持有，ChatTimeline 处理阅读中推送。ConversationFilterTest 和两项合成会话 UI 测试覆盖过滤、草稿、跳转，覆盖升级基线 0.14.0。

## 0.16.0 · 2027-01-02
PublishScreen 配对图片与上传内容，GoofishApi 接收整数分；MyItemsSheet 筛选已加载商品。SellingTest 和合成图片、商品分页仪器测试，不调用真实交易接口。升级基线 0.15.0。

## 0.17.0 · 2027-01-02
FavoritesState、InboxState 和主页滚动位置按账号隔离。TabStateTest 验证预取索引与超时，两项 UI 回归检查模拟请求次数和空页入口。覆盖升级基线 0.16.0。

## 0.17.1 · 2027-01-02
正式版精简，scripts/check-apk-size.py 比较签名 APK，验证 DEX、Worker、许可文件和下载体积。升级基线 v0.17.0，升级后检查正式版首页。

## 2027-01-02 上游致谢

README 已补充三个上游项目的链接与致谢，已对照接入文档、SKU 记录和第三方声明核查。
