package com.lyun.timetable;

import android.content.Context;
import android.net.Uri;

import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import com.tom_roush.pdfbox.text.TextPosition;

import java.io.InputStream;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts text from a text-based PDF and turns timetable-like cells into courses.
 *
 * <p>Scanned/image-only PDFs need OCR and are intentionally rejected with a clear
 * message. PDFBox's text coordinates are used to map cells to weekday columns.</p>
 */
public final class PdfCourseParser {

    private static final Pattern DAY = Pattern.compile("(?:星期|周)([一二三四五六日天])");
    private static final Pattern SECTION = Pattern.compile("(\\d{1,2})\\s*[-~—至]\\s*(\\d{1,2})\\s*节");
    private static final Pattern WEEKS = Pattern.compile("(\\d{1,2}(?:\\s*[-~—至]\\s*\\d{1,2})?\\s*周)");
    private static final Pattern TERM = Pattern.compile("20\\d{2}\\s*[-—~至]\\s*20\\d{2}\\s*学年\\s*第?\\s*[一二三1-3]\\s*学期");
    private static final Pattern STUDENT_ID = Pattern.compile("学\\s*号\\s*[：:]?\\s*(\\d{6,20})");
    private static final Pattern STUDENT_NAME = Pattern.compile("姓\\s*名\\s*[：:]?\\s*([\\u4e00-\\u9fa5]{2,5})");
    private static final Pattern TITLE_NAME = Pattern.compile("([\\u4e00-\\u9fa5]{2,5})课表");
    private static final Pattern ROOM = Pattern.compile("(楼|室|馆|场|校区|机房|实验|教室|东肖|文虎|博学|厚德|敏学|文[0-9]|理[0-9]|A[0-9]|B[0-9])");
    private static final Pattern TEACHER_FIELD = Pattern.compile("教\\s*师\\s*[:：]\\s*([^/\\s]+)");
    private static final Pattern PLACE_FIELD = Pattern.compile("(?:场地|教室|地点)\\s*[:：]\\s*([^/]+)");

    private PdfCourseParser() {
    }

    public static CourseParser.ParseResult parsePdf(Context context, Uri uri) throws Exception {
        PDFBoxResourceLoader.init(context.getApplicationContext());
        InputStream in = context.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("无法读取 PDF 文件");
        PDDocument doc = null;
        try {
            doc = PDDocument.load(in);
            PositionStripper stripper = new PositionStripper();
            stripper.setSortByPosition(true);
            stripper.getText(doc);
            List<Row> rows = buildRows(stripper.positions);
            if (rows.isEmpty()) throw new Exception("PDF 没有可提取的文字（可能是扫描图片版）");
            String globalText = joinRows(rows);
            Map<Integer, Double> dayCenters = findDayCenters(rows);
            List<Line> lines = buildColumnLines(rows, dayCenters);
            if (lines.isEmpty()) throw new Exception("PDF 没有可提取的文字（可能是扫描图片版）");
            CourseParser.ParseResult result = parseLines(lines, dayCenters, globalText);
            if (result.courses.isEmpty()) {
                throw new Exception("PDF 中没有识别到课程；目前支持文字版课表 PDF，扫描图片版暂不支持");
            }
            return result;
        } finally {
            if (doc != null) {
                try { doc.close(); } catch (Exception ignored) { }
            }
            try { in.close(); } catch (Exception ignored) { }
        }
    }

