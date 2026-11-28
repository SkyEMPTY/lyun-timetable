# -*- coding: utf-8 -*-
"""
lyun_schedule.py — 龙岩学院正方教务课表采集器

功能
----
1. 使用学号/密码登录 jw.lyun.edu.cn，抓取“个人课表查询”并保存为 JSON。
2. 复用登录 Cookie，后续每天运行通常不需要再次输入密码。
3. 也可以直接解析从浏览器“另存为”的课表 HTML（--html）。
4. --daemon 每天定时抓取，供 Windows 任务计划程序 / Linux cron 使用。
5. 输出的 JSON 可以在“龙院课表”安卓 App 的“从 JSON 导入”中导入。

用法
----
    pip install -r requirements.txt
    set LYUN_USERNAME=你的学号
    set LYUN_PASSWORD=你的密码
    python lyun_schedule.py --output schedule.json

    # 解析已保存的网页
    python lyun_schedule.py --html 个人课表查询.html --output schedule.json

    # 每天 07:00 抓取
    python lyun_schedule.py --daemon --time 07:00

注意
----
* 密码只用于向学校官方系统登录，不会发送到其他服务器。
* 若学校开启验证码/二次认证，脚本会提示改用“App 内登录后导出”或 Cookie 方式。
* 课表数据版权归龙岩学院教务系统，本项目仅用于个人学习与课表管理。
"""
from __future__ import annotations

import argparse
import base64
import json
import logging
import os
import random
import re
import sys
import time
from datetime import datetime, timedelta
from pathlib import Path

import requests
from bs4 import BeautifulSoup

BASE = "https://jw.lyun.edu.cn"
LOGIN_URL = BASE + "/jwglxt/xtgl/login_slogin.html"
PUBLIC_KEY_URL = BASE + "/jwglxt/xtgl/login_getPublicKey.html"
SCHEDULE_URL = BASE + "/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151&layout=default"

APP_DIR = Path.home() / ".lyun_timetable"
DEFAULT_COOKIES = APP_DIR / "cookies.json"
DEFAULT_OUTPUT = Path("schedule.json")
USER_AGENT = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
              "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")

log = logging.getLogger("lyun")


# ---------------------------------------------------------------------------
# 通用工具
# ---------------------------------------------------------------------------
def clean(text: str) -> str:
    return re.sub(r"\s+", " ", (text or "").replace("\xa0", " ")).strip()


def read_html_file(path: Path) -> str:
    raw = path.read_bytes()
    for encoding in ("utf-8-sig", "utf-8", "gb18030"):
        try:
            return raw.decode(encoding)
        except UnicodeDecodeError:
            continue
    return raw.decode("utf-8", errors="replace")


def b64_to_int(value: str) -> int:
    return int.from_bytes(base64.b64decode(value), "big")


def rsa_encrypt_password(password: str, modulus_b64: str, exponent_b64: str) -> str:
    """RSA PKCS#1 v1.5，与正方网页里的 RSAKey.encrypt 等价。"""
    modulus = b64_to_int(modulus_b64)
    exponent = b64_to_int(exponent_b64)
    key_len = (modulus.bit_length() + 7) // 8
    message = password.encode("utf-8")
    padding_len = key_len - len(message) - 3
    if padding_len < 8:
        raise ValueError("密码过长，无法使用 RSA 加密")
    rng = random.SystemRandom()
    padding = bytes(rng.randrange(1, 256) for _ in range(padding_len))
    block = b"\x00\x02" + padding + b"\x00" + message
    encrypted = pow(int.from_bytes(block, "big"), exponent, modulus)
    return base64.b64encode(encrypted.to_bytes(key_len, "big")).decode("ascii")


def parse_weeks(text: str) -> list[int]:
    text = (text or "").replace("（", "(").replace("）", ")")
    text = text.replace("，", ",").replace("、", ",").replace("；", ",")
    weeks: set[int] = set()
    for part in text.split(","):
        if not part.strip():
            continue
        odd = "单" in part
        even = "双" in part
        if "周" in part:
            part = part.split("周")[0]
        rest = part
        for a, b in re.findall(r"(\d+)\s*[-~—至]\s*(\d+)", part):
            for w in range(int(a), int(b) + 1):
                if odd and not even and w % 2 == 0:
                    continue
                if even and not odd and w % 2 == 1:
                    continue
                if 1 <= w <= 30:
                    weeks.add(w)
            rest = rest.replace(f"{a}", " ", 1).replace(f"{b}", " ", 1)
        for n in re.findall(r"\d+", rest):
            w = int(n)
            if odd and not even and w % 2 == 0:
                continue
            if even and not odd and w % 2 == 1:
                continue
            if 1 <= w <= 30:
                weeks.add(w)
    return sorted(weeks)


