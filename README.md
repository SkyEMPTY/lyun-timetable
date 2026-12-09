# 龙院课表 · LYUN Timetable

一个参考 WakeUp 课程表交互、为龙岩学院同学制作的安卓课表 App。

**核心能力：在 App 内打开龙岩学院融合门户/统一身份认证 → 登录后自动进入“学生课表查询” → 预览导入为周课表；每节课前可自定义分钟数弹窗提醒。**

> **本版本不内置任何学生课表和个人信息。** 首次启动是一个登录页，使用学校教务系统账号登录后才会导入课表。  
> 课表数据只保存在本机；账号密码只输入学校官方页面。

> **iPhone 用户：** 没有 Mac 时无法生成可安装的 iOS `.ipa`。仓库内 `ios-web/` 提供了可“添加到主屏幕”的 Safari PWA 版（课表、备忘、JSON 导入、日历提醒）。受浏览器同源策略限制，它不能自动读取融合门户课表；请先在本安卓 App（v1.9.26 起“我的 → 导出 JSON 到 iPhone”）或 Python 采集器导出 JSON，再导入 PWA。详见 [`ios-web/README.md`](ios-web/README.md)。

---

## 开源来源与许可证

本项目包含或参考了以下第三方资源。各资源版权归原作者所有，使用时请遵守对应许可证。

