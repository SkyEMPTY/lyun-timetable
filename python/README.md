# 龙院课表 · Python 每日采集器

这个脚本负责“每天从教务系统读取一次课表”，保存为 JSON；安卓 App 负责把 JSON 变成漂亮的周课表。

- 教务入口：<https://jw.lyun.edu.cn/jwglxt/xtgl/login_slogin.html>
- 输出格式与 App 的 `assets/seed.json` 完全一致
- 密码只提交给学校官方系统，不经过任何第三方服务器

## 1. 安装

```powershell
cd lyun-timetable\python
python -m pip install -r requirements.txt
```

Python 3.9+ 即可。

## 2. 抓取一次

推荐用环境变量，避免密码出现在命令历史中：

```powershell
$env:LYUN_USERNAME = "你的学号"
$env:LYUN_PASSWORD = "你的教务密码"
python lyun_schedule.py --output schedule.json
```

或者直接传参：

```powershell
python lyun_schedule.py --username 你的学号 --password 你的密码 --output schedule.json
```

首次登录成功后，脚本会把 Cookie 保存到 `%USERPROFILE%\.lyun_timetable\cookies.json`。
之后只要 Cookie 还有效，就不再需要密码。Cookie 文件请勿外传。

也可以解析浏览器“另存为”的课表网页，完全离线：

```powershell
python lyun_schedule.py --html "个人课表查询.html" --output schedule.json
```

## 3. 每天自动抓取

### 方式 A：守护进程

```powershell
python lyun_schedule.py --daemon --time 07:00 --output schedule.json
```

保持窗口运行即可。适合放在一直开机的电脑/小主机上。

### 方式 B：Windows 任务计划程序（推荐）

1. 打开“任务计划程序” → “创建基本任务”
2. 触发器：每天 07:00
3. 操作：启动程序
   - 程序：`python.exe` 的完整路径（`where python` 可查）
   - 参数：`lyun_schedule.py --output "D:\lyun\schedule.json"`
   - 起始于：`D:\lyun\lyun-timetable\python`
4. 在“常规”里勾选“不管用户是否登录都要运行”（可选）

如果不想把密码写进参数，可以编辑 `run_daily.bat` 后把任务指向它。

### 方式 C：Linux / macOS cron

```cron
0 7 * * * cd /path/to/lyun-timetable/python && /usr/bin/python3 lyun_schedule.py --output /path/to/schedule.json >> sync.log 2>&1
```

## 4. 把 JSON 导入安卓 App

1. 把 `schedule.json` 传到手机（微信文件传输、网盘、数据线均可）
2. 打开“龙院课表” → “我的”
3. 点“从 JSON 导入” → 选择 `schedule.json`
4. 在预览页确认开学日期和周数 → 导入

App 也支持直接登录教务系统导入，不依赖电脑。两种方式的结果一样。

## 5. 参数

| 参数 | 说明 |
|---|---|
| `--html PATH` | 解析已保存的课表网页，不联网 |
| `--username` / `--password` | 学号 / 密码，也可用环境变量 |
| `--cookies PATH` | Cookie 缓存位置 |
| `--output PATH` | 输出 JSON 路径，默认 `schedule.json` |
| `--start-date` | 开学第一周周一，如 `2026-09-07`；不填则沿用上次输出或自动推算 |
| `--weeks` | 学期总周数，默认 20 |
| `--major` / `--class-name` | 首次导入时写入专业/班级 |
| `--daemon` | 常驻，每天定时抓取 |
| `--time HH:MM` | 守护模式执行时间，默认 07:00 |
| `--now` | 守护模式启动时先抓一次 |
| `-v` | 输出调试日志 |

## 6. 验证结果

```powershell
python -c "import json;d=json.load(open('schedule.json',encoding='utf-8'));print(d['term'],d['student'],len(d['courses']))"
```

正常会看到当前学期、姓名/学号和课程时段数量。

## 7. 常见问题

**提示“用户名或密码不正确”**
- 检查学号/密码；连续失败可能触发验证码。
- 如果能用浏览器登录但脚本不行，通常是学校开启了验证码或二次认证。此时：

```text
在安卓 App 里登录一次并导入 → 在 App 中手动维护
```

或从浏览器导出 Cookie 后复用（脚本支持 `--cookies` 的 JSON 格式）。

**课表为空 / 只显示部分课程**
- 确认当前学期选课已经开放，网页上能看到完整课表。
- 打开 `-v` 查看接口返回。
- 若页面改版，请把保存的 HTML 发回项目维护者更新选择器。

**学期周次不对**
- 用 `--start-date 2026-09-07` 指定开学第一周周一；App 预览页也可以直接改。
- 教务系统只给周次，不给校历；校历需要手工确认一次。

## 8. 免责声明

本项目是非官方工具，与龙岩学院无关。课表数据版权归学校教务系统所有。请遵守学校网络使用规定，不要高频请求；脚本默认一天只抓一次。
