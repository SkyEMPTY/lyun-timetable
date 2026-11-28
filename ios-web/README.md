# 龙院课表 · iPhone Safari 版

这是一个 **PWA（可添加到 iPhone 主屏幕的网页 App）**，不需要 Mac、Xcode 或 Apple 开发者账号。

> 它不是可安装的 `.ipa`。当前环境是 Windows，iOS 原生 App 必须用 macOS + Xcode（或 TestFlight 云构建）签名；没有 Mac 时，Safari PWA 是唯一能直接在 iPhone 上使用的方案。

## 能做什么

- 周课表：周次切换、5/7 天、课程块、教室、教师
- 逐节自定义上下课时间
- 课前提醒分钟数
- 备忘模块：自定义通知日期和时间、完成/恢复/编辑/删除
- 导入 JSON：安卓 App（v1.8.5 起支持导出）或 Python 采集器
- 导出 `.ics` 到 iPhone 日历：课程和备忘都会带系统提醒（推荐）
- JSON 备份导出
- 添加到主屏幕，全屏打开

## 不能做什么

**Safari 网页不能自动读取融合门户里的课表。** 这是浏览器同源策略，不是权限设置能绕过的：

- 点击“打开融合门户”可以在 Safari 登录（含验证码）
- 但本页面无法读取另一个标签页里的正方课表 DOM
- 因此需要先导出 JSON，再导入本 App

另外，iOS 对网页后台定时通知限制很严；PWA 不能像安卓原生版那样保证上课前弹窗。**请用“导出到 iPhone 日历”**，由系统日历负责提醒，最可靠。

## 在 iPhone 上打开

### 方式 A：电脑和 iPhone 在同一 Wi-Fi（最快）

1. 在 Windows 上双击 `serve.ps1`，或在 PowerShell 执行：
   ```powershell
   cd lyun-timetable\ios-web
   .\serve.ps1
   ```
2. 记下窗口里显示的 `http://192.168.x.x:8080/`
3. iPhone Safari 打开这个地址
4. Safari 底部“分享” → **添加到主屏幕**
5. 之后从主屏幕图标打开

> 这种方式需要电脑开着，且 iPhone 和电脑在同一网络。Windows 防火墙弹出时请允许 Python 的专用网络访问。

### 方式 B：部署到 HTTPS 静态托管（可在外网用）

把 `ios-web` 整个目录上传到任意静态网站托管，例如：

- Netlify Drop
- GitHub Pages
- Cloudflare Pages
- Vercel

得到 HTTPS 地址后，用 Safari 打开 → 分享 → 添加到主屏幕。  
HTTPS 下 Service Worker 才能生效，做到离线缓存。

## 从安卓/Python 导入

### 安卓 App

v1.8.5 起：**我的 → 导出 JSON 到 iPhone** → 选择微信/文件/隔空投送等方式发到 iPhone → 在 iPhone 上打开 JSON 文件 → 分享到“龙院课表”或复制内容 → 在 PWA 的“导入课表”里选择文件/粘贴。

### Python 采集器

```bash
python python/lyun_schedule.py --out schedule.json
```

把 `schedule.json` 发到 iPhone，在 PWA 里导入。

## 日历提醒

在 PWA：

- 备忘页右上角日历图标
- 或“我的 → 导出到 iPhone 日历”

会生成 `lyun-timetable.ics`，用 Safari 打开后选择“添加到日历”。课程事件带课前 `N` 分钟提醒，备忘事件带到点提醒。

## 文件结构

```text
ios-web/
├─ index.html
├─ manifest.webmanifest
├─ sw.js
├─ css/app.css
├─ js/app.js
├─ icons/
├─ serve.ps1
└─ README.md
```

## 隐私

课表、备忘、姓名学号只保存在浏览器 `localStorage`，不上传任何服务器。清除 Safari 网站数据会同时清除本 App 数据，建议定期“导出 JSON 备份”。

## 以后要做原生 iOS

如果以后能使用 Mac + Xcode，可以再做 SwiftUI + WKWebView 原生版，实现和安卓版一样的融合门户登录、自动抓取课表、系统本地通知。当前 PWA 不冒充原生 App。

## 界面预览（示例数据）

![课表](docs-ios-schedule.png)

![备忘](docs-ios-memos.png)

![备忘编辑](docs-ios-memo-form.png)

![设置](docs-ios-settings.png)

> 截图使用示例课程/示例学生，实际首次打开为空。

![空状态](docs-ios-empty.png)