    private static CourseParser.ParseResult parseLines(List<Line> lines, Map<Integer, Double> dayCenters,
                                                       String all) {
        CourseParser.ParseResult result = new CourseParser.ParseResult();
        String term = findTerm(all);
        result.semester = new Semester();
        result.semester.name = term.isEmpty() ? "本学期" : term;
        result.semester.startDate = Semester.defaultStartFor(result.semester.name);
        result.semester.totalWeeks = 20;
        Matcher sid = STUDENT_ID.matcher(all);
        if (sid.find()) result.student.id = sid.group(1);
        Matcher sname = STUDENT_NAME.matcher(all);
        if (sname.find()) {
            result.student.name = sname.group(1);
        } else {
            Matcher titleName = TITLE_NAME.matcher(all);
            if (titleName.find() && !"课程".equals(titleName.group(1))) {
                result.student.name = titleName.group(1);
            }
        }

        double columnWidth = dayCenters.size() >= 2 ? averageGap(dayCenters) : 100;
        Map<String, Course> unique = new LinkedHashMap<>();
        int color = 0;

        for (Line line : lines) {
            if (!hasSection(line.text) || !hasWeeks(line.text)) continue;
            int day = line.day;
            if (day == 0) day = dayFromText(line.text);
            if (day == 0 && !dayCenters.isEmpty()) day = nearestDay(line.centerX(), dayCenters);
            if (day == 0) continue;

            List<Line> before = nearby(lines, line, dayCenters, columnWidth, true);
            List<Line> after = nearby(lines, line, dayCenters, columnWidth, false);

            String text = line.text;
            int sectionStart = sectionStart(text);
            int sectionEnd = sectionEnd(text);
            if (sectionStart < 1) continue;

            String prefix = text.substring(0, Math.max(0, firstSectionIndex(text))).trim();
            String name = cleanName(prefix);
            if (name.length() < 2) name = findName(before);
            if (name.length() < 2) continue;
            name = cleanName(name);
            if (name.isEmpty()) continue;

            List<Integer> weeks = CourseParser.parseWeeks(weekPortion(text), 40);
            if (weeks.isEmpty()) {
                for (Line near : before) weeks = CourseParser.parseWeeks(weekPortion(near.text), 40);
                for (Line near : after) {
                    if (!weeks.isEmpty()) break;
                    weeks = CourseParser.parseWeeks(weekPortion(near.text), 40);
                }
            }
            if (weeks.isEmpty()) weeks = CourseParser.parseWeeks("1-16周", result.semester.totalWeeks);
            int maxWeek = 0;
            for (int w : weeks) maxWeek = Math.max(maxWeek, w);
            result.semester.totalWeeks = Math.max(result.semester.totalWeeks, maxWeek);

            StringBuilder context = new StringBuilder(text);
            for (Line near : after) context.append(near.text);
            String teacher = firstField(TEACHER_FIELD, context.toString());
            String room = firstField(PLACE_FIELD, context.toString());
            if (teacher.isEmpty()) {
                for (Line near : after) {
                    String t = near.text;
                    if (t.contains("教师") || t.contains("老师") || t.matches(".*师\\s*[:：].*")) {
                        teacher = cleanTeacher(t);
                        if (!teacher.isEmpty()) break;
                    }
                }
            }
            if (room.isEmpty()) {
                for (Line near : after) {
                    String t = near.text;
                    if (t.contains("场地") || t.contains("教室") || t.contains("地点")) {
                        room = cleanRoom(t);
                        if (!room.isEmpty()) break;
                    }
                }
            }

            Course c = new Course();
            c.name = name;
            c.teacher = teacher;
            c.location = room;
            c.day = day;
            c.start = Math.min(sectionStart, sectionEnd);
            c.end = Math.max(sectionStart, sectionEnd);
            c.weeks = weeks;
            c.color = color++ % Ui.COURSE_BG.length;
            String key = c.name + "|" + c.day + "|" + c.start + "|" + c.end + "|" + weeks;
            if (!unique.containsKey(key)) unique.put(key, c);
            if (maxWeek >= 1) result.semester.totalWeeks = Math.max(result.semester.totalWeeks, maxWeek);
        }

        result.courses.addAll(unique.values());
        if (result.courses.isEmpty()) return result;

        Collections.sort(result.courses, new Comparator<Course>() {
            @Override
            public int compare(Course a, Course b) {
                if (a.day != b.day) return a.day - b.day;
                if (a.start != b.start) return a.start - b.start;
                return a.name.compareTo(b.name);
            }
        });
        for (Course c : result.courses) if (c.day >= 6) result.showWeekend = true;
        if (result.semester.totalWeeks < 1) result.semester.totalWeeks = 20;
        return result;
    }

