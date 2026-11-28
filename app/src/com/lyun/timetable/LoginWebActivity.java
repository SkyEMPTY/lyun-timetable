package com.lyun.timetable;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public class LoginWebActivity extends Activity {

    private static final String PORTAL_URL = "https://app.lyun.edu.cn/adminService/serviceHallIndex/admin/index";
    private static final String SCHEDULE_URL = "https://jw.lyun.edu.cn/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151&layout=default";

    private WebView webView;
    private ProgressBar topProgress;
    private LinearLayout statusBar;
    private ProgressBar statusProgress;
    private TextView statusText;
    private TextView retry;
    private boolean extracting = false;
    private boolean loadingSchedule = false;
    private boolean imported = false;
    private boolean watchingPortal = false;
    private boolean autoRefresh = false;
    private int portalTries = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        autoRefresh = getIntent() != null
                && getIntent().getBooleanExtra("auto_refresh", false);
        LoginSession.restore(this);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        bar.setBackgroundColor(Ui.SURFACE);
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
        titleCol.addView(Ui.text(this, "登录融合门户", 17, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, "龙岩学院 · 统一身份认证", 9.8f, Ui.MUTED, false));

        TextView retryTop = Ui.text(this, "识别课表", 11.5f, Ui.PRIMARY, true);
        retryTop.setGravity(Gravity.CENTER);
        retryTop.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
        retryTop.setPadding(Ui.dp(this, 11), Ui.dp(this, 7), Ui.dp(this, 11), Ui.dp(this, 7));
        retryTop.setClickable(true);
        retryTop.setOnClickListener(v -> manualRecognize());
        bar.addView(retryTop);

        LinearLayout tip = new LinearLayout(this);
        tip.setOrientation(LinearLayout.HORIZONTAL);
        tip.setGravity(Gravity.CENTER_VERTICAL);
        tip.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        tip.setBackgroundColor(0xFFF3F7FF);
        IconView lock = new IconView(this, IconView.Kind.INFO, Ui.PRIMARY);
        tip.addView(lock, new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        TextView tipText = Ui.text(this, autoRefresh
                        ? "正在使用已保存的登录状态自动刷新课表；失效时请重新登录"
                        : (LoginSession.hasSession(this)
                        ? "已保存登录状态；登录后自动打开课表，失败时点右上角重试"
                        : "登录后自动打开课表；识别失败时点右上角“识别课表”重试"),
                9.6f, 0xFF4C6085, false);
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ttlp.leftMargin = Ui.dp(this, 7);
        tip.addView(tipText, ttlp);
        root.addView(tip);

        topProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        topProgress.setIndeterminate(false);
        topProgress.setMax(100);
        topProgress.setProgress(0);
        topProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        topProgress.setBackgroundColor(0xFFEFF3FA);
        root.addView(topProgress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 2)));

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        webView = new WebView(this);
        webView.setBackgroundColor(0xFFFFFFFF);
        body.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.HORIZONTAL);
        statusBar.setGravity(Gravity.CENTER_VERTICAL);
        statusBar.setPadding(Ui.dp(this, 16), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
        statusBar.setBackgroundColor(Ui.SURFACE);
        statusBar.setElevation(Ui.dp(this, 10));
        statusBar.setVisibility(View.GONE);
        statusProgress = new ProgressBar(this);
        statusProgress.setIndeterminate(true);
        statusProgress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        statusBar.addView(statusProgress, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20)));
        statusText = Ui.text(this, "正在读取课表…", 12.5f, Ui.TEXT_SOFT, true);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stlp.leftMargin = Ui.dp(this, 10);
        statusBar.addView(statusText, stlp);
        retry = Ui.text(this, "识别课表", 12, Ui.PRIMARY, true);
        retry.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        retry.setVisibility(View.GONE);
        retry.setClickable(true);
        retry.setOnClickListener(v -> manualRecognize());
        statusBar.addView(retry);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.BOTTOM;
        body.addView(statusBar, slp);

        setContentView(root);
        configureWebView();
        if (autoRefresh) showStatus("正在自动刷新课表…", false);
        webView.loadUrl(PORTAL_URL);
    }

    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSaveFormData(false);
        s.setSavePassword(false);
        // Campus legacy SSO may embed HTTP pages inside the HTTPS portal.
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);
        // Use the same desktop DOM as the verified "个人课表查询" page.
        s.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36");
        if (Build.VERSION.SDK_INT >= 26) {
            // Never let the Android autofill service silently populate school credentials.
            webView.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        }

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new Bridge(), "LYUN");
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                topProgress.setProgress(newProgress);
                topProgress.setVisibility(newProgress >= 100 ? View.INVISIBLE : View.VISIBLE);
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(Uri.parse(url));
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                topProgress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                topProgress.setVisibility(View.INVISIBLE);
                LoginSession.capture(LoginWebActivity.this);
                injectCss();
                if (url == null) return;
                if (url.contains("xskbcx_cxXskbcxIndex")) {
                    stopPortalWatcher();
                    loadingSchedule = false;
                    extractSchedule();
                    return;
                }
                if (url.contains("/sso/lyoauthlogin")) {
                    showStatus("正在通过融合门户接入正方教务…", false);
                    return;
                }
                if (url.contains("login_slogin")) {
                    loadingSchedule = false;
                    if (url.contains("ticket=") || url.contains("code=")) {
                        showStatus("正在完成统一认证…", false);
                    } else {
                        showStatus("统一认证未完成，请返回融合门户重新登录", true);
                    }
                    return;
                }
                if (url.contains("index_initMenu") || url.contains("/jwglxt/xtgl/index")) {
                    loadSchedulePage();
                    return;
                }
                if (url.contains("app.lyun.edu.cn")) {
                    hideStatus();
                    startPortalWatcher();
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    loadingSchedule = false;
                    showError("网络连接失败，请检查网络后重试");
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, android.net.http.SslError error) {
                String url = error == null ? "" : error.getUrl();
                android.util.Log.w("LYUNLogin", "SSL " + url + " " + (error == null ? "" : error.getPrimaryError()));
                if (url != null && url.contains("lyun.edu.cn")) {
                    handler.proceed();
                    return;
                }
                handler.cancel();
                showError("安全证书校验失败，已停止加载");
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                Ui.toast(LoginWebActivity.this, "页面进程已退出，请重新打开");
                finish();
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog,
                                          boolean isUserGesture, Message resultMsg) {
                WebView popup = new WebView(LoginWebActivity.this);
                popup.getSettings().setJavaScriptEnabled(true);
                popup.getSettings().setDomStorageEnabled(true);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                        webView.loadUrl(request.getUrl().toString());
                        return true;
                    }

                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, String url) {
                        webView.loadUrl(url);
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }
        });
    }

    private boolean handleUrl(Uri uri) {
        if (uri == null) return false;
        String scheme = uri.getScheme();
        if (scheme == null) return false;
        if (scheme.equals("http") || scheme.equals("https")) {
            String host = uri.getHost();
            if (host != null && (host.equals("lyun.edu.cn") || host.endsWith(".lyun.edu.cn"))) {
                return false;
            }
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (Exception ignored) {
            }
            return true;
        }
        if (scheme.equals("tel") || scheme.equals("mailto")) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (Exception ignored) {
            }
            return true;
        }
        return true;
    }

    private void injectCss() {
        String css = "javascript:(function(){"
                + "var m=document.querySelector('meta[name=viewport]');"
                + "if(!m){m=document.createElement('meta');m.name='viewport';document.head.appendChild(m);}"
                + "m.content='width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no';"
                + "var s=document.getElementById('lyun-style');"
                + "if(!s){s=document.createElement('style');s.id='lyun-style';document.head.appendChild(s);}"
                + "s.innerHTML=\"body{background:#f5f7fb!important;}\""
                + "+\".container_1170{width:100%!important;max-width:100%!important;padding:0 14px!important;}\""
                + "+\".sl_log_top{padding:16px 0 8px!important;}\""
                + "+\".sl_log_top .logo_1 img{height:38px!important;margin-top:2px!important;}\""
                + "+\".sl_log_top #xtmc{font-size:18px!important;color:#172033!important;font-weight:600!important;vertical-align:middle!important;}\""
                + "+\".sl_log_bor4{background:#fff!important;border-radius:18px!important;padding:8px 4px 18px!important;border:0!important;box-shadow:0 10px 28px rgba(23,32,51,.07)!important;}\""
                + "+\".sl_log_lf{display:none!important;}\""
                + "+\".sl_log_rt{width:100%!important;float:none!important;}\""
                + "+\".sl_log_rt .tab-content{padding:6px 12px!important;}\""
                + "+\".sl_log_rt h5{font-size:19px!important;font-weight:600!important;color:#172033!important;margin:12px 0 18px!important;}\""
                + "+\".form-control{height:46px!important;font-size:16px!important;border-radius:10px!important;border-color:#e3e9f3!important;}\""
                + "+\".input-group-addon{background:#f7f9fd!important;border-color:#e3e9f3!important;border-radius:10px 0 0 10px!important;}\""
                + "+\".btn-primary,.btn-block{height:46px!important;font-size:16px!important;border-radius:10px!important;background:#356df3!important;border-color:#356df3!important;}\""
                + "+\"#dlktsxx{font-size:13px!important;border-radius:10px!important;}\""
                + "+\".footer{display:none!important;}\""
                + "+\".sl_log_ewm{display:none!important;}\""
                + "+\".input-group{margin-bottom:4px!important;}\";"
                + "})()";
        webView.evaluateJavascript(css, null);
    }

    private void startPortalWatcher() {
        if (watchingPortal || extracting || imported) return;
        watchingPortal = true;
        portalTries = 0;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!watchingPortal) return;
                String current = webView.getUrl();
                if (current == null || !current.contains("app.lyun.edu.cn")) {
                    watchingPortal = false;
                    return;
                }
                webView.evaluateJavascript(findAndClickScheduleJs(), value -> {
                    if (!watchingPortal) return;
                    if (value != null && value.contains("LOGIN")) {
                        watchingPortal = false;
                        hideStatus();
                    } else if (value != null && value.contains("CLICKED")) {
                        watchingPortal = false;
                        loadingSchedule = true;
                        showStatus("已找到“学生课表查询”，正在打开…", false);
                        handler.postDelayed(() -> {
                            String u = webView.getUrl();
                            if (u != null && u.contains("app.lyun.edu.cn")) {
                                loadingSchedule = false;
                                showError("没有自动打开课表，请点右上角“学生课表”或手动点击门户里的入口");
                            }
                        }, 9000);
                    } else if (++portalTries < 18) {
                        handler.postDelayed(this, 1000);
                    } else {
                        watchingPortal = false;
                        showError("完成融合门户登录后，点右上角“学生课表”继续");
                    }
                });
            }
        }, 1200);
    }

    private void stopPortalWatcher() {
        watchingPortal = false;
        handler.removeCallbacksAndMessages(null);
    }

    private void manualRecognize() {
        String url = webView == null ? null : webView.getUrl();
        if (url != null && url.contains("xskbcx_cxXskbcxIndex")) {
            extracting = false;
            imported = false;
            extractSchedule();
            return;
        }
        if (url != null && url.contains("jw.lyun.edu.cn")) {
            loadingSchedule = false;
            loadSchedulePage();
            return;
        }
        openStudentSchedule();
    }

    private void openStudentSchedule() {
        String url = webView.getUrl();
        if (url != null && url.contains("xskbcx_cxXskbcxIndex")) {
            extractSchedule();
            return;
        }
        if (url == null || !url.contains("app.lyun.edu.cn")) {
            webView.loadUrl(PORTAL_URL);
            return;
        }
        showStatus("正在查找“学生课表查询”…", false);
        webView.evaluateJavascript(findAndClickScheduleJs(), value -> {
            if (value != null && value.contains("CLICKED")) {
                loadingSchedule = true;
                handler.postDelayed(() -> {
                    String u = webView.getUrl();
                    if (u != null && u.contains("app.lyun.edu.cn")) {
                        loadingSchedule = false;
                        showError("没有自动打开课表，请手动点击门户里的“学生课表查询”");
                    }
                }, 9000);
            } else {
                showError("还没有登录或门户应用尚未加载，请先完成登录");
            }
        });
    }

    private String findAndClickScheduleJs() {
        return "(function(){"
                + "var pw=document.querySelectorAll('input[type=password]');"
                + "for(var pi=0;pi<pw.length;pi++){if(pw[pi].offsetParent)return 'LOGIN';}"
                + "var bodyText=(document.body?document.body.innerText:'').replace(/\\s+/g,'');"
                + "if(bodyText.indexOf('忘记密码')>=0||bodyText.indexOf('获取手机验证码')>=0||bodyText.indexOf('请输入登录密码')>=0)return 'LOGIN';"
                + "try{window.open=function(u){if(u)location.href=u;return null;};}catch(e){}"
                + "var all=document.querySelectorAll('*');"
                + "function lookup(match){"
                + "var hits=[];for(var i=0;i<all.length;i++){var e=all[i];"
                + "if(!e.offsetParent)continue;var t=(e.textContent||'').replace(/\\s+/g,'');"
                + "if(t.length<=24&&match(t))hits.push(e);}return hits;}"
                + "var hits=lookup(function(t){return t==='学生课表查询';});"
                + "if(!hits.length)hits=lookup(function(t){return t.indexOf('课表')>=0&&t.length<=12;});"
                + "if(!hits.length)hits=lookup(function(t){return t==='教务系统';});"
                + "if(!hits.length)hits=lookup(function(t){return t.indexOf('教务')>=0&&t.length<=10;});"
                + "if(!hits.length)return 'NOT_FOUND';"
                + "var el=hits[hits.length-1],clickable=null;"
                + "for(var j=0;j<7&&el;j++){"
                + "if(el.tagName==='A'||el.tagName==='BUTTON'||el.getAttribute('onclick')||el.getAttribute('role')==='button'){clickable=el;break;}"
                + "el=el.parentElement;}"
                + "if(clickable&&clickable.tagName==='A'&&clickable.href){location.href=clickable.href;}"
                + "else{(clickable||hits[hits.length-1]).click();}"
                + "return 'CLICKED';"
                + "})()";
    }

    private void loadSchedulePage() {
        if (loadingSchedule) return;
        loadingSchedule = true;
        hideStatus();
        webView.loadUrl(SCHEDULE_URL);
    }

    private void extractSchedule() {
        if (extracting || imported) return;
        extracting = true;
        showStatus("正在读取课表…", false);
        String js = "(function(){"
                + "function clean(s){return (s||'').replace(/\\s+/g,' ').trim();}"
                + "function weeks(text){"
                + "var out={};text=(text||'').replace(/（/g,'(').replace(/）/g,')').replace(/，/g,',');"
                + "text.split(',').forEach(function(part){"
                + "if(!part.trim())return;var odd=part.indexOf('单')>=0,even=part.indexOf('双')>=0;"
                + "var cut=part.indexOf('周');if(cut>=0)part=part.substring(0,cut);"
                + "var re=/(\\d+)\\s*[-~—至]\\s*(\\d+)/g,m;"
                + "while((m=re.exec(part))){var a=+m[1],b=+m[2];for(var i=Math.min(a,b);i<=Math.max(a,b);i++){if(odd&&!even&&i%2===0)continue;if(even&&!odd&&i%2===1)continue;if(i>=1&&i<=30)out[i]=1;}}"
                + "part=part.replace(/(\\d+)\\s*[-~—至]\\s*(\\d+)/g,' ');"
                + "var re2=/\\d+/g;while((m=re2.exec(part))){var n=+m[0];if(odd&&!even&&n%2===0)continue;if(even&&!odd&&n%2===1)continue;if(n>=1&&n<=30)out[n]=1;}"
                + "});return Object.keys(out).map(Number).sort(function(a,b){return a-b;});}"
                + "try{"
                + "var table=document.querySelector('#kbgrid_table_0');"
                + "if(!table){window.LYUN.onError('没有找到课表页面，请确认已经登录并打开“个人课表查询”');return;}"
                + "var title=clean((table.querySelector('.timetable_title')||{}).textContent||'');"
                + "var sid='';var sm=title.match(/学号[：:]\\s*(\\d+)/);if(sm)sid=sm[1];"
                + "var name='';var nameNode=table.querySelector('.timetable_title');"
                + "if(nameNode){var raw='';for(var ni=0;ni<nameNode.childNodes.length;ni++){var nn=nameNode.childNodes[ni];if(nn.nodeType===3)raw+=' '+nn.textContent;}"
                + "var nm=raw.match(/([\\u4e00-\\u9fa5]{2,4})的课表/);if(nm)name=nm[1];}"
                + "var term='';var termEl=table.querySelector('.timetable_title h6');if(termEl)term=clean(termEl.textContent);"
                + "var courses=[];"
                + "table.querySelectorAll('td[id]').forEach(function(td){"
                + "var idm=/^(\\d+)-(\\d+)$/.exec(td.id||'');if(!idm)return;"
                + "var day=parseInt(idm[1],10);"
                + "td.querySelectorAll('.timetable_con').forEach(function(block){"
                + "var t=block.querySelector('.title');if(!t)return;"
                + "var full=clean(t.textContent);if(!full)return;"
                + "var note='';var noteM=full.match(/^【([^】]*)】/);if(noteM){note=noteM[1];full=full.substring(noteM[0].length).trim();}"
                + "var ps=block.querySelectorAll('p');if(ps.length<3)return;"
                + "var timeText=clean(ps[0].textContent);"
                + "var sec=/(\\d+)\\s*[-~—]\\s*(\\d+)\\s*节/.exec(timeText);"
                + "var start=sec?+sec[1]:parseInt(idm[2],10);var end=sec?+sec[2]:start;"
                + "var wi=timeText.indexOf(')');var weekText=wi>=0?timeText.substring(wi+1):timeText;"
                + "var w=weeks(weekText);if(!w.length)return;"
                + "var loc=clean(ps[1].textContent);if(loc.indexOf('东肖校区')===0){var rest=loc.substring(4).trim();loc='东肖校区'+(rest?' '+rest:'');}"
                + "var teacher=clean(ps[2].textContent);"
                + "courses.push({name:full,teacher:teacher,location:loc,note:note,day:day,start:start,end:end,weeks:w});"
                + "});});"
                + "if(!courses.length){window.LYUN.onError('识别到的课程为空，请确认当前学期课表已加载');return;}"
                + "var payload={term:term,student:{name:name,id:sid,major:'',className:'',college:'龙岩学院'},courses:courses};"
                + "window.LYUN.onResult(JSON.stringify(payload),location.href);"
                + "}catch(e){window.LYUN.onError('解析课表失败：'+(e&&e.message?e.message:e));}"
                + "})()";
        webView.evaluateJavascript(js, value -> {
            // The bridge handles the actual payload. If JS itself could not run, surface it.
            if (value == null) {
                extracting = false;
                showError("读取失败，请重试");
            }
        });
    }

    private void handleResult(String raw) {
        extracting = false;
        try {
            CourseParser.ParseResult result = CourseParser.parseStructured(raw);
            if (result.courses.isEmpty()) {
                showError("没有识别到课程，请重试");
                return;
            }
            Store store = Store.get(this);
            if (result.student.hasName()) {
                if (result.student.major == null || result.student.major.isEmpty()) {
                    result.student.major = store.student.major;
                }
                if (result.student.className == null || result.student.className.isEmpty()) {
                    result.student.className = store.student.className;
                }
                if (result.student.college == null || result.student.college.isEmpty()) {
                    result.student.college = store.student.college;
                }
            }
            result.semester.startDate = Semester.defaultStartFor(result.semester.name);
            if (result.semester.totalWeeks < 1) result.semester.totalWeeks = 20;
            LoginSession.capture(this);
            if (autoRefresh) {
                if (store.semester != null && result.semester != null
                        && result.semester.name != null
                        && result.semester.name.equals(store.semester.name)) {
                    if (store.semester.startDate != null && !store.semester.startDate.isEmpty()) {
                        result.semester.startDate = store.semester.startDate;
                    }
                    if (store.semester.totalWeeks > 0) {
                        result.semester.totalWeeks = store.semester.totalWeeks;
                    }
                }
                store.replace(result);
                store.autoRefreshLastDate = java.time.LocalDate.now().toString();
                store.autoRefreshAttemptDate = store.autoRefreshLastDate;
                store.saveAll();
                TimetableRefreshScheduler.schedule(this);
                ImportSession.result = null;
                Ui.toast(this, "课表已自动刷新");
                imported = true;
                finish();
                return;
            }
            ImportSession.result = result;
            showStatus("识别成功，正在生成预览…", false);
            imported = true;
            startActivity(new Intent(this, ImportPreviewActivity.class));
            finish();
        } catch (Exception e) {
            showError("课表解析失败，请重试");
        }
    }

    private void showStatus(String text, boolean error) {
        statusBar.setVisibility(View.VISIBLE);
        statusText.setText(text);
        statusText.setTextColor(error ? Ui.RED : Ui.TEXT_SOFT);
        statusProgress.setVisibility(error ? View.GONE : View.VISIBLE);
        retry.setVisibility(error ? View.VISIBLE : View.GONE);
    }

    private void showError(String text) {
        extracting = false;
        showStatus(text, true);
    }

    private void hideStatus() {
        statusBar.setVisibility(View.GONE);
        statusProgress.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
    }

    public class Bridge {
        @JavascriptInterface
        public void onResult(final String json, final String meta) {
            runOnUiThread(() -> handleResult(json));
        }

        @JavascriptInterface
        public void onError(final String message) {
            runOnUiThread(() -> showError(message == null || message.isEmpty()
                    ? "识别失败，请重试" : message));
        }
    }

    @Override
    protected void onPause() {
        LoginSession.capture(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        LoginSession.capture(this);
        if (webView != null) {
            webView.removeJavascriptInterface("LYUN");
            webView.destroy();
        }
        super.onDestroy();
    }
}