def default_start_for(term: str) -> str:
    """开学第一周周一：秋季学期取 9 月第一个周一，春季学期取 2 月 18 日后的周一。"""
    m = re.search(r"(\d{4})", term or "")
    year = int(m.group(1)) if m else datetime.now().year
    first = any(k in (term or "") for k in ("第1学期", "第一学期", "-1", "秋"))
    if not first and any(k in (term or "") for k in ("第2学期", "第二学期", "-2", "春")):
        year += 1
    if first or (not term and datetime.now().month >= 8):
        d = datetime(year, 9, 1)
        d += timedelta(days=(7 - d.weekday()) % 7)
        return d.strftime("%Y-%m-%d")
    d = datetime(year, 2, 18)
    d += timedelta(days=(7 - d.weekday()) % 7)
    return d.strftime("%Y-%m-%d")


# ---------------------------------------------------------------------------
# 登录
# ---------------------------------------------------------------------------
class LoginError(RuntimeError):
    pass


class CaptchaRequired(LoginError):
    pass


def load_cookies(session: requests.Session, path: Path) -> bool:
    if not path.exists():
        return False
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        for item in data:
            session.cookies.set(item["name"], item["value"],
                                domain=item.get("domain", "jw.lyun.edu.cn"),
                                path=item.get("path", "/"))
        log.info("已加载 Cookie：%s", path)
        return True
    except Exception as e:
        log.warning("读取 Cookie 失败：%s", e)
        return False