    private static List<Line> nearby(List<Line> all, Line anchor, Map<Integer, Double> dayCenters,
                                    double columnWidth, boolean above) {
        List<Line> out = new ArrayList<>();
        int idx = all.indexOf(anchor);
        if (idx < 0) return out;
        int step = above ? -1 : 1;
        double lastY = anchor.y;
        int found = 0;
        for (int i = idx + step; i >= 0 && i < all.size() && found < 3; i += step) {
            Line l = all.get(i);
            if (l.page != anchor.page) break;
            if (Math.abs(l.y - lastY) > 36) break;
            if (!dayCenters.isEmpty() && !sameColumn(l, anchor, dayCenters, columnWidth)) continue;
            if (isHeader(l.text)) break;
            if (hasSection(l.text) && hasWeeks(l.text)) break;
            if (l.text.trim().isEmpty()) continue;
            out.add(l);
            found++;
            lastY = l.y;
        }
        return out;
    }

    private static boolean sameColumn(Line a, Line b, Map<Integer, Double> centers, double width) {
        if (a.day > 0 && b.day > 0) return a.day == b.day;
        int da = nearestDay(a.centerX(), centers);
        int db = nearestDay(b.centerX(), centers);
        return da == db && Math.abs(a.centerX() - b.centerX()) < width * 0.75;
    }

    private static Map<Integer, Double> findDayCenters(List<Row> rows) {
        for (Row row : rows) {
            List<Line> segments = makeGapSegments(row.positions, 16);
            int count = 0;
            StringBuilder rowText = new StringBuilder();
            for (Line line : segments) rowText.append(line.text).append(' ');
            for (int d = 1; d <= 7; d++) {
                if (rowText.indexOf("星期" + dayChar(d)) >= 0 || rowText.indexOf("周" + dayChar(d)) >= 0) count++;
            }
            if (count < 3) continue;
            Map<Integer, Double> centers = new LinkedHashMap<>();
            for (Line line : segments) {
                for (int d = 1; d <= 7; d++) {
                    if ((line.text.contains("星期" + dayChar(d)) || line.text.contains("周" + dayChar(d)))
                            && !centers.containsKey(d)) {
                        centers.put(d, line.centerX());
                    }
                }
            }
            if (centers.size() < 3) {
                for (Line line : segments) {
                    if (line.text.length() < 3 || line.x2 <= line.x1) continue;
                    List<Integer> order = new ArrayList<>();
                    Matcher dm = DAY.matcher(line.text);
                    while (dm.find()) {
                        int d = dayFromText("周" + dm.group(1));
                        if (d >= 1 && d <= 7 && !order.contains(d)) order.add(d);
                    }
                    if (order.size() >= 3) {
                        centers.clear();
                        for (int i = 0; i < order.size(); i++) {
                            double x = line.x1 + (line.x2 - line.x1) * (i + 0.5) / order.size();
                            centers.put(order.get(i), x);
                        }
                    }
                }
            }
            if (centers.size() >= 3) return centers;
        }
        return new LinkedHashMap<>();
    }

    private static double averageGap(Map<Integer, Double> centers) {
        List<Double> xs = new ArrayList<>(centers.values());
        Collections.sort(xs);
        if (xs.size() < 2) return 100;
        return (xs.get(xs.size() - 1) - xs.get(0)) / (xs.size() - 1);
    }

