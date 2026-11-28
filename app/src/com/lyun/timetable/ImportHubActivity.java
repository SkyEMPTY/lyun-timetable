package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * One import module for the three supported sources:
 * fusion portal, JSON backup/export, and text-based PDF.
 */
public class ImportHubActivity extends Activity {

    private static final int REQ_JSON = 701;
    private static final int REQ_PDF = 702;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);

        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(titleCol, tlp);
        titleCol.addView(Ui.text(this, "导入课表", 19, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, "三种方式，任选一种", 9.8f, Ui.MUTED, false));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 28));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout intro = new LinearLayout(this);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 18)));
        intro.setPadding(Ui.dp(this, 16), Ui.dp(this, 15), Ui.dp(this, 16), Ui.dp(this, 15));
        content.addView(intro);
        intro.addView(Ui.text(this, "导入前会先预览", 15, Ui.PRIMARY, true));
        TextView introText = Ui.text(this,
                "确认课程、开学日期和总周数后才写入本机。已有课表会被覆盖，但可以在“课程”里继续编辑。",
                11.2f, 0xFF4C6085, false);
        introText.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams itlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itlp.topMargin = Ui.dp(this, 6);
        intro.addView(introText, itlp);

        addSectionTitle(content, "选择导入方式");

        content.addView(option(
                IconView.Kind.SHARE,
                "融合门户登录",
                "登录学校统一身份认证，自动识别教务课表",
                "推荐",
                v -> {
                    startActivity(new Intent(this, LoginWebActivity.class));
                    finish();
                }));

        content.addView(option(
                IconView.Kind.IMPORT,
                "JSON 文件",
                "从安卓版 / Python 导出的 JSON 备份导入",
                "文件",
                v -> pickJson()));

        content.addView(option(
                IconView.Kind.NOTE,
                "PDF 课表",
                "识别文字版 PDF 中的课程、教师、教室和周次",
                "PDF",
                v -> pickPdf()));

        TextView pdfTip = Ui.text(this,
                "PDF 说明：支持教务系统导出的文字版 PDF；扫描件/图片版 PDF 需要 OCR，目前暂不支持。",
                10.2f, Ui.FAINT, false);
        pdfTip.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptlp.topMargin = Ui.dp(this, 14);
        content.addView(pdfTip, ptlp);

        TextView footer = Ui.text(this, "课表数据只保存在本机，不上传服务器", 10.2f, Ui.FAINT, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(this, 26);
        content.addView(footer, flp);

        setContentView(root);
    }

    private void addSectionTitle(LinearLayout parent, String text) {
        TextView title = Ui.text(this, text, 11.5f, Ui.MUTED, true);
        title.setLetterSpacing(0.07f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 22);
        lp.bottomMargin = Ui.dp(this, 8);
        parent.addView(title, lp);
    }

    private View option(IconView.Kind kind, String title, String subtitle, String badge,
                        View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.ripple(Ui.SURFACE, Ui.dp(this, 18), 0x12356DF3));
        card.setPadding(Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        card.setElevation(Ui.dp(this, 0.8f));
        card.setClickable(true);
        card.setOnClickListener(click);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(this, 10);
        card.setLayoutParams(clp);

        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 14)));
        IconView icon = new IconView(this, kind, Ui.PRIMARY);
        iconBox.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        card.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colp.leftMargin = Ui.dp(this, 12);
        card.addView(col, colp);
        TextView t = Ui.text(this, title, 14.5f, Ui.TEXT, true);
        col.addView(t);
        TextView sub = Ui.text(this, subtitle, 10.5f, Ui.MUTED, false);
        sub.setMaxLines(2);
        sub.setLineSpacing(Ui.dp(this, 2), 1f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 4);
        col.addView(sub, slp);

        if (badge != null && !badge.isEmpty()) {
            TextView b = Ui.text(this, badge, 9.5f, Ui.PRIMARY, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
            b.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.leftMargin = Ui.dp(this, 6);
            card.addView(b, blp);
        }
        return card;
    }

    private void pickJson() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/json", "text/plain", "text/html", "application/octet-stream"
        });
        startActivityForResult(i, REQ_JSON);
    }

    private void pickPdf() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/pdf", "application/octet-stream"
        });
        startActivityForResult(i, REQ_PDF);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_JSON) {
            importJson(uri);
        } else if (requestCode == REQ_PDF) {
            importPdf(uri);
        }
    }

    private void importJson(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception("无法读取文件");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line).append('\n');
            reader.close();
            CourseParser.ParseResult result = CourseParser.parseStructured(sb.toString());
            if (result.courses.isEmpty()) throw new Exception("JSON 里没有课程");
            prepareAndPreview(result);
        } catch (Exception e) {
            showError("JSON 导入失败", e.getMessage());
        }
    }

    private void importPdf(Uri uri) {
        ProgressDialog progress = new ProgressDialog(this);
        progress.setMessage("正在解析 PDF 课表…");
        progress.setCancelable(false);
        progress.show();
        new Thread(() -> {
            try {
                CourseParser.ParseResult result = PdfCourseParser.parsePdf(this, uri);
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    progress.dismiss();
                    prepareAndPreview(result);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    progress.dismiss();
                    showError("PDF 识别失败", e.getMessage());
                });
            }
        }, "pdf-timetable-parse").start();
    }

    private void prepareAndPreview(CourseParser.ParseResult result) {
        Store store = Store.get(this);
        if (result.semester.startDate == null || result.semester.startDate.isEmpty()) {
            result.semester.startDate = Semester.defaultStartFor(result.semester.name);
        }
        if (result.semester.totalWeeks < 1) result.semester.totalWeeks = 20;
        if (result.student.major == null || result.student.major.isEmpty()) {
            result.student.major = store.student.major;
        }
        if (result.student.className == null || result.student.className.isEmpty()) {
            result.student.className = store.student.className;
        }
        if (result.student.name == null || result.student.name.isEmpty()) {
            result.student.name = store.student.name;
        }
        if (result.student.id == null || result.student.id.isEmpty()) {
            result.student.id = store.student.id;
        }
        ImportSession.result = result;
        startActivity(new Intent(this, ImportPreviewActivity.class));
        finish();
    }

    private void showError(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message == null || message.trim().isEmpty()
                        ? "没有识别到课程" : message)
                .setPositiveButton("知道了", null)
                .show();
    }
}