def save_cookies(session: requests.Session, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    data = [{"name": c.name, "value": c.value, "domain": c.domain, "path": c.path}
            for c in session.cookies]
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    try:
        os.chmod(path, 0o600)
    except Exception:
        pass


def login(session: requests.Session, username: str, password: str) -> None:
    log.info("正在登录教务系统：%s", username)
    r = session.get(LOGIN_URL, timeout=30)
    r.raise_for_status()

    token_match = re.search(r'id="csrftoken"[^>]*value="([^"]+)"', r.text)
    if not token_match:
        raise LoginError("登录页结构异常：找不到 csrftoken")
    csrftoken = token_match.group(1)

    field_match = re.search(r'id="mmsfjm"[^>]*value\s*=\s*"?([^"\s>]*)', r.text)
    encrypt_password = (field_match.group(1) if field_match else "1") != "0"

    key_resp = session.get(PUBLIC_KEY_URL, timeout=30)
    key_resp.raise_for_status()
    key = key_resp.json()
    modulus, exponent = key["modulus"], key["exponent"]

    mm = rsa_encrypt_password(password, modulus, exponent) if encrypt_password else password

    data = {
        "csrftoken": csrftoken,
        "language": "zh_CN",
        "yhm": username,
        "mm": mm,
    }
    headers = {
        "Referer": LOGIN_URL,
        "Origin": BASE,
        "X-Requested-With": "XMLHttpRequest",
        "User-Agent": USER_AGENT,
    }
    resp = session.post(LOGIN_URL, data=data, headers=headers, timeout=30, allow_redirects=True)
    resp.raise_for_status()

    soup = BeautifulSoup(resp.text, "lxml")
    tips = soup.select_one("#tips, #dlktsxx, .alert-danger")
    text = clean(tips.get_text(" ", strip=True)) if tips else ""
    if "验证码" in text or "yzm" in resp.url.lower():
        raise CaptchaRequired("登录需要验证码/二次认证，请先在 App 或浏览器登录后使用 Cookie 方式")
    if "用户名或密码" in text or "密码不正确" in text or "用户不存在" in text:
        raise LoginError(text or "用户名或密码不正确")
    if "login_slogin" in resp.url and "index_initMenu" not in resp.text:
        # 也可能是成功的 JS 跳转，继续用课表页验证
        log.debug("登录后仍停留在登录页，尝试访问课表确认")

    # 用课表页确认登录状态
    test = session.get(SCHEDULE_URL, timeout=30)
    if "login_slogin" in test.url or "kbgrid_table_0" not in test.text:
        if "验证码" in test.text:
            raise CaptchaRequired("登录需要验证码，请在 App 内登录后导出 Cookie")
        raise LoginError(text or "登录失败，请检查学号/密码或是否需要验证码")
    log.info("登录成功")


# ---------------------------------------------------------------------------
# 抓取与解析
# ---------------------------------------------------------------------------
def fetch_schedule_html(session: requests.Session) -> str:
    r = session.get(SCHEDULE_URL, timeout=30)
    r.raise_for_status()
    if "login_slogin" in r.url or "kbgrid_table_0" not in r.text:
        raise LoginError("登录状态已失效，请重新登录")
    return r.text


def parse_schedule_html(html: str, start_date: str | None = None,
                        total_weeks: int = 20, major: str = "", class_name: str = "") -> dict:
    soup = BeautifulSoup(html, "lxml")
    table = soup.select_one("#kbgrid_table_0")
    if table is None:
        raise ValueError("没有找到课表表格（#kbgrid_table_0），请确认页面已登录并显示课表")

    title_el = table.select_one(".timetable_title")
    title = clean(title_el.get_text(" ", strip=True)) if title_el else ""
    term_el = table.select_one(".timetable_title h6")
    term = clean(term_el.get_text(" ", strip=True)) if term_el else ""
    sid_match = re.search(r"学号[：:]\s*(\d+)", title)
    sid = sid_match.group(1) if sid_match else ""
    name_match = re.search(r"([\u4e00-\u9fa5]{2,4})的课表", title)
    name = name_match.group(1) if name_match else ""

    courses = []
    seen = set()
    for td in table.select("td[id]"):
        m = re.match(r"(\d+)-(\d+)$", td.get("id", ""))
        if not m:
            continue
        day = int(m.group(1))
        cell_start = int(m.group(2))
        for block in td.select("div.timetable_con"):
            title_node = block.select_one(".title")
            if not title_node:
                continue
            full_name = clean(title_node.get_text(" ", strip=True))
            if not full_name:
                continue
            ps = block.find_all("p")
            if len(ps) < 3:
                continue
            time_text = clean(ps[0].get_text(" ", strip=True))
            sec = re.search(r"\((\d+)\s*[-~—]\s*(\d+)\s*节\)", time_text)
            start = int(sec.group(1)) if sec else cell_start
            end = int(sec.group(2)) if sec else start + int(td.get("rowspan", "1")) - 1
            week_text = time_text.split(")", 1)[1] if ")" in time_text else time_text
            weeks = parse_weeks(week_text)
            if not weeks:
                weeks = list(range(1, total_weeks + 1))
            location = clean(ps[1].get_text(" ", strip=True))
            teacher = clean(ps[2].get_text(" ", strip=True))
            note = ""
            note_match = re.match(r"【([^】]*)】", full_name)
            if note_match:
                note = note_match.group(1)
                full_name = clean(full_name[note_match.end():])
            key = (full_name, teacher, location, day, start, end, tuple(weeks))
            if key in seen:
                continue
            seen.add(key)
            courses.append({
                "name": full_name,
                "teacher": teacher,
                "location": location,
                "day": day,
                "start": start,
                "end": end,
                "weeks": weeks,
                "note": note,
            })

    courses.sort(key=lambda c: (c["day"], c["start"], c["name"]))
    unique_names = sorted({c["name"] for c in courses})
    palette = {name: i % 8 for i, name in enumerate(unique_names)}
    for c in courses:
        c["color"] = palette[c["name"]]

    term = term or "本学期"
    start_date = start_date or default_start_for(term)
    return {
        "term": term,
        "student": {
            "name": name,
            "id": sid,
            "major": major,
            "className": class_name,
            "college": "龙岩学院",
        },
        "semester": {
            "name": term,
            "startDate": start_date,
            "totalWeeks": total_weeks,
        },
        "courses": courses,
        "source": "https://jw.lyun.edu.cn/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151",
        "generatedAt": datetime.now().isoformat(timespec="seconds"),
    }


def write_result(result: dict, output: Path) -> None:
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    log.info("已写入 %s（%d 个上课时段）", output, len(result["courses"]))


def existing_semester(output: Path) -> dict:
    try:
        data = json.loads(output.read_text(encoding="utf-8"))
        sem = data.get("semester") or {}
        return {
            "startDate": sem.get("startDate"),
            "totalWeeks": sem.get("totalWeeks"),
            "major": (data.get("student") or {}).get("major", ""),
            "className": (data.get("student") or {}).get("className", ""),
        }
    except Exception:
        return {}


# ---------------------------------------------------------------------------
# 主流程
# ---------------------------------------------------------------------------
def fetch_once(args, session: requests.Session) -> dict:
    old = existing_semester(Path(args.output))
    start_date = args.start_date or old.get("startDate")
    total_weeks = args.weeks or old.get("totalWeeks") or 20

    if args.html:
        html = read_html_file(Path(args.html))
    else:
        if not args.username or not args.password:
            if not load_cookies(session, Path(args.cookies)):
                raise LoginError("缺少学号/密码，也没有可用 Cookie。请设置 LYUN_USERNAME / LYUN_PASSWORD")
        else:
            load_cookies(session, Path(args.cookies))
        try:
            html = fetch_schedule_html(session)
        except LoginError:
            if not args.username or not args.password:
                raise
            login(session, args.username, args.password)
            save_cookies(session, Path(args.cookies))
            html = fetch_schedule_html(session)

    result = parse_schedule_html(
        html,
        start_date=start_date,
        total_weeks=int(total_weeks),
        major=args.major or old.get("major", ""),
        class_name=args.class_name or old.get("className", ""),
    )
    if not result["courses"]:
        raise RuntimeError("课表解析结果为空")
    write_result(result, Path(args.output))
    return result


def run_daemon(args) -> None:
    session = requests.Session()
    session.headers.update({"User-Agent": USER_AGENT})
    target = args.time
    try:
        hour, minute = [int(x) for x in target.split(":")]
    except Exception:
        raise SystemExit("--time 格式应为 HH:MM")
    log.info("守护模式启动，每天 %s 抓取；Ctrl+C 退出", target)
    first = True
    last_run_date = None
    while True:
        now = datetime.now()
        today = now.strftime("%Y-%m-%d")
        target_today = now.replace(hour=hour, minute=minute, second=0, microsecond=0)
        if first and args.now:
            next_run = now
        elif last_run_date != today and now >= target_today:
            next_run = now
        elif now < target_today:
            next_run = target_today
        else:
            next_run = target_today + timedelta(days=1)
        first = False
        wait = max(1, (next_run - now).total_seconds())
        log.info("下次抓取：%s", next_run.strftime("%Y-%m-%d %H:%M"))
        try:
            time.sleep(wait)
        except KeyboardInterrupt:
            return
        try:
            fetch_once(args, session)
            save_cookies(session, Path(args.cookies))
        except CaptchaRequired as e:
            log.error("需要人工认证：%s", e)
        except Exception as e:
            log.exception("抓取失败：%s", e)
        last_run_date = datetime.now().strftime("%Y-%m-%d")
        time.sleep(10)


def main() -> int:
    parser = argparse.ArgumentParser(description="龙岩学院正方教务课表采集器")
    parser.add_argument("--username", default=os.environ.get("LYUN_USERNAME", ""),
                        help="学号（也可用环境变量 LYUN_USERNAME）")
    parser.add_argument("--password", default=os.environ.get("LYUN_PASSWORD", ""),
                        help="密码（也可用环境变量 LYUN_PASSWORD）")
    parser.add_argument("--cookies", default=str(DEFAULT_COOKIES), help="Cookie 缓存文件")
    parser.add_argument("--output", default=str(DEFAULT_OUTPUT), help="输出的 JSON 文件")
    parser.add_argument("--html", help="解析已保存的课表 HTML（不联网）")
    parser.add_argument("--start-date", help="开学第一周周一，如 2026-09-07")
    parser.add_argument("--weeks", type=int, help="学期总周数，默认 20")
    parser.add_argument("--major", default="", help="专业名称，可选（首次导入时写入）")
    parser.add_argument("--class-name", default="", help="班级名称，可选（首次导入时写入）")
    parser.add_argument("--daemon", action="store_true", help="每天定时抓取")
    parser.add_argument("--time", default="07:00", help="守护模式抓取时间 HH:MM，默认 07:00")
    parser.add_argument("--now", action="store_true", help="守护模式启动时先抓取一次")
    parser.add_argument("-v", "--verbose", action="store_true")
    args = parser.parse_args()

    logging.basicConfig(level=logging.DEBUG if args.verbose else logging.INFO,
                        format="%(asctime)s %(levelname)s %(message)s")

    if args.daemon:
        run_daemon(args)
        return 0

    session = requests.Session()
    session.headers.update({"User-Agent": USER_AGENT})
    try:
        fetch_once(args, session)
        if not args.html:
            save_cookies(session, Path(args.cookies))
        return 0
    except CaptchaRequired as e:
        log.error("%s", e)
        log.error("请先在浏览器/手机 App 中登录，导出 Cookie 到 %s，再运行 --html 或复用 Cookie", args.cookies)
        return 3
    except Exception as e:
        log.error("失败：%s", e)
        if args.verbose:
            log.exception("详细信息")
        return 1


if __name__ == "__main__":
    sys.exit(main())