    private static int nearestDay(double x, Map<Integer, Double> centers) {
        int best = 0;
        double bestDist = Double.MAX_VALUE;
        for (Map.Entry<Integer, Double> e : centers.entrySet()) {
            double dist = Math.abs(e.getValue() - x);
            if (dist < bestDist) { bestDist = dist; best = e.getKey(); }
        }
        return best;
    }

    private static boolean hasSection(String s) { return SECTION.matcher(s).find(); }
    private static boolean hasWeeks(String s) { return WEEKS.matcher(s).find(); }

    private static String weekPortion(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        Matcher m = WEEKS.matcher(s);
        while (m.find()) {
            sb.append(m.group()).append(' ');
            int end = Math.min(s.length(), m.end() + 3);
            String tail = s.substring(m.end(), end);
            if (tail.contains("单")) sb.append("单 ");
            else if (tail.contains("双")) sb.append("双 ");
        }
        return sb.toString();
    }

    private static int firstSectionIndex(String s) {
        Matcher m = SECTION.matcher(s);
        return m.find() ? m.start() : 0;
    }

    private static int sectionStart(String s) {
        Matcher m = SECTION.matcher(s);
        return m.find() ? safeInt(m.group(1)) : 0;
    }

    private static int sectionEnd(String s) {
        Matcher m = SECTION.matcher(s);
        return m.find() ? safeInt(m.group(2)) : 0;
    }

    private static int dayFromText(String s) {
        Matcher m = DAY.matcher(s);
        if (!m.find()) return 0;
        String c = m.group(1);
        if (c.equals("一")) return 1;
        if (c.equals("二")) return 2;
        if (c.equals("三")) return 3;
        if (c.equals("四")) return 4;
        if (c.equals("五")) return 5;
        if (c.equals("六")) return 6;
        return 7;
    }

    private static String findName(List<Line> before) {
        StringBuilder out = new StringBuilder();
        int parts = 0;
        for (Line l : before) {
            String t = cleanName(l.text);
            if (t.length() < 2 || t.length() > 30 || hasSection(t) || hasWeeks(t) || isRoom(t)
                    || t.contains(":") || t.contains("：") || t.contains("/") || t.contains(".")
                    || t.matches(".*\\d{2,}.*")
                    || t.contains("教师") || t.contains("场地") || t.contains("校区")
                    || t.contains("教学班") || t.contains("考核")
                    || t.contains("学分") || t.contains("学时") || isHeader(t)) {
                break;
            }
            out.insert(0, t);
            parts++;
            if (parts >= 3) break;
        }
        return out.toString();
    }

    private static String cleanName(String s) {
        if (s == null) return "";
        s = s.replaceAll("\\(?\\s*\\d{1,2}\\s*[-~—至]\\s*\\d{1,2}\\s*节\\s*\\)?", " ")
                .replaceAll("\\d{1,2}(\\s*[-~—至]\\s*\\d{1,2})?\\s*周(\\([单双]\\))?", " ")
                .replaceAll("(星期|周)[一二三四五六日天]", " ")
                .replaceAll("[：:，,。;；\\s]+", " ")
                .trim();
        return CourseParser.cleanName(s);
    }

    private static boolean isRoom(String s) {
        return s != null && ROOM.matcher(s).find();
    }

    private static boolean isHeader(String s) {
        if (s == null) return true;
        String t = s.replaceAll("\\s+", "");
        if (t.isEmpty()) return true;
        if (t.contains("时间段") || t.contains("节次") || t.contains("上午")
                || t.contains("下午") || t.contains("晚上")) return true;
        return t.matches("(星期|周)[一二三四五六日天](.*)");
    }

    private static String firstField(Pattern pattern, String text) {
        if (text == null) return "";
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group(1).trim() : "";
    }

    private static String cleanRoom(String s) {
        if (s == null) return "";
        return s.replaceAll("^.*?(?:场地|教室|地点)\\s*[:：]?\\s*", "")
                .replaceAll("/.*$", "").trim();
    }