| 资源 | 用途 | 许可证 | 来源 |
| --- | --- | --- | --- |
| Coopanion / Pal-AI-Lab | 大肥鱼 Live2D 框架、模型与动作素材 | AGPL-3.0-or-later | 许可证全文见 [`assets/Coopanion-AGPL-3.0.txt`](assets/Coopanion-AGPL-3.0.txt) |
| dsh-pet-dafeiyu | 大肥鱼互动语音 `click1–5 / cheer1 / angry1 / love1` | MIT | [bauerelizabeth07139/dsh-pet-dafeiyu](https://github.com/bauerelizabeth07139/dsh-pet-dafeiyu)，许可证见 `assets/voice/LICENSE-dsh-pet-dafeiyu.txt` |
| SkyZengLu/liferestart-skyzl | 《人生重开模拟器》多路线离线版 | MIT | [SkyZengLu/liferestart-skyzl](https://github.com/SkyZengLu/liferestart-skyzl)，许可证打包在 `assets/liferestart.zip` 内 |
| couy | 《轮回勇者传说》离线放置游戏 | MIT | [Firfr/couy](https://github.com/Firfr/couy)，许可证见 `assets/couy/LICENSE` |
| time-clicker | 《时光机修复计划》离线点击游戏 | 原仓库未附独立许可证 | [raricycms/time-clicker](https://github.com/raricycms/time-clicker)，来源与作者说明见 `assets/timeclicker/NOTICE.txt` |
| Word-Force | 背单词升级/降级思路与离线词库数据 | MIT | [Aoi0420/Word-Force](https://github.com/Aoi0420/Word-Force) |
| Freesound · the_very_Real_Horst | 木鱼单次敲击音效 | CC BY 4.0 | Freesound 音效 `Fischtrommel_Muyu`，作者 the_very_Real_Horst |
| Collins COBUILD (CN) | 离线柯林斯词典数据 | 用户提供，版权归 Collins | 仅用于本地查词，不随项目再授权 |
| Apache PDFBox-Android | PDF 课表解析 | Apache-2.0 | [TomRoush/PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) |
| Bouncy Castle | 加密/证书支持 | MIT | [bcprov-jdk15to18](https://www.bouncycastle.org/) |

> 如果你要再分发本项目的 APK 或素材，请同时保留上述来源与许可证信息；AGPL-3.0 素材还要求遵循其网络分发/源码提供条款。

---

## 版本号规则

版本号固定为 `2.<功能位>.<修复位>`：

- **2**：安卓原生版本，非重大重构不改变；
- **功能位**：只有新增完整模块或系统级玩法才增加，例如 2.9 → 2.10；
- **修复位**：修 BUG、调数值、改 UI、改文案、打包修正只增加这一位，例如 2.9.0 → 1.9.26；
- 不因为小改动升到 3.x，也不再用跳版本表示“大更新”。

当前版本：**2.2.0**。

---

## 1. 安装 APK

文件：`dist/LYUN-Timetable-v1.9.26.apk`

- 直接发送到手机安装；
- 或连接 MuMu / Android 手机：

```powershell
adb install -r dist\LYUN-Timetable-v1.9.26.apk
```

首次打开显示登录页，先登录龙岩学院教务系统，再导入你的课表。

---

## 2. App 功能

### 课表
- 第 1–20 周切换，左右箭头翻周，“本周”一键回到当前教学周
- 课表区域支持 **左右滑动切换周**（左滑下一周、右滑上一周），滑动时不会误触课程
- 自动按开学日期计算当前周；当前天列高亮
- 第 1–11 节，可逐节自定义上下课时间
- 课表左侧显示每节开始时间；课程名称放大加粗，方便手机阅读
- 周末显示开关，5 天 / 7 天自适应
- 课程块显示简称、教室；点击查看完整信息
- 开学第一周日期、学期总周数可修改

### 导入课表（统一入口）
- 首次安装不包含任何课表，也不包含姓名/学号
- 课表页、空状态、我的页面都统一进入 **“导入课表”** 模块
- 三种方式：**融合门户登录 / JSON 文件 / PDF 课表**
- 融合门户：登录学校统一身份认证后自动定位“学生课表查询”，识别课程/教师/教室/周次
- 登录 Cookie 会显式保存到本机并在下次进入登录页时恢复；Cookie 有效时不再重复登录
- 登录 Cookie 只保存在本机，不上传服务器；退出/清空数据后失效
- JSON：导入安卓版或 Python 采集器导出的文件
- PDF：识别文字版 PDF 中的课程、教师、教室、星期、节次和周次；已按龙岩学院教务系统导出的表格 PDF 适配
- 导入前统一进入预览；课表页右上角仍有 **“识别课表”** 手动重试按钮
- 校园网内正方 SSO 会经过 `http://jw.lyun.edu.cn/sso/lyoauthlogin`，已只对龙岩学院域名放行 HTTP/混合内容，解决 `ERR_CLEARTEXT_NOT_PERMITTED`

> PDF 目前只支持 **文字版 PDF**（教务系统导出、Word 导出的 PDF）。扫描件/图片版需要 OCR，暂不支持；如果学校 PDF 版式特殊，可以把 PDF 发来按实际版式适配。

### 上课提醒
- 按自定义的 11 节上下课时间计算
- 提前分钟数可自定义（1–60 分钟，默认 10 分钟）
- 高优先级横幅通知显示：课程名称、教师、上课时间、教室
- 使用普通高优先级提醒（避免 vivo 把常驻通知静默），可点“知道了”关闭
- 点击横幅 / 锁屏全屏提醒进入完整弹窗卡片
- 弹窗可设置自动关闭：**到上课时间 / 10 秒 / 30 秒 / 60 秒**
- 支持单双周、多教师、多教室；按开学日期和当前教学周自动跳过没课的周次
- 开关在“我的 → 设置 → 上课提醒”；重启手机、改时间、改课表后会自动重新排期
- 精确提醒需要“通知”和“闹钟与提醒”权限；Android 13+ 首次启动会请求通知权限
- Android 14+ 还需要“全屏通知”权限；“我的 → 设置 → 弹窗与锁屏权限”里有入口和 OEM 说明

### 设置
- “我的”页面只保留 **导入课表 / 设置 / 导出 JSON / 关于**，避免设置项把页面撑得过长
- 设置内集中管理：上课提醒、提前分钟、弹窗自动关闭、弹窗权限、作息时间、开学第一周、总周数、显示周末、清空课表
- **自动刷新**：可设置每天的刷新时间；到点发提醒，打开 App 或点提醒后会用保存的 Cookie 自动识别并直接覆盖课表
- **音乐缓存文件上限**：可自定义 64–10240 MB，超过 1024MB 自动显示为 GB；超限自动清理最久未使用的音频缓存

### 融合门户导入细节
- 使用 WebView 打开龙岩学院融合门户：`https://app.lyun.edu.cn/adminService/serviceHallIndex/admin/index`
- 学校页面内登录，**App 不保存账号密码**
- 登录成功自动跳转“个人课表查询”，用 JS 解析真实 DOM 表格
- 自动识别：课程名、教师、教室、星期、节次、周次、调课备注
- 导入前预览，确认开学日期与总周数，支持覆盖当前课表
- 已登录的 WebView Cookie 会保留，下次可直接识别

### 课程管理
- 按课程名聚合，显示多时段与周次
- 点击课程 → 查看每个时段 → 查看/编辑/删除
- 手动添加课程：名称、教师、地点、星期、节、周次、颜色、备注
- 从电脑端 Python 采集器生成的 JSON 文件导入（通过系统文件选择器）

### 日常（番茄钟 + 备忘 + 摸鱼 + 背单词）
- 底部导航“备忘”升级为 **“日常”**
- 日常首页是 **四个等大的入口按钮**：番茄钟 / 备忘 / 摸鱼 / 背单词
- 点击按钮进入各自二级页面，左上角返回日常首页；返回键也先回首页
- 顶部操作按页面显示：只有备忘页显示“排序 + 添加”
- **左右滑动底部导航栏**切换课表 / 课程 / 日常 / 我的
- 番茄钟参考 [CozyPomodoro](https://github.com/yqmmdgiao/CozyPomodoro) 的核心交互：
  - 可设置专注时长、休息时长、循环轮数
  - 开始 / 暂停 / 继续 / 重置 / 跳过当前阶段
  - 顶部 **“结束”** 一键结束整次番茄钟
  - 大号圆环倒计时，显示当前轮次和阶段
  - 专注阶段自动进入 **全屏锁定界面**：隐藏系统栏、屏蔽返回键；系统允许时会固定应用，不能切到 App 内其他页面
  - 锁定页有暂停、音乐控制、下一首、**选歌** 和 **结束专注**
  - 专注运行中也能直接打开歌单/搜索页换歌，返回后自动播放新选择
  - 专注结束自动进入休息，休息结束自动进入下一轮；跑完设定轮数后结束
  - 阶段结束发送高优先级通知，带提示音和震动
  - 离开页面或退到后台后计时继续，重新打开自动恢复
- **网易云音乐**：
  - 番茄钟卡片底部可进入网易云登录页，登录后读取账号歌单并选择
  - 支持 **搜索歌曲/歌手**，搜索后可多选歌曲组成专注播放列表
  - 选择歌单后进入歌曲列表，可 **搜索歌单内歌曲**，点击任意一首作为第一首播放
  - 不再默认从歌单第一首开始；选择结果会记住起始歌曲
  - 专注锁定页支持暂停/继续、下一首
  - 支持 **顺序播放 / 随机播放 / 循环播放 / 单曲循环**
  - 播放顺序可在番茄钟卡片或专注锁定页切换
  - **歌单和已选歌曲会本地缓存**：下次切换直接出列表，不再回到登录页
  - 可在“设置 → 音乐缓存”自定义音频缓存文件大小上限，播放时缓存完整歌曲，超限自动清理最久未使用的文件
  - 已缓存过的歌单可以离线切换；没有缓存的歌单使用现有 Cookie 读取，只有 Cookie 失效时才需要重新登录
  - 登录态只保留在 WebView 本机 Cookie 中，不上传服务器
  - 会员歌曲通过登录态加密取链接口获取，不再使用公开的 45 秒试听地址
  - 使用非官方网页接口；若账号/版权/接口限制了某首歌，会自动跳到下一首
- **QQ音乐 / 酷狗 / 酷我**：
  - 目前未接入账号歌单读取。这三家没有面向个人开发者的公开 OAuth/歌单 API，网页登录态、请求签名和播放 vkey 都是各自私有协议，不能像网易云这样直接用公开网页接口稳定实现
  - 不做假入口；需要单独按平台逆向适配，优先做一个平台更现实
- **轮回勇者传说**：内置 MIT 开源的 couy 刷装备放置游戏，使用本地静态资源离线运行，不含广告与统计脚本；游戏进度保存在 WebView 本地存储。项目来源：https://github.com/Firfr/couy（MIT License）
- **时间点击器**：离线内置 raricycms/time-clicker《时光机修复计划》静态资源，项目来源：https://github.com/raricycms/time-clicker；保留作者与来源说明，仅用于学习/娱乐，不联网、不加广告。
- **人生重开**：离线内置 SkyZengLu/liferestart-skyzl 多路线版，含经典/名人模式、稀有天赋、修仙与驭鬼者路线；项目来源：https://github.com/SkyZengLu/liferestart-skyzl（MIT）。
  - 隐藏模式“我的命运我做主”：在游戏页长按顶部“人生重开”标题约 1 秒解锁；解锁后模式选择页会出现第三项。
- **摸鱼**：
  - 摸鱼首页是三个 **等大按钮**：2048 / 电子木鱼 / 每日占卜
  - **2048**：点击按钮进入棋盘；左上角“退出 2048”回摸鱼首页
  - **电子木鱼**：轻点木鱼功德 +1，带真实木鱼音效、震动和飘字；功德数保存在本机，可清零
  - 木鱼音效来自 Freesound 的 Fischtrommel_Muyu（作者 the_very_Real_Horst，CC BY 4.0），已裁剪为单次敲击
  - **每日占卜**：以日期为种子取八卦一卦，显示卦象、卦辞、解读和今日宜忌；每天一卦
  - 电子木鱼和每日占卜左上角有返回键
  - 占卜仅作娱乐与自省，不构成决策建议
- **背单词**：
  - 参考开源项目 [Word-Force](https://github.com/Aoi0420/Word-Force) 的升级/降级思路
  - 内置默认、CET-4、CET-6、高考、中考五个离线词库
  - 英选中答题；答对升级，答错降级，Lv.7 视为已掌握
  - 显示已掌握进度、今日答对/答错
  - 支持错题复习和切换词库
  - 顶部“搜索”可按英文或中文查当前词库；词条可跳转柯林斯在线词典\n  - 已内置用户提供的 Collins COBUILD (CN) 离线词库，共 34,414 个词条；首次查词会解压约 45MB 数据库
  - 学习进度按词库保存在本机
  - 词库数据来自 Word-Force，MIT License，版权归 Aoi0420
- 备忘：
  - **提醒时间可选**，不设置提醒也能保存为普通备忘
  - 需要提醒时，可自定义通知日期和时间（精确到分钟）
  - 自动记录 **创建时间**，列表中显示“创建于 …”
  - 支持 **低 / 中 / 高 / 紧急** 四级优先级，卡片显示优先级标签
  - “日常”页顶部 **排序**：优先级优先 / 创建时间最新 / 提醒时间
  - 点击完成会弹出二次确认：**完成并删除 / 仅标记完成 / 取消**
  - 完成并删除后自动移除并取消对应闹钟
  - 支持恢复、编辑、删除；重启手机、修改系统时间后自动重新排期

### 个人页
- 学生姓名、学号、专业、班级（登录导入后显示）
- **导入课表 / 设置 / 导出 JSON 到 iPhone / 关于**
- 上课提醒、弹窗、作息、学期、周末等设置统一收进“设置”
- 非官方说明与数据来源

---

## 3. 目录结构

```text
lyun-timetable/
├─ app/
│  ├─ src/com/lyun/timetable/       # 纯原生 Java，无第三方 UI 依赖
│  ├─ res/                          # 主题、图标
│  └─ AndroidManifest.xml
├─ python/
│  ├─ lyun_schedule.py              # 每日抓取 / 离线 HTML 解析 / 导出 JSON
│  ├─ requirements.txt
│  ├─ run_daily.bat
│  └─ README.md
├─ build.ps1                        # 不使用 Gradle 的最小构建脚本
├─ keystore.jks                     # 本地签名密钥（密码 lyun2026）
├─ dist/                            # 打好包的 APK
└─ README.md
```

### 为什么不用 Gradle / AndroidX？
整个 App 只依赖 Android Framework：自定义 View 绘制周课表、WebView 登录、原生 Activity。APK 约 0.1 MB，启动快，也不会引入一堆需要维护的依赖。

---

## 4. 从源码构建

需要：

- JDK 17
- Android SDK Platform 35 + Build Tools 35.0.0
- Windows PowerShell

```powershell
.\build.ps1
```

脚本做这些事：

1. `aapt2 compile` 资源
2. `aapt2 link` 生成 base APK（含 assets）
3. `javac` 编译 Java
4. `d8` 生成 classes.dex
5. 合并资源与 dex、`zipalign` 对齐
6. 用 `keystore.jks` 签名
7. `apksigner verify` 验证

输出：`dist/LYUN-Timetable-v1.9.26.apk`

安装到 MuMu：

```powershell
adb -s 127.0.0.1:16384 install -r dist\LYUN-Timetable-v1.9.26.apk
```

---

## 5. Python 每日采集

详见 [`python/README.md`](python/README.md)。

最短路径：

```powershell
cd python
pip install -r requirements.txt
$env:LYUN_USERNAME="你的学号"
$env:LYUN_PASSWORD="你的密码"
python lyun_schedule.py --output schedule.json
```

每天自动：

```powershell
python lyun_schedule.py --daemon --time 07:00 --output schedule.json
```

然后在 App 的“我的 → 从 JSON 导入”选择 `schedule.json`。

Python 与 App 使用同一套字段和解析规则，均直接从教务课表页面的 `#kbgrid_table_0` 读取：

- 行/列：`td[id="星期-节次"]`
- 课程块：`.timetable_con`
- 周次：`(1-2节)5-17周(单)` 这类文本
- 同一门课不同周次/教师/教室会保留为多个时段，App 按课程名聚合展示

---

## 6. 登录与导入流程

首次安装 App 时是空的，不会出现任何人的姓名、学号或课表。

1. 打开 App，点“登录教务系统”
2. 在龙岩学院融合门户统一身份认证页登录（手机号/邮箱验证码按页面提示完成）
3. 登录后 App 自动查找门户里的“学生课表查询”并打开
4. App 解析正方课表页面 `#kbgrid_table_0`，进入“识别结果”预览
5. 确认开学日期、总周数后导入

账号密码只输入学校官方的融合门户/统一认证页面，App 不读取、不保存。导入后学生信息、课表、作息、提醒设置都保存在本机。

---

## 7. 已知限制

1. **登录依赖学校官方页面**。如果学校临时改登录页、启用验证码/二次认证，App 会停在官方页面，由用户完成验证；不会绕过。
2. **课表页改版**：解析器依赖正方当前 DOM 结构（`#kbgrid_table_0` / `.timetable_con`）。若页面结构大改，需要更新 JS 选择器。
3. **作息与调休**：第 1–11 节采用教务处 2021 版作息；学校临时调整、节假日调休、停课补课不会自动识别，需要手动改课表或忽略对应提醒。
4. **提醒权限**：Android 13+ 需要通知权限；Android 12+ 需要“闹钟和提醒”权限才能精确到分钟。未授权时会退回不精确闹钟，可能延迟。部分国产系统还需要允许自启动/后台运行，否则重启或清理后台后提醒可能失效。
5. **全屏弹窗的差异**：解锁状态由系统先展示高优先级横幅，点击进入全屏提醒卡片；锁屏/息屏时由 full-screen intent 尝试直接拉起卡片。Android 14+ 及部分 ROM 可能限制全屏 intent，此时仍会显示通知。
6. **没有后台自动刷新**：课表更新仍是“打开 App / 手动导入”；每日自动抓取由 Python 端完成。
7. **首次安装为空**：本 APK 不包含任何人的课表或学生信息，必须登录学校教务系统导入后才能使用提醒和课表功能。

---

## 8. 隐私

- 账号密码只输入到龙岩学院官方融合门户/统一身份认证页面，App 不读取、不保存。
- 课表与学生信息保存在本机 `SharedPreferences`，不上传任何服务器。
- WebView 禁止文件访问、混合内容、SSL 错误放行；只允许 `*.lyun.edu.cn` 在校内 WebView 打开，其他链接交给系统浏览器。
- Python 脚本的 Cookie 保存在 `%USERPROFILE%\.lyun_timetable\cookies.json`，请勿外传。

---

## 9. 免责声明

本项目是非官方工具，与龙岩学院无关。课表数据版权归学校教务系统所有，请仅用于个人学习与课表管理，并遵守学校网络使用规定。

如果这个 App 对你有帮助，可以继续加：桌面小组件、成绩查询、空教室、校历导入。

## 大肥鱼语音
- dsh-pet-dafeiyu (MIT): https://github.com/bauerelizabeth07139/dsh-pet-dafeiyu
- 使用 click1-5 / cheer1 / angry1 / love1；伤心为合成下行音。
