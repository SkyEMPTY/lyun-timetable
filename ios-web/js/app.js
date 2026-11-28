(() => {
  'use strict';

  const PORTAL_URL = 'https://app.lyun.edu.cn/adminService/serviceHallIndex/admin/index';
  const STORAGE_KEY = 'lyun.timetable.pwa.v1';
  const DEFAULT_STARTS = ['08:00', '08:55', '10:00', '10:55', '14:30', '15:25', '16:20', '17:15', '19:00', '19:55', '20:50'];
  const DEFAULT_ENDS = ['08:45', '09:40', '10:45', '11:40', '15:15', '16:10', '17:05', '18:00', '19:45', '20:40', '21:35'];
  const COLOR_BG = ['#eaf1ff', '#e8f8f1', '#fff1e6', '#f4ebff', '#ffedf0', '#e8f7fa', '#fff7de', '#eef0ff'];
  const COLOR_FG = ['#23458f', '#146b56', '#945018', '#5d3a8c', '#963845', '#106474', '#7c5a0a', '#39428f'];
  const COLOR_BORDER = ['#3f6fe0', '#1b9c77', '#e07b2b', '#8a5bc8', '#de5b6c', '#178fa4', '#c29120', '#5a67d8'];
  const DAY_NAMES = ['', '周一', '周二', '周三', '周四', '周五', '周六', '周日'];
  const DAY_FULL = ['', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六', '星期日'];
  const SHORT_NAMES = [
    ['毛泽东思想和中国特色社会主义理论体系概论', '毛概'],
    ['习近平新时代中国特色社会主义思想概论', '习概'],
    ['大学生职业生涯规划与就业指导', '职业规划'],
    ['大学生心理健康教育', '心理健康'],
    ['思想道德与法治', '思修'],
    ['马克思主义基本原理', '马原'],
    ['中国近现代史纲要', '史纲'],
    ['高等数学', '高数'],
    ['线性代数', '线代'],
    ['概率论与数理统计', '概率论'],
    ['大学英语', '大英'],
    ['大学体育', '体育'],
    ['计算机基础', '计算机'],
    ['数据结构', '数据结构'],
    ['操作系统', '操作系统'],
    ['计算机网络', '计网'],
    ['数据库原理', '数据库'],
    ['软件工程', '软工']
  ];

  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

  let state = loadState();
  let tab = 'schedule';
  let week = state.week || currentWeekNumber();
  let toastTimer = null;

  function defaultState() {
    return {
      courses: [],
      memos: [],
      semester: {
        name: '尚未导入课表',
        startDate: isoDate(mondayOf(new Date())),
        totalWeeks: 20
      },
      student: { name: '', id: '', major: '', className: '', college: '龙岩学院' },
      settings: {
        showWeekend: false,
        reminderMinutes: 10,
        sectionStarts: DEFAULT_STARTS.slice(),
        sectionEnds: DEFAULT_ENDS.slice()
      },
      week: null,
      updatedAt: 0
    };
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return defaultState();
      const data = JSON.parse(raw);
      const base = defaultState();
      base.courses = Array.isArray(data.courses) ? data.courses.map(normalizeCourse).filter(Boolean) : [];
      base.memos = Array.isArray(data.memos) ? data.memos.map(normalizeMemo).filter(Boolean) : [];
      base.semester = Object.assign(base.semester, data.semester || {});
      base.student = Object.assign(base.student, data.student || {});
      const s = data.settings || {};
      base.settings.showWeekend = !!s.showWeekend;
      base.settings.reminderMinutes = clampInt(s.reminderMinutes, 1, 60, 10);
      if (Array.isArray(s.sectionStarts) && s.sectionStarts.length === 11) base.settings.sectionStarts = s.sectionStarts.slice();
      if (Array.isArray(s.sectionEnds) && s.sectionEnds.length === 11) base.settings.sectionEnds = s.sectionEnds.slice();
      base.week = Number.isFinite(+data.week) ? clampInt(data.week, 1, 40, currentWeekNumber(base)) : null;
      sortMemos(base.memos);
      return base;
    } catch (e) {
      return defaultState();
    }
  }

  function saveState() {
    state.updatedAt = Date.now();
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (e) {
      // Storage can be unavailable in private mode; the UI still works.
    }
  }

  function normalizeCourse(raw) {
    if (!raw || typeof raw !== 'object') return null;
    const name = String(raw.name || raw.courseName || raw.title || '').trim();
    if (!name) return null;
    const day = clampInt(raw.day, 1, 7, 1);
    let start = clampInt(raw.start != null ? raw.start : raw.startSection, 1, 11, 1);
    let end = clampInt(raw.end != null ? raw.end : raw.endSection, 1, 11, start);
    if (end < start) [start, end] = [end, start];
    let weeks = [];
    if (Array.isArray(raw.weeks)) {
      weeks = raw.weeks.map(n => parseInt(n, 10)).filter(n => n >= 1 && n <= 40);
    } else if (typeof raw.weeks === 'string') {
      weeks = parseWeeks(raw.weeks);
    } else if (raw.weeksText) {
      weeks = parseWeeks(raw.weeksText);
    } else if (raw.zcd) {
      weeks = parseWeeks(raw.zcd);
    }
    weeks = Array.from(new Set(weeks)).sort((a, b) => a - b);
    if (!weeks.length) weeks = Array.from({ length: 20 }, (_, i) => i + 1);
    return {
      id: raw.id || uid(),
      name,
      teacher: String(raw.teacher || '').trim(),
      location: String(raw.location || raw.room || '').trim(),
      note: String(raw.note || '').trim(),
      day,
      start,
      end,
      weeks,
      color: clampInt(raw.color, 0, 7, Math.abs(hash(name)) % 8)
    };
  }

  function normalizeMemo(raw) {
    if (!raw || typeof raw !== 'object') return null;
    const title = String(raw.title || raw.name || '').trim();
    if (!title) return null;
    let at = raw.remindAt;
    if (typeof at === 'string' && !/^\d+$/.test(at)) at = Date.parse(at);
    at = Number(at);
    if (!Number.isFinite(at) || at <= 0) return null;
    return {
      id: raw.id || uid(),
      title,
      note: String(raw.note || raw.content || '').trim(),
      remindAt: at,
      done: !!raw.done,
      color: clampInt(raw.color, 0, 7, Math.abs(hash(title)) % 8)
    };
  }

  function sortMemos(list) {
    list.sort((a, b) => {
      if (!!a.done !== !!b.done) return a.done ? 1 : -1;
      return a.remindAt - b.remindAt;
    });
  }

  function parseWeeks(input) {
    let s = String(input || '').replace(/[（）()]/g, '').replace(/周/g, '').replace(/\s+/g, '');
    if (!s) return [];
    let odd = false, even = false;
    if (s.includes('单')) { odd = true; s = s.replace(/单/g, ''); }
    if (s.includes('双')) { even = true; s = s.replace(/双/g, ''); }
    const set = new Set();
    s.split(/[,，、;；]+/).forEach(part => {
      part = part.replace(/[^0-9-]/g, '');
      if (!part) return;
      const range = part.match(/^(\d+)-(\d+)$/);
      if (range) {
        let a = parseInt(range[1], 10), b = parseInt(range[2], 10);
        if (a > b) [a, b] = [b, a];
        for (let i = a; i <= b; i++) if (i >= 1 && i <= 40) set.add(i);
      } else {
        const n = parseInt(part, 10);
        if (n >= 1 && n <= 40) set.add(n);
      }
    });
    let out = Array.from(set);
    if (odd && !even) out = out.filter(n => n % 2 === 1);
    if (even && !odd) out = out.filter(n => n % 2 === 0);
    return out.sort((a, b) => a - b);
  }

  function weeksText(weeks) {
    if (!weeks || !weeks.length) return '周次待定';
    const sorted = weeks.slice().sort((a, b) => a - b);
    const allOdd = sorted.every(n => n % 2 === 1);
    const allEven = sorted.every(n => n % 2 === 0);
    if (sorted.length >= 4 && (allOdd || allEven)) {
      let consecutive = true;
      for (let i = 1; i < sorted.length; i++) {
        if (sorted[i] - sorted[i - 1] !== 2) { consecutive = false; break; }
      }
      if (consecutive) return `${sorted[0]}-${sorted[sorted.length - 1]}周${allOdd ? '(单)' : '(双)'}`;
    }
    let out = [], i = 0;
    while (i < sorted.length) {
      const begin = sorted[i];
      let last = begin;
      while (i + 1 < sorted.length && sorted[i + 1] === last + 1) {
        i++;
        last = sorted[i];
      }
      out.push(begin === last ? String(begin) : `${begin}-${last}`);
      i++;
    }
    return out.join(', ') + '周';
  }

  function uid() {
    return 'c' + Date.now().toString(36) + Math.random().toString(36).slice(2, 8);
  }

  function hash(s) {
    let h = 0;
    for (let i = 0; i < s.length; i++) h = ((h << 5) - h + s.charCodeAt(i)) | 0;
    return h;
  }

  function clampInt(value, min, max, fallback) {
    const n = parseInt(value, 10);
    if (!Number.isFinite(n)) return fallback;
    return Math.min(max, Math.max(min, n));
  }

  function pad(n) { return String(n).padStart(2, '0'); }
  function isoDate(d) { return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; }
  function parseISO(s) {
    const m = String(s || '').match(/^(\d{4})-(\d{2})-(\d{2})$/);
    if (!m) return new Date();
    return new Date(+m[1], +m[2] - 1, +m[3], 0, 0, 0, 0);
  }
  function mondayOf(d) {
    const c = new Date(d.getFullYear(), d.getMonth(), d.getDate());
    const diff = (c.getDay() + 6) % 7;
    c.setDate(c.getDate() - diff);
    c.setHours(0, 0, 0, 0);
    return c;
  }
  function addDays(d, n) {
    const c = new Date(d.getFullYear(), d.getMonth(), d.getDate());
    c.setDate(c.getDate() + n);
    return c;
  }
  function currentWeekNumber(data = state) {
    const start = mondayOf(parseISO(data.semester.startDate));
    const now = mondayOf(new Date());
    const n = Math.floor((now - start) / 604800000) + 1;
    return Math.min(Math.max(n, 1), Math.max(1, Number(data.semester.totalWeeks) || 20));
  }
  function dateForWeekDay(w, day) {
    return addDays(parseISO(state.semester.startDate), (w - 1) * 7 + day - 1);
  }
  function weekRange(w) {
    const mon = addDays(parseISO(state.semester.startDate), (w - 1) * 7);
    const sun = addDays(mon, 6);
    return `${mon.getMonth() + 1}月${mon.getDate()}日 - ${sun.getMonth() + 1}月${sun.getDate()}日`;
  }
  function isToday(d) {
    const n = new Date();
    return d.getFullYear() === n.getFullYear() && d.getMonth() === n.getMonth() && d.getDate() === n.getDate();
  }
  function activeInWeek(c, w) { return c.weeks.includes(w); }

  function shortName(name) {
    for (const pair of SHORT_NAMES) if (name.includes(pair[0]) || pair[0].includes(name)) return pair[1];
    return name.length > 6 ? name.slice(0, 6) : name;
  }

  function escapeHtml(s) {
    return String(s == null ? '' : s)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function icon(name) {
    const paths = {
      calendar: '<rect x="3.5" y="5" width="17" height="16" rx="3"/><path d="M7.5 3.5v3M16.5 3.5v3M3.5 9.5h17"/><path d="M8 13h2M14 13h2M8 16.5h2M14 16.5h2"/>',
      book: '<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v16.5H6.5A2.5 2.5 0 0 0 4 22V5.5Z"/><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/>',
      note: '<path d="M5 3.5h14v12l-5 5H5v-17Z"/><path d="M19 15.5h-5v5M8 8h8M8 11.5h6"/>',
      user: '<circle cx="12" cy="8" r="3.6"/><path d="M4.5 21c.7-4 3.5-6 7.5-6s6.8 2 7.5 6"/>',
      plus: '<path d="M12 5v14M5 12h14"/>',
      import: '<path d="M12 3v12M7 10l5 5 5-5"/><path d="M5 17v2.5A1.5 1.5 0 0 0 6.5 21h11a1.5 1.5 0 0 0 1.5-1.5V17"/>',
      chevron: '<path d="m9 5 7 7-7 7"/>',
      clock: '<circle cx="12" cy="12" r="8.5"/><path d="M12 7v5l3.5 2"/>',
      check: '<path d="m5 12.5 4.2 4.2L19 6.8"/>',
      trash: '<path d="M4 7h16M9 7V4.5h6V7M6.5 7l1 13h9l1-13M10 11v5M14 11v5"/>',
      edit: '<path d="M4 20h4l11-11a2.8 2.8 0 0 0-4-4L4 16v4Z"/><path d="m13.5 6.5 4 4"/>',
      close: '<path d="M6 6l12 12M18 6 6 18"/>',
      arrowLeft: '<path d="M15 5 8 12l7 7"/>',
      arrowRight: '<path d="m9 5 7 7-7 7"/>',
      settings: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.9l.1.1-2.8 2.8-.1-.1a1.7 1.7 0 0 0-1.9-.3 1.7 1.7 0 0 0-1 1.5v.2h-4v-.2a1.7 1.7 0 0 0-1-1.5 1.7 1.7 0 0 0-1.9.3l-.1.1L4.2 17l.1-.1a1.7 1.7 0 0 0 .3-1.9 1.7 1.7 0 0 0-1.5-1H3v-4h.1a1.7 1.7 0 0 0 1.5-1 1.7 1.7 0 0 0-.3-1.9L4.2 7 7 4.2l.1.1a1.7 1.7 0 0 0 1.9.3 1.7 1.7 0 0 0 1-1.5V3h4v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.9-.3l.1-.1L19.8 7l-.1.1a1.7 1.7 0 0 0-.3 1.9 1.7 1.7 0 0 0 1.5 1h.1v4h-.1a1.7 1.7 0 0 0-1.5 1Z"/>',
      download: '<path d="M12 3v11M7.5 10l4.5 4.5 4.5-4.5"/><path d="M4.5 16.5V19A2 2 0 0 0 6.5 21h11a2 2 0 0 0 2-2v-2.5"/>',
      link: '<path d="M10 13.5a4 4 0 0 0 5.7 0l2.8-2.8a4 4 0 0 0-5.7-5.7L11.2 6.6"/><path d="M14 10.5a4 4 0 0 0-5.7 0l-2.8 2.8a4 4 0 0 0 5.7 5.7l1.6-1.6"/>',
      info: '<circle cx="12" cy="12" r="8.5"/><path d="M12 10.5V17M12 7.3v.3"/>',
      refresh: '<path d="M20 11a8 8 0 1 0-1 5"/><path d="M20 4.5V11h-6.5"/>',
      calendarPlus: '<rect x="3.5" y="5" width="17" height="16" rx="3"/><path d="M7.5 3.5v3M16.5 3.5v3M3.5 9.5h17M12 12.5v6M9 15.5h6"/>',
      file: '<path d="M6 3.5h8l4 4V20a.5.5 0 0 1-.5.5h-11A.5.5 0 0 1 6 20V4a.5.5 0 0 1 .5-.5Z"/><path d="M14 3.5V8h4"/>',
      chevronDown: '<path d="m6 9 6 6 6-6"/>'
    };
    return `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths[name] || ''}</svg>`;
  }

  function render() {
    if (state.courses.length) {
      week = Math.min(Math.max(week || 1, 1), Math.max(1, state.semester.totalWeeks));
    } else {
      week = 1;
    }
    renderHeader();
    renderMain();
    renderNav();
  }

  function renderHeader() {
    const header = $('#app-header');
    if (tab === 'schedule') {
      const has = state.courses.length > 0;
      const subtitle = has
        ? `${state.semester.name || '本学期'} · 第 ${week} 周 · ${state.courses.length} 门课`
        : '登录/导入后开始';
      header.innerHTML = `
        <div class="hero">
          <div class="hero-row">
            <div class="hero-title">
              <h1>${has ? '我的课表' : '龙院课表'}</h1>
              <p>${escapeHtml(subtitle)}</p>
            </div>
            <div class="hero-actions">
              ${has ? `<button class="pill-btn soft" data-action="import">${icon('import')}导入</button>` : ''}
              <button class="icon-btn primary" data-action="add-course" aria-label="添加课程">${icon('plus')}</button>
            </div>
          </div>
          ${has ? weekBar() : ''}
        </div>`;
    } else if (tab === 'courses') {
      header.innerHTML = `
        <div class="page-head">
          <div class="grow"><h1>课程</h1><p>${state.courses.length} 个上课时段</p></div>
          <button class="icon-btn primary" data-action="add-course" aria-label="添加课程">${icon('plus')}</button>
        </div>`;
    } else if (tab === 'memos') {
      const upcoming = state.memos.filter(m => !m.done && m.remindAt > Date.now()).length;
      header.innerHTML = `
        <div class="page-head">
          <div class="grow"><h1>备忘</h1><p>${state.memos.length ? `${state.memos.length} 条备忘 · ${upcoming} 个待提醒` : '暂无备忘'}</p></div>
          <button class="icon-btn" data-action="export-ics" aria-label="导出到日历">${icon('calendarPlus')}</button>
          <button class="icon-btn primary" data-action="add-memo" aria-label="添加备忘">${icon('plus')}</button>
        </div>`;
    } else {
      header.innerHTML = `
        <div class="page-head">
          <div class="grow"><h1>我的</h1><p>龙岩学院 · 非官方客户端</p></div>
          <button class="icon-btn" data-action="open-portal" aria-label="打开融合门户">${icon('link')}</button>
        </div>`;
    }
  }

  function weekBar() {
    const isCurrent = week === currentWeekNumber();
    return `
      <div class="week-card">
        <button class="week-arrow" data-action="week-prev" aria-label="上一周">${icon('arrowLeft')}</button>
        <div class="week-center">
          <strong>第 ${week} 周</strong>
          <span>${weekRange(week)}</span>
        </div>
        ${isCurrent ? `<span class="today-btn">本周</span>` : `<button class="today-btn" data-action="week-current">本周</button>`}
        <button class="week-arrow" data-action="week-next" aria-label="下一周">${icon('arrowRight')}</button>
      </div>`;
  }

  function renderMain() {
    const main = $('#app-main');
    let html = '';
    if (tab === 'schedule') html = renderSchedule();
    else if (tab === 'courses') html = renderCourses();
    else if (tab === 'memos') html = renderMemos();
    else html = renderSettings();
    main.innerHTML = html;
    main.scrollTop = 0;
  }

  function emptyArt() {
    return `
      <svg class="hero-art" viewBox="0 0 260 160" aria-hidden="true">
        <rect x="48" y="18" width="164" height="122" rx="22" fill="#eaf1ff"/>
        <rect x="62" y="34" width="136" height="94" rx="14" fill="#fff"/>
        <rect x="76" y="49" width="34" height="7" rx="3.5" fill="#bcd0ff"/>
        <rect x="76" y="63" width="108" height="5" rx="2.5" fill="#edf2fb"/>
        <rect x="76" y="73" width="80" height="5" rx="2.5" fill="#edf2fb"/>
        <rect x="76" y="89" width="50" height="24" rx="7" fill="#dce8ff"/>
        <rect x="132" y="89" width="50" height="24" rx="7" fill="#e8f8f1"/>
        <circle cx="204" cy="38" r="17" fill="#356df3"/>
        <path d="M196 38h16M204 30v16" stroke="#fff" stroke-width="2.3" stroke-linecap="round"/>
        <circle cx="55" cy="126" r="8" fill="#ffd9a8"/>
      </svg>`;
  }

  function renderSchedule() {
    if (!state.courses.length) {
      return `
        <div class="empty">
          ${emptyArt()}
          <h2>在 iPhone 上查看课表</h2>
          <p class="desc">Safari 版无法跨域读取融合门户。<br>从安卓 App 或 Python 导出 JSON 后，在下面导入即可。</p>
          <button class="primary-btn" data-action="import">${icon('import')}导入课表 JSON</button>
          <button class="link-btn" data-action="open-portal">打开融合门户登录</button>
          <div class="notice">登录融合门户本身可以在 Safari 完成，但浏览器不允许本页面读取它打开的教务页面。导入需要 JSON 文件或粘贴 JSON。</div>
          <p class="hint">也可以先手动添加课程，或点右上角 +。</p>
        </div>`;
    }
    return timetable();
  }

  function timetable() {
    const days = state.settings.showWeekend ? 7 : 5;
    const cols = `44px repeat(${days}, minmax(0, 1fr))`;
    const rowH = 62;
    let head = `<div class="tt-corner">节次<br>时间</div>`;
    for (let d = 1; d <= days; d++) {
      const date = dateForWeekDay(week, d);
      const today = isToday(date);
      head += `<div class="tt-day-head ${today ? 'today' : ''}">
        <b>${DAY_NAMES[d]}</b><span>${date.getMonth() + 1}/${date.getDate()}</span>
      </div>`;
    }

    let timeCol = '';
    for (let i = 0; i < 11; i++) {
      timeCol += `<div class="time-label" style="top:${i * rowH}px"><b>${i + 1}</b><span>${escapeHtml(state.settings.sectionStarts[i] || '')}</span></div>`;
    }

    let dayCols = '';
    for (let d = 1; d <= days; d++) {
      const date = dateForWeekDay(week, d);
      const list = state.courses.filter(c => c.day === d && activeInWeek(c, week));
      dayCols += `<div class="day-col ${isToday(date) ? 'today-col' : ''}">${layoutBlocks(list)}</div>`;
    }

    return `
      <div class="timetable-card ${days > 5 ? 'dense' : ''}">
        <div class="tt-head" style="grid-template-columns:${cols}">${head}</div>
        <div class="tt-grid" style="grid-template-columns:${cols};--rowh:${rowH}px">
          <div class="time-col">${timeCol}</div>
          ${dayCols}
        </div>
      </div>`;
  }

  function layoutBlocks(list) {
    if (!list.length) return '';
    const sorted = list.slice().sort((a, b) => a.start - b.start || a.end - b.end || a.name.localeCompare(b.name));
    const lanes = [];
    sorted.forEach(c => {
      let lane = lanes.findIndex(end => end <= c.start);
      if (lane < 0) { lane = lanes.length; lanes.push(c.end); }
      else lanes[lane] = c.end;
      c._lane = lane;
    });
    const count = Math.max(1, lanes.length);
    const rowH = 62;
    return sorted.map(c => {
      const top = (c.start - 1) * rowH + 3;
      const height = Math.max(rowH * (c.end - c.start + 1) - 6, 30);
      const left = (c._lane / count) * 100;
      const width = 100 / count;
      const small = height < 52 ? ' small' : '';
      return `<button class="course-block c${c.color % 8}${small}"
        style="top:${top}px;height:${height}px;left:calc(${left}% + 2px);width:calc(${width}% - 4px)"
        data-action="course" data-id="${escapeHtml(c.id)}"
        title="${escapeHtml(c.name)} · ${escapeHtml(c.location || '')}">
        <span class="cn">${escapeHtml(shortName(c.name))}</span>
        <span class="cr">${escapeHtml(c.location || '')}</span>
      </button>`;
    }).join('');
  }

  function renderCourses() {
    if (!state.courses.length) {
      return `<div class="empty" style="min-height:60dvh">
        <div class="hero-art" style="width:150px;display:flex;align-items:center;justify-content:center;height:150px;border-radius:50%;background:var(--primary-soft);color:var(--primary)">${icon('book')}</div>
        <h2>还没有课程</h2>
        <p class="desc">导入课表 JSON，或手动添加一门课。</p>
        <button class="primary-btn" data-action="import">${icon('import')}导入课表</button>
        <button class="link-btn" data-action="add-course">手动添加课程</button>
      </div>`;
    }
    const groups = new Map();
    state.courses.forEach(c => {
      if (!groups.has(c.name)) groups.set(c.name, []);
      groups.get(c.name).push(c);
    });
    const cards = Array.from(groups.entries()).map(([name, list]) => {
      const first = list[0];
      const times = list.map(c => `${DAY_NAMES[c.day]} ${c.start}-${c.end}节`).join(' · ');
      return `<button class="card course-card" data-action="course-group" data-name="${escapeHtml(name)}">
        <div class="course-icon c${first.color % 8}">${escapeHtml(shortName(name).slice(0, 2))}</div>
        <div class="course-main">
          <h3>${escapeHtml(name)}</h3>
          <p>${escapeHtml(first.teacher || '教师待定')}${first.location ? ' · ' + escapeHtml(first.location) : ''}</p>
          <div class="meta-line"><span class="dot"></span>${escapeHtml(times)}</div>
        </div>
        <span class="badge">${list.length} 个时段</span>
        ${icon('chevron')}
      </button>`;
    }).join('');
    return `<div class="list">${cards}</div>`;
  }

  function renderMemos() {
    if (!state.memos.length) {
      return `<div class="empty" style="min-height:58dvh">
        <div class="hero-art" style="width:150px;display:flex;align-items:center;justify-content:center;height:150px;border-radius:50%;background:var(--primary-soft);color:var(--primary)">${icon('note')}</div>
        <h2>还没有备忘</h2>
        <p class="desc">记录临时事项，自定义通知日期和时间。<br>iOS 建议导出到系统日历，提醒更可靠。</p>
        <button class="primary-btn" data-action="add-memo">${icon('plus')}添加备忘</button>
        <button class="link-btn" data-action="export-ics">导出到 iPhone 日历</button>
      </div>`;
    }
    const cards = state.memos.map(m => {
      const d = new Date(m.remindAt);
      return `<div class="card memo-card ${m.done ? 'done' : ''}" data-action="memo" data-id="${escapeHtml(m.id)}">
        <div class="memo-date c${m.color % 8}">
          <span class="m">${d.getMonth() + 1}月</span>
          <span class="d">${d.getDate()}</span>
          <span class="w">${DAY_NAMES[d.getDay() === 0 ? 7 : d.getDay()]}</span>
        </div>
        <div class="memo-main">
          <h3>${escapeHtml(m.title)}</h3>
          ${m.note ? `<p>${escapeHtml(m.note)}</p>` : ''}
          <div class="when">${icon('clock')}${escapeHtml(formatDateTime(m.remindAt))}</div>
        </div>
        <button class="check-btn ${m.done ? 'done' : ''}" data-action="toggle-memo" data-id="${escapeHtml(m.id)}" aria-label="${m.done ? '恢复' : '完成'}">${icon('check')}</button>
      </div>`;
    }).join('');
    return `<div class="list">${cards}
      <p class="hint" style="text-align:center;margin-top:8px">PWA 不能保证后台定时通知，点右上角日历导出更可靠。</p>
    </div>`;
  }

  function renderSettings() {
    const s = state.student || {};
    const hasStudent = !!(s.name || s.id);
    const profile = `
      <div class="profile-card" data-action="student-settings">
        <div class="profile-top">
          <div class="avatar">${hasStudent ? escapeHtml((s.name || '同').slice(0, 1)) : icon('user')}</div>
          <div>
            <div class="profile-name">${escapeHtml(s.name || '未导入学生信息')}</div>
            <div class="profile-id">${escapeHtml(s.id || '从课表 JSON 导入后显示')}</div>
          </div>
        </div>
        <div class="profile-detail">${hasStudent
          ? [s.college, s.major, s.className].filter(Boolean).map(escapeHtml).join(' · ')
          : '课表数据保存在本机浏览器，不上传服务器。'}</div>
      </div>`;

    const menu = (items) => `<div class="menu">${items.join('')}</div>`;
    const row = (iconName, title, sub, action, extra = '', danger = false) => `
      <button class="menu-row ${danger ? 'danger' : ''}" ${action ? `data-action="${action}"` : ''}>
        <span class="menu-icon">${icon(iconName)}</span>
        <span class="menu-col"><b>${title}</b>${sub ? `<span>${sub}</span>` : ''}</span>
        ${extra || icon('chevron')}
      </button>`;
    const switchRow = (title, sub, on) => `
      <button class="menu-row" data-action="toggle-weekend">
        <span class="menu-icon">${icon('calendar')}</span>
        <span class="menu-col"><b>${title}</b><span>${sub}</span></span>
        <span class="switch ${on ? 'on' : ''}"><i></i></span>
      </button>`;

    return `
      ${profile}
      <div class="section-title">课表</div>
      ${menu([
        row('import', '导入课表 JSON', '从安卓 App / Python 导出后导入', 'import'),
        row('link', '打开融合门户', '登录用；浏览器不能自动读取课表', 'open-portal'),
        row('book', '课程管理', `${state.courses.length} 个上课时段`, 'tab-courses'),
        row('calendar', '学期设置', `${state.semester.startDate} · ${state.semester.totalWeeks} 周`, 'semester-settings'),
        switchRow('显示周末', '5 天 / 7 天切换', state.settings.showWeekend)
      ])}
      <div class="section-title">提醒</div>
      ${menu([
        row('clock', '课前提醒', `提前 ${state.settings.reminderMinutes} 分钟`, 'reminder-settings'),
        row('settings', '作息时间', '逐节自定义上下课时间', 'section-times'),
        row('calendarPlus', '导出到 iPhone 日历', '课程和备忘都会带系统提醒', 'export-ics')
      ])}
      <div class="section-title">数据</div>
      ${menu([
        row('user', '个人资料', '姓名、学号、学院', 'student-settings'),
        row('file', '导出 JSON 备份', '用于换机或导入电脑', 'export-json'),
        row('info', '关于龙院课表', 'iPhone Safari 版', 'about'),
        row('trash', '清除本机数据', '不会影响学校账号', 'clear-data', '', true)
      ])}
      <p class="footer-note">龙院课表 · iPhone Safari 版<br>非官方客户端，仅作个人学习使用<br>课表来自学校教务系统，请以官方为准</p>`;
  }

  function renderNav() {
    const items = [
      ['schedule', 'calendar', '课表'],
      ['courses', 'book', '课程'],
      ['memos', 'note', '备忘'],
      ['settings', 'user', '我的']
    ];
    $('#bottom-nav').innerHTML = items.map(([id, ic, label]) => `
      <button class="nav-item ${tab === id ? 'active' : ''}" data-action="tab" data-tab="${id}">
        ${icon(ic)}<span>${label}</span>
      </button>`).join('');
  }

  function showSheet(html) {
    const sheet = $('#sheet');
    sheet.innerHTML = `<div class="handle"></div>${html}`;
    sheet.classList.remove('hidden');
    $('#overlay').classList.remove('hidden');
    sheet.scrollTop = 0;
  }

  function closeSheet() {
    $('#sheet').classList.add('hidden');
    $('#overlay').classList.add('hidden');
  }

  function sheetHeader(title, sub) {
    return `<div class="sheet-head">
      <div class="grow"><h2>${escapeHtml(title)}</h2>${sub ? `<p>${escapeHtml(sub)}</p>` : ''}</div>
      <button class="sheet-close" data-action="close-sheet" aria-label="关闭">${icon('close')}</button>
    </div>`;
  }

  function toast(message) {
    const el = $('#toast');
    el.textContent = message;
    el.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove('show'), 2600);
  }

  function openCourseDetail(id) {
    const c = state.courses.find(x => x.id === id);
    if (!c) return;
    showSheet(`
      ${sheetHeader(c.name, `${c.teacher || '教师待定'} · ${c.location || '教室待定'}`)}
      <div class="info-list">
        <div class="info-row">${icon('calendar')}<span class="label">上课时间</span><span class="value">${DAY_FULL[c.day]} 第 ${c.start}-${c.end} 节</span></div>
        <div class="info-row">${icon('clock')}<span class="label">具体时间</span><span class="value">${escapeHtml(state.settings.sectionStarts[c.start - 1])} - ${escapeHtml(state.settings.sectionEnds[c.end - 1])}</span></div>
        <div class="info-row">${icon('book')}<span class="label">周次</span><span class="value">${escapeHtml(weeksText(c.weeks))}</span></div>
        ${c.note ? `<div class="info-row">${icon('info')}<span class="label">备注</span><span class="value">${escapeHtml(c.note)}</span></div>` : ''}
      </div>
      <div class="actions-row">
        <button class="btn soft" data-action="edit-course" data-id="${escapeHtml(c.id)}">${icon('edit')}编辑</button>
        <button class="btn danger" data-action="delete-course" data-id="${escapeHtml(c.id)}">${icon('trash')}删除</button>
      </div>`);
  }

  function openCourseGroup(name) {
    const list = state.courses.filter(c => c.name === name);
    if (!list.length) return;
    const rows = list.map(c => `
      <button class="menu-row" data-action="course" data-id="${escapeHtml(c.id)}">
        <span class="menu-icon c${c.color % 8}" style="border-radius:11px">${icon('clock')}</span>
        <span class="menu-col"><b>${DAY_NAMES[c.day]} 第 ${c.start}-${c.end} 节</b><span>${escapeHtml(weeksText(c.weeks))} · ${escapeHtml(c.location || '教室待定')}</span></span>
        ${icon('chevron')}
      </button>`).join('');
    showSheet(`
      ${sheetHeader(name, `${list.length} 个上课时段`)}
      <div class="menu">${rows}</div>
      <div class="actions-row"><button class="btn primary" data-action="add-course">${icon('plus')}添加同一门课</button></div>`);
  }

  function openCourseForm(course) {
    const c = course ? Object.assign({}, course) : {
      name: '', teacher: '', location: '', note: '',
      day: 1, start: 1, end: 2, weeks: Array.from({ length: 16 }, (_, i) => i + 1), color: 0
    };
    const dayOptions = Array.from({ length: 7 }, (_, i) => i + 1)
      .map(d => `<option value="${d}" ${c.day === d ? 'selected' : ''}>${DAY_FULL[d]}</option>`).join('');
    const secOptions = (selected) => Array.from({ length: 11 }, (_, i) => i + 1)
      .map(n => `<option value="${n}" ${selected === n ? 'selected' : ''}>第 ${n} 节</option>`).join('');
    const colors = COLOR_BG.map((bg, i) => `
      <button type="button" class="color-dot ${i === c.color % 8 ? 'selected' : ''}" data-action="pick-color" data-color="${i}" style="background:${bg}" aria-label="颜色 ${i + 1}"></button>`).join('');
    showSheet(`
      ${sheetHeader(course ? '编辑课程' : '添加课程', '周次支持 1-16、1-16单、1,3,5 等写法')}
      <form data-form="course">
        <input type="hidden" name="id" value="${escapeHtml(c.id || '')}">
        <input type="hidden" name="color" id="course-color" value="${c.color % 8}">
        <div class="field"><label>课程名称</label><input class="input" name="name" required maxlength="40" value="${escapeHtml(c.name)}" placeholder="如：数据结构"></div>
        <div class="two-col">
          <div class="field"><label>教师</label><input class="input" name="teacher" maxlength="20" value="${escapeHtml(c.teacher)}" placeholder="选填"></div>
          <div class="field"><label>教室</label><input class="input" name="location" maxlength="30" value="${escapeHtml(c.location)}" placeholder="选填"></div>
        </div>
        <div class="two-col">
          <div class="field"><label>星期</label><select class="input" name="day">${dayOptions}</select></div>
          <div class="field"><label>周次</label><input class="input" name="weeks" value="${escapeHtml(weeksText(c.weeks))}" placeholder="1-16"></div>
        </div>
        <div class="two-col">
          <div class="field"><label>开始节</label><select class="input" name="start">${secOptions(c.start)}</select></div>
          <div class="field"><label>结束节</label><select class="input" name="end">${secOptions(c.end)}</select></div>
        </div>
        <div class="field"><label>颜色</label><div class="color-row">${colors}</div></div>
        <div class="field"><label>备注</label><textarea class="input" name="note" maxlength="120" placeholder="选填">${escapeHtml(c.note)}</textarea></div>
        <div class="form-actions"><button class="btn primary" type="submit">${course ? '保存修改' : '添加课程'}</button></div>
      </form>`);
  }

  function openMemoForm(memo) {
    const m = memo ? Object.assign({}, memo) : { title: '', note: '', remindAt: Date.now() + 3600000 };
    showSheet(`
      ${sheetHeader(memo ? '编辑备忘' : '添加备忘', '到点后建议使用系统日历接收提醒')}
      <form data-form="memo">
        <input type="hidden" name="id" value="${escapeHtml(m.id || '')}">
        <div class="field"><label>事项标题</label><input class="input" name="title" required maxlength="40" value="${escapeHtml(m.title)}" placeholder="如：提交实验报告"></div>
        <div class="field"><label>备注</label><textarea class="input" name="note" maxlength="200" placeholder="选填">${escapeHtml(m.note)}</textarea></div>
        <div class="field"><label>通知时间</label><input class="input" type="datetime-local" name="remindAt" value="${toLocalInput(m.remindAt)}" required></div>
        <p class="field-help">Safari 网页不能像原生 App 那样保证后台定时通知。保存后可点右上角日历图标，把全部事项导出到 iPhone 日历，由系统提醒。</p>
        <div class="form-actions">
          ${memo ? `<button class="btn danger" type="button" data-action="delete-memo" data-id="${escapeHtml(m.id)}">${icon('trash')}删除</button>` : ''}
          <button class="btn primary" type="submit">${memo ? '保存修改' : '保存备忘'}</button>
        </div>
      </form>`);
  }

  function openImportSheet() {
    showSheet(`
      ${sheetHeader('导入课表', '从安卓版 / Python 导出的 JSON 导入')}
      <div class="notice">iPhone Safari 不允许网页读取融合门户打开的教务页面，所以这里没有“自动登录抓取”。请用安卓 App 或电脑端 Python 导出 JSON，再传到此 iPhone。</div>
      <div class="import-box">
        <b style="font-size:13px">选择 JSON 文件</b>
        <p>支持安卓版“导出 JSON”、Python 采集器输出。<br>可通过隔空投送、微信文件或 iCloud Drive 传到手机。</p>
        <button class="btn primary" data-action="pick-file">${icon('file')}选择 JSON 文件</button>
      </div>
      <div class="field" style="margin-top:16px">
        <label>或者粘贴 JSON 内容</label>
        <textarea class="input" id="json-paste" placeholder='{"courses":[...],"semester":{...}}'></textarea>
      </div>
      <div class="actions-row">
        <button class="btn soft" data-action="import-paste">导入粘贴内容</button>
        <button class="btn outline" data-action="open-portal">${icon('link')}打开门户</button>
      </div>
      <p class="field-help" style="margin-top:14px">门户登录和课表读取仍然是学校官方页面；本 App 只负责展示已导出的数据。</p>`);
  }

  function openReminderSettings() {
    showSheet(`
      ${sheetHeader('课前提醒', '单位：分钟')}
      <form data-form="reminder">
        <div class="field"><label>提前多少分钟</label><input class="input" type="number" min="1" max="60" name="minutes" value="${state.settings.reminderMinutes}" required></div>
        <p class="field-help">导出到 iPhone 日历后，每个课程事件会带这个提前量的系统提醒。网页本身不保证后台通知。</p>
        <div class="form-actions"><button class="btn primary" type="submit">保存</button></div>
      </form>`);
  }

  function openSemesterSettings() {
    showSheet(`
      ${sheetHeader('学期设置', '开学第一周请选择周一')}
      <form data-form="semester">
        <div class="field"><label>学期名称</label><input class="input" name="name" value="${escapeHtml(state.semester.name)}" placeholder="如：2026-2027 第1学期"></div>
        <div class="two-col">
          <div class="field"><label>开学第一周周一</label><input class="input" type="date" name="startDate" value="${escapeHtml(state.semester.startDate)}" required></div>
          <div class="field"><label>总周数</label><input class="input" type="number" name="totalWeeks" min="1" max="40" value="${state.semester.totalWeeks}" required></div>
        </div>
        <div class="form-actions"><button class="btn primary" type="submit">保存</button></div>
      </form>`);
  }

  function openSectionTimes() {
    const rows = Array.from({ length: 11 }, (_, i) => `
      <div class="section-time-row">
        <b>第 ${i + 1} 节</b>
        <input type="time" name="start${i}" value="${escapeHtml(state.settings.sectionStarts[i])}" required>
        <span>至</span>
        <input type="time" name="end${i}" value="${escapeHtml(state.settings.sectionEnds[i])}" required>
      </div>`).join('');
    showSheet(`
      ${sheetHeader('作息时间', '逐节自定义上下课时间')}
      <form data-form="section-times">
        <div class="menu" style="padding:2px 14px">${rows}</div>
        <div class="form-actions">
          <button class="btn outline" type="button" data-action="reset-section-times">恢复默认</button>
          <button class="btn primary" type="submit">保存</button>
        </div>
      </form>`);
  }

  function openStudentSettings() {
    const s = state.student;
    showSheet(`
      ${sheetHeader('个人资料', '可手动修改，导入 JSON 会覆盖')}
      <form data-form="student">
        <div class="field"><label>姓名</label><input class="input" name="name" value="${escapeHtml(s.name)}"></div>
        <div class="field"><label>学号</label><input class="input" name="id" value="${escapeHtml(s.id)}"></div>
        <div class="field"><label>学院</label><input class="input" name="college" value="${escapeHtml(s.college)}"></div>
        <div class="two-col">
          <div class="field"><label>专业</label><input class="input" name="major" value="${escapeHtml(s.major)}"></div>
          <div class="field"><label>班级</label><input class="input" name="className" value="${escapeHtml(s.className)}"></div>
        </div>
        <div class="form-actions"><button class="btn primary" type="submit">保存</button></div>
      </form>`);
  }

  function openAbout() {
    showSheet(`
      ${sheetHeader('关于龙院课表', 'iPhone Safari 版 · PWA')}
      <div class="info-list">
        <div class="info-row">${icon('info')}<span class="label">版本</span><span class="value">1.0 Web</span></div>
        <div class="info-row">${icon('user')}<span class="label">性质</span><span class="value">非官方客户端</span></div>
        <div class="info-row">${icon('link')}<span class="label">数据来源</span><span class="value">龙岩学院教务系统</span></div>
      </div>
      <p class="field-help">没有 Mac/Xcode 时无法生成可安装的 iOS IPA。这个版本是 Safari 网页 App，可“添加到主屏幕”。受浏览器同源策略限制，不能自动读取融合门户内的课表，需要导入安卓版或 Python 导出的 JSON。课表和备忘只保存在本机 localStorage，不上传服务器。</p>
      <p class="field-help" style="margin-top:10px">原生 iOS 版（自动登录融合门户、WKWebView 抓取课表）需要 Mac + Xcode 或 TestFlight 云构建；如以后具备条件可再做。</p>`);
  }

  function toggleMemo(id) {
    const m = state.memos.find(x => x.id === id);
    if (!m) return;
    m.done = !m.done;
    sortMemos(state.memos);
    saveState();
    render();
    toast(m.done ? '已标记完成' : '已恢复');
  }

  function importJson(text) {
    let payload;
    try {
      payload = JSON.parse(text);
    } catch (e) {
      toast('JSON 解析失败，请检查文件内容');
      return false;
    }
    const data = payload && payload.data && payload.data.courses ? payload.data : payload;
    if (!data || (!Array.isArray(data.courses) && !Array.isArray(data.memos))) {
      toast('不是有效的课表 JSON：缺少 courses');
      return false;
    }
    const rawCourses = Array.isArray(data.courses) ? data.courses : [];
    const courses = rawCourses.map(normalizeCourse).filter(Boolean);
    if (!courses.length && !Array.isArray(data.memos)) {
      toast('没有读到课程');
      return false;
    }
    state.courses = courses;
    if (Array.isArray(data.memos)) {
      state.memos = data.memos.map(normalizeMemo).filter(Boolean);
      sortMemos(state.memos);
    }
    if (data.student) state.student = Object.assign({ name: '', id: '', major: '', className: '', college: '龙岩学院' }, data.student);
    if (data.semester) state.semester = Object.assign({}, state.semester, data.semester);
    if (data.settings) {
      if (Array.isArray(data.settings.sectionStarts) && data.settings.sectionStarts.length === 11) {
        state.settings.sectionStarts = data.settings.sectionStarts.slice();
      }
      if (Array.isArray(data.settings.sectionEnds) && data.settings.sectionEnds.length === 11) {
        state.settings.sectionEnds = data.settings.sectionEnds.slice();
      }
      if (Number.isFinite(+data.settings.reminderMinutes)) {
        state.settings.reminderMinutes = clampInt(data.settings.reminderMinutes, 1, 60, 10);
      }
      if (typeof data.settings.showWeekend === 'boolean') state.settings.showWeekend = data.settings.showWeekend;
    }
    state.courses = courses;
    state.week = currentWeekNumber();
    week = state.week;
    saveState();
    closeSheet();
    tab = 'schedule';
    render();
    toast(`已导入 ${courses.length} 个课程时段`);
    return true;
  }

  function handleFile(file) {
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      importJson(String(reader.result || ''));
      $('#file-input').value = '';
    };
    reader.onerror = () => toast('文件读取失败');
    reader.readAsText(file, 'utf-8');
  }

  function download(filename, content, type) {
    const blob = new Blob([content], { type: type || 'application/octet-stream' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  function exportJson() {
    const payload = {
      app: '龙院课表 PWA',
      version: 1,
      exportedAt: new Date().toISOString(),
      student: state.student,
      semester: state.semester,
      courses: state.courses,
      memos: state.memos,
      settings: state.settings
    };
    download('lyun-timetable-backup.json', JSON.stringify(payload, null, 2), 'application/json;charset=utf-8');
    toast('已导出 JSON 备份');
  }

  function formatDateTime(ms) {
    const d = new Date(ms);
    return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 ${pad(d.getHours())}:${pad(d.getMinutes())}`;
  }

  function toLocalInput(ms) {
    const d = new Date(ms);
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
  }

  function timeToMinutes(t) {
    const m = String(t || '').match(/^(\d{1,2}):(\d{2})$/);
    if (!m) return null;
    return (+m[1]) * 60 + (+m[2]);
  }

  function eventDate(date, time) {
    const mins = timeToMinutes(time);
    if (mins == null) return null;
    return new Date(date.getFullYear(), date.getMonth(), date.getDate(), Math.floor(mins / 60), mins % 60, 0, 0);
  }

  function icsDate(d) {
    return d.toISOString().replace(/[-:]/g, '').replace(/\.\d{3}Z$/, 'Z');
  }

  function icsEsc(s) {
    return String(s == null ? '' : s)
      .replace(/\\/g, '\\\\').replace(/\n/g, '\\n').replace(/,/g, '\\,').replace(/;/g, '\\;');
  }

  function icsFold(line) {
    const out = [];
    while (line.length > 72) {
      out.push(line.slice(0, 72));
      line = ' ' + line.slice(72);
    }
    out.push(line);
    return out.join('\r\n');
  }

  function buildICS() {
    const now = new Date();
    const stamp = icsDate(now);
    const lines = [
      'BEGIN:VCALENDAR',
      'VERSION:2.0',
      'PRODID:-//LYUN Timetable//iPhone Web//CN',
      'CALSCALE:GREGORIAN',
      'METHOD:PUBLISH',
      'X-WR-CALNAME:龙院课表',
      'X-WR-TIMEZONE:Asia/Shanghai'
    ];
    const startWeek = Math.max(1, currentWeekNumber());
    const endWeek = Math.min(Math.max(1, state.semester.totalWeeks), startWeek + 7);
    for (let w = startWeek; w <= endWeek; w++) {
      for (const c of state.courses) {
        if (!activeInWeek(c, w)) continue;
        const date = dateForWeekDay(w, c.day);
        const start = eventDate(date, state.settings.sectionStarts[c.start - 1]);
        const end = eventDate(date, state.settings.sectionEnds[c.end - 1]);
        if (!start || !end || end <= start) continue;
        lines.push('BEGIN:VEVENT');
        lines.push(`UID:${icsEsc(c.id)}-${w}@lyun-timetable`);
        lines.push(`DTSTAMP:${stamp}`);
        lines.push(`DTSTART:${icsDate(start)}`);
        lines.push(`DTEND:${icsDate(end)}`);
        lines.push(`SUMMARY:${icsEsc(c.name)}`);
        lines.push(`LOCATION:${icsEsc(c.location || '')}`);
        lines.push(`DESCRIPTION:${icsEsc(`${c.teacher || '教师待定'}\\n${weeksText(c.weeks)}`)}`);
        lines.push('BEGIN:VALARM');
        lines.push('ACTION:DISPLAY');
        lines.push(`DESCRIPTION:${icsEsc(`上课提醒：${c.name}`)}`);
        lines.push(`TRIGGER:-PT${state.settings.reminderMinutes}M`);
        lines.push('END:VALARM');
        lines.push('END:VEVENT');
      }
    }
    for (const m of state.memos) {
      if (m.done || m.remindAt <= Date.now()) continue;
      const start = new Date(m.remindAt);
      const end = new Date(m.remindAt + 15 * 60000);
      lines.push('BEGIN:VEVENT');
      lines.push(`UID:${icsEsc(m.id)}@lyun-memo`);
      lines.push(`DTSTAMP:${stamp}`);
      lines.push(`DTSTART:${icsDate(start)}`);
      lines.push(`DTEND:${icsDate(end)}`);
      lines.push(`SUMMARY:${icsEsc('备忘：' + m.title)}`);
      lines.push(`DESCRIPTION:${icsEsc(m.note || '')}`);
      lines.push('BEGIN:VALARM');
      lines.push('ACTION:DISPLAY');
      lines.push(`DESCRIPTION:${icsEsc('备忘提醒：' + m.title)}`);
      lines.push('TRIGGER:-PT0M');
      lines.push('END:VALARM');
      lines.push('END:VEVENT');
    }
    lines.push('END:VCALENDAR');
    return lines.map(icsFold).join('\r\n');
  }

  function exportICS() {
    if (!state.courses.length && !state.memos.length) {
      toast('还没有课表或备忘');
      return;
    }
    download('lyun-timetable.ics', buildICS(), 'text/calendar;charset=utf-8');
    toast('已生成日历文件，打开后添加到“日历”');
  }

  function openPortal() {
    window.open(PORTAL_URL, '_blank', 'noopener');
    toast('已打开融合门户；浏览器不会把课表自动传回本页');
  }

  function handleClick(e) {
    const actionEl = e.target.closest('[data-action]');
    if (!actionEl) return;
    const action = actionEl.dataset.action;
    const id = actionEl.dataset.id;

    switch (action) {
      case 'tab':
        tab = actionEl.dataset.tab;
        closeSheet();
        render();
        break;
      case 'tab-courses':
        tab = 'courses';
        closeSheet();
        render();
        break;
      case 'week-prev':
        if (week > 1) { week--; state.week = week; saveState(); renderHeader(); renderMain(); }
        break;
      case 'week-next':
        if (week < state.semester.totalWeeks) { week++; state.week = week; saveState(); renderHeader(); renderMain(); }
        break;
      case 'week-current':
        week = currentWeekNumber();
        state.week = week;
        saveState();
        renderHeader();
        renderMain();
        break;
      case 'import':
        openImportSheet();
        break;
      case 'pick-file':
        $('#file-input').click();
        break;
      case 'import-paste': {
        const text = ($('#json-paste') || {}).value || '';
        if (!text.trim()) { toast('先粘贴 JSON 内容'); break; }
        importJson(text);
        break;
      }
      case 'open-portal':
        openPortal();
        break;
      case 'add-course':
        openCourseForm(null);
        break;
      case 'course':
        openCourseDetail(id);
        break;
      case 'course-group':
        openCourseGroup(actionEl.dataset.name);
        break;
      case 'edit-course':
        openCourseForm(state.courses.find(c => c.id === id));
        break;
      case 'delete-course': {
        const c = state.courses.find(x => x.id === id);
        if (!c) break;
        if (!confirm(`删除“${c.name}”这个时段？`)) break;
        state.courses = state.courses.filter(x => x.id !== id);
        saveState();
        closeSheet();
        render();
        toast('已删除课程');
        break;
      }
      case 'add-memo':
        openMemoForm(null);
        break;
      case 'memo':
        openMemoForm(state.memos.find(m => m.id === id));
        break;
      case 'toggle-memo':
        toggleMemo(id);
        break;
      case 'delete-memo': {
        const m = state.memos.find(x => x.id === id);
        if (!m) break;
        if (!confirm(`删除“${m.title}”？`)) break;
        state.memos = state.memos.filter(x => x.id !== id);
        saveState();
        closeSheet();
        render();
        toast('已删除备忘');
        break;
      }
      case 'reminder-settings':
        openReminderSettings();
        break;
      case 'semester-settings':
        openSemesterSettings();
        break;
      case 'section-times':
        openSectionTimes();
        break;
      case 'student-settings':
        openStudentSettings();
        break;
      case 'about':
        openAbout();
        break;
      case 'export-ics':
        exportICS();
        break;
      case 'export-json':
        exportJson();
        break;
      case 'clear-data':
        if (confirm('清除本机课表、备忘和设置？此操作不可恢复。')) {
          localStorage.removeItem(STORAGE_KEY);
          location.reload();
        }
        break;
      case 'toggle-weekend':
        state.settings.showWeekend = !state.settings.showWeekend;
        saveState();
        render();
        break;
      case 'close-sheet':
        closeSheet();
        break;
      case 'pick-color': {
        const color = actionEl.dataset.color;
        $$('.color-dot').forEach(el => el.classList.remove('selected'));
        actionEl.classList.add('selected');
        const input = $('#course-color');
        if (input) input.value = color;
        break;
      }
      case 'reset-section-times':
        state.settings.sectionStarts = DEFAULT_STARTS.slice();
        state.settings.sectionEnds = DEFAULT_ENDS.slice();
        saveState();
        openSectionTimes();
        toast('已恢复默认作息');
        break;
      default:
        break;
    }
  }

  function handleSubmit(e) {
    const form = e.target;
    const name = form.dataset.form;
    if (!name) return;
    e.preventDefault();
    const fd = new FormData(form);

    if (name === 'course') {
      const title = String(fd.get('name') || '').trim();
      if (!title) { toast('请填写课程名称'); return; }
      const start = clampInt(fd.get('start'), 1, 11, 1);
      const end = clampInt(fd.get('end'), 1, 11, start);
      const weeks = parseWeeks(fd.get('weeks'));
      const course = normalizeCourse({
        id: fd.get('id') || uid(),
        name: title,
        teacher: fd.get('teacher'),
        location: fd.get('location'),
        note: fd.get('note'),
        day: fd.get('day'),
        start: Math.min(start, end),
        end: Math.max(start, end),
        weeks: weeks.length ? weeks : Array.from({ length: 20 }, (_, i) => i + 1),
        color: fd.get('color')
      });
      if (!course) { toast('课程信息不完整'); return; }
      const wasEmpty = state.courses.length === 0;
      const idx = state.courses.findIndex(c => c.id === course.id);
      if (idx >= 0) state.courses[idx] = course;
      else state.courses.push(course);
      if (wasEmpty) {
        state.week = currentWeekNumber();
        week = state.week;
      }
      saveState();
      closeSheet();
      render();
      toast(idx >= 0 ? '已保存课程' : '已添加课程');
      return;
    }

    if (name === 'memo') {
      const title = String(fd.get('title') || '').trim();
      if (!title) { toast('请填写事项标题'); return; }
      const at = new Date(String(fd.get('remindAt') || '')).getTime();
      if (!Number.isFinite(at) || at <= Date.now()) { toast('通知时间需要晚于现在'); return; }
      const oldId = fd.get('id');
      const memo = normalizeMemo({
        id: oldId || uid(),
        title,
        note: fd.get('note'),
        remindAt: at,
        done: oldId ? (state.memos.find(m => m.id === oldId) || {}).done : false
      });
      const idx = state.memos.findIndex(m => m.id === memo.id);
      if (idx >= 0) state.memos[idx] = memo;
      else state.memos.push(memo);
      sortMemos(state.memos);
      saveState();
      closeSheet();
      render();
      toast(idx >= 0 ? '已保存备忘' : '已添加备忘');
      return;
    }

    if (name === 'reminder') {
      state.settings.reminderMinutes = clampInt(fd.get('minutes'), 1, 60, 10);
      saveState();
      closeSheet();
      render();
      toast('已保存提醒设置');
      return;
    }

    if (name === 'semester') {
      const start = String(fd.get('startDate') || '');
      if (!/^\d{4}-\d{2}-\d{2}$/.test(start)) { toast('请选择开学日期'); return; }
      state.semester.name = String(fd.get('name') || '本学期').trim() || '本学期';
      state.semester.startDate = start;
      state.semester.totalWeeks = clampInt(fd.get('totalWeeks'), 1, 40, 20);
      state.week = currentWeekNumber();
      week = state.week;
      saveState();
      closeSheet();
      render();
      toast('已保存学期设置');
      return;
    }

    if (name === 'student') {
      state.student = {
        name: String(fd.get('name') || '').trim(),
        id: String(fd.get('id') || '').trim(),
        college: String(fd.get('college') || '').trim(),
        major: String(fd.get('major') || '').trim(),
        className: String(fd.get('className') || '').trim()
      };
      saveState();
      closeSheet();
      render();
      toast('已保存个人资料');
      return;
    }

    if (name === 'section-times') {
      const starts = [], ends = [];
      for (let i = 0; i < 11; i++) {
        const start = String(fd.get(`start${i}`) || '');
        const end = String(fd.get(`end${i}`) || '');
        if (!start || !end) { toast(`第 ${i + 1} 节时间不完整`); return; }
        if (timeToMinutes(start) >= timeToMinutes(end)) { toast(`第 ${i + 1} 节结束时间应晚于开始时间`); return; }
        starts.push(start);
        ends.push(end);
      }
      state.settings.sectionStarts = starts;
      state.settings.sectionEnds = ends;
      saveState();
      closeSheet();
      render();
      toast('已保存作息时间');
    }
  }

  function init() {
    $('#overlay').addEventListener('click', closeSheet);
    document.addEventListener('click', handleClick);
    document.addEventListener('submit', handleSubmit);
    document.addEventListener('keydown', e => { if (e.key === 'Escape') closeSheet(); });
    $('#file-input').addEventListener('change', e => handleFile(e.target.files && e.target.files[0]));
    render();
    if ('serviceWorker' in navigator) {
      window.addEventListener('load', () => {
        navigator.serviceWorker.register('./sw.js').catch(() => {});
      });
    }
  }

  init();
})();