    private static boolean isLikelyTeacher(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.contains("教师") || t.contains("老师")) return true;
        return t.matches("[\\u4e00-\\u9fa5]{2,4}(\\s*[,，、/]\\s*[\\u4e00-\\u9fa5]{2,4})*") && !isRoom(t);
    }

    private static String cleanTeacher(String s) {
        if (s == null) return "";
        String t = s.replaceAll("/.*$", "").trim();
        t = t.replaceAll("^.*?(?:任课教师|教师|老师)\\s*[:：]?\\s*", "");
        if (t.equals(s.replaceAll("/.*$", "").trim())) {
            t = t.replaceAll("^.*?师\\s*[:：]\\s*", "");
        }
        return t.trim();
    }

    private static String findTerm(String text) {
        Matcher m = TERM.matcher(text);
        return m.find() ? m.group().replaceAll("\\s+", "") : "";
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    private static String dayChar(int day) {
        return new String[]{"", "一", "二", "三", "四", "五", "六", "日"}[Math.max(1, Math.min(7, day))];
    }

    private static String joinRows(List<Row> rows) {
        StringBuilder sb = new StringBuilder();
        for (Row row : rows) {
            for (Pos p : row.positions) sb.append(p.text);
            sb.append('\n');
        }
        return sb.toString();
    }

    private static List<Row> buildRows(List<Pos> positions) {
        if (positions.isEmpty()) return new ArrayList<>();
        Collections.sort(positions, new Comparator<Pos>() {
            @Override
            public int compare(Pos a, Pos b) {
                if (a.page != b.page) return a.page - b.page;
                if (Math.abs(a.y - b.y) > 2.5) return Double.compare(a.y, b.y);
                return Double.compare(a.x, b.x);
            }
        });
        List<Row> rows = new ArrayList<>();
        List<Pos> current = new ArrayList<>();
        int page = positions.get(0).page;
        double y = positions.get(0).y;
        for (Pos p : positions) {
            if (p.page != page || Math.abs(p.y - y) > 3.2) {
                if (!current.isEmpty()) rows.add(new Row(page, y, current));
                current = new ArrayList<>();
                page = p.page;
                y = p.y;
            }
            current.add(p);
            y = (y * Math.max(0, current.size() - 1) + p.y) / Math.max(1, current.size());
        }
        if (!current.isEmpty()) rows.add(new Row(page, y, current));
        return rows;
    }

    /** Uses the weekday header row to map x coordinates to columns. */
    private static List<Line> buildColumnLines(List<Row> rows, Map<Integer, Double> centers) {
        List<Line> out = new ArrayList<>();
        if (centers.isEmpty()) {
            for (Row row : rows) out.addAll(makeGapSegments(row.positions, 11));
            return out;
        }
        double gap = averageGap(centers);
        double leftBoundary = -1, rightBoundary = Double.MAX_VALUE;
        for (Map.Entry<Integer, Double> e : centers.entrySet()) {
            leftBoundary = leftBoundary < 0 ? e.getValue() : Math.min(leftBoundary, e.getValue());
            rightBoundary = Math.max(rightBoundary, e.getValue());
        }
        leftBoundary -= gap * 0.5;
        rightBoundary += gap * 0.5;
        for (Row row : rows) {
            Map<Integer, List<Pos>> byDay = new LinkedHashMap<>();
            for (Pos p : row.positions) {
                double cx = p.x + p.w / 2;
                if (cx < leftBoundary || cx > rightBoundary) continue;
                int day = nearestDay(cx, centers);
                if (day == 0) continue;
                List<Pos> list = byDay.computeIfAbsent(day, k -> new ArrayList<>());
                list.add(p);
            }
            for (Map.Entry<Integer, List<Pos>> e : byDay.entrySet()) {
                Line line = makeLine(e.getValue(), e.getKey());
                if (!line.text.isEmpty()) out.add(line);
            }
        }
        Collections.sort(out, new Comparator<Line>() {
            @Override
            public int compare(Line a, Line b) {
                if (a.page != b.page) return a.page - b.page;
                if (Math.abs(a.y - b.y) > 2.5) return Double.compare(a.y, b.y);
                return a.day - b.day;
            }
        });
        return out;
    }

    private static List<Line> makeGapSegments(List<Pos> pos, double threshold) {
        List<Line> out = new ArrayList<>();
        Collections.sort(pos, new Comparator<Pos>() {
            @Override
            public int compare(Pos a, Pos b) { return Double.compare(a.x, b.x); }
        });
        List<Pos> segment = new ArrayList<>();
        double lastEnd = -1;
        for (Pos p : pos) {
            if (!segment.isEmpty() && p.x - lastEnd > threshold) {
                out.add(makeLine(segment, 0));
                segment = new ArrayList<>();
            }
            segment.add(p);
            lastEnd = Math.max(lastEnd, p.x + p.w);
        }
        if (!segment.isEmpty()) out.add(makeLine(segment, 0));
        return out;
    }

    private static Line makeLine(List<Pos> pos) {
        return makeLine(pos, 0);
    }

    private static Line makeLine(List<Pos> pos, int day) {
        Collections.sort(pos, new Comparator<Pos>() {
            @Override
            public int compare(Pos a, Pos b) { return Double.compare(a.x, b.x); }
        });
        StringBuilder sb = new StringBuilder();
        double lastEnd = -1;
        double font = 10;
        List<Chunk> chunks = new ArrayList<>();
        for (Pos p : pos) {
            if (p.text == null) continue;
            String t = p.text;
            if (t.trim().isEmpty()) continue;
            if (lastEnd >= 0 && p.x - lastEnd > Math.max(2, font * 0.25)) sb.append(' ');
            sb.append(t);
            chunks.add(new Chunk(t, p.x, p.w));
            lastEnd = p.x + p.w;
            font = p.size > 0 ? p.size : font;
        }
        String text = sb.toString().replaceAll("\\s+", " ").trim();
        double minX = pos.isEmpty() ? 0 : pos.get(0).x;
        double maxX = 0;
        for (Pos p : pos) maxX = Math.max(maxX, p.x + p.w);
        return new Line(text, minX, maxX, pos.get(0).y, pos.get(0).page, day, chunks);
    }

    private static class Row {
        final int page;
        final double y;
        final List<Pos> positions;
        Row(int page, double y, List<Pos> positions) {
            this.page = page; this.y = y; this.positions = positions;
        }
    }

    private static class Pos {
        final int page;
        final double x, y, w, size;
        final String text;
        Pos(int page, double x, double y, double w, double size, String text) {
            this.page = page; this.x = x; this.y = y; this.w = w; this.size = size; this.text = text;
        }
    }

    private static class Chunk {
        final String text;
        final double x, w;
        Chunk(String text, double x, double w) { this.text = text; this.x = x; this.w = w; }
    }

    private static class Line {
        final String text;
        final double x1, x2, y;
        final int page, day;
        final List<Chunk> chunks;
        Line(String text, double x1, double x2, double y, int page, int day, List<Chunk> chunks) {
            this.text = text; this.x1 = x1; this.x2 = x2; this.y = y;
            this.page = page; this.day = day; this.chunks = chunks;
        }
        double centerX() { return (x1 + x2) / 2; }
    }

    private static class PositionStripper extends PDFTextStripper {
        final List<Pos> positions = new ArrayList<>();
        PositionStripper() throws java.io.IOException { super(); }

        @Override
        protected void processTextPosition(TextPosition text) {
            String u = text.getUnicode();
            if (u != null && !u.isEmpty()) {
                positions.add(new Pos(getCurrentPageNo(), text.getXDirAdj(), text.getYDirAdj(),
                        text.getWidthDirAdj(), text.getFontSizeInPt(), u));
            }
        }
    }
}
