package com.lyun.timetable;

/** Shared readable HTML shell for the two offline dictionaries. */
public final class DictionaryRender {

    private static final String CSS =
            "*{box-sizing:border-box;-webkit-text-size-adjust:100%;}"
            + "html,body{margin:0;padding:0;background:#fff;}"
            + "body{font-family:-apple-system,'Noto Sans SC',sans-serif;"
            + "font-size:%dpx;line-height:1.72;color:#172033;padding:14px 18px 44px;}"
            + ".dict-head{font-size:1.55em;font-weight:700;color:#0B57D0;"
            + "line-height:1.35;padding:2px 0 12px;margin:0 0 10px;"
            + "border-bottom:1px solid #E5EBF5;}"
            + ".dict-head span{font-size:.85em;color:#8A94A6;font-weight:400;}"
            + "div{margin:3px 0;} p{margin:6px 0;}"
            + "ul,ol{padding-left:22px;margin:6px 0;}"
            + "li{margin:5px 0;padding-left:1px;}"
            + "b,strong{color:#0B57D0;font-weight:700;} i,em{color:#8A5A00;}"
            + "a{color:#0B57D0;text-decoration:none;}"
            + "h1,h2,h3,h4{font-size:1.08em;line-height:1.4;margin:14px 0 6px;color:#172033;}"
            + "h1{font-size:1.25em;}"
            + "table{width:100%;border-collapse:collapse;margin:8px 0;}"
            + "td,th{padding:5px 6px;border-bottom:1px solid #EDF1F7;vertical-align:top;}"
            + "li:empty,div:empty,span:empty,p:empty,a:empty,ul:empty{display:none!important;"
            + "margin:0!important;padding:0!important;height:0!important;}"
            + "br+br{display:none;}"
            + ".lm-word{font-size:1.6em;color:#0B57D0;margin:0 0 8px;}"
            + ".lm-section{display:block;font-weight:700;color:#0B57D0;"
            + "margin:18px 0 6px;padding-top:10px;border-top:1px solid #E7ECF5;}"
            + ".lm-sense{display:inline-block;margin:10px 6px 3px 0;padding:1px 6px;"
            + "border-radius:5px;background:#EAF1FF;color:#0B57D0;font-size:.78em;}"
            + ".lm-example{display:block;margin:7px 0;padding-left:16px;"
            + "text-indent:-16px;color:#3B4658;}";

    private static final String CLEAN_JS =
            "(function(){function clean(){"
            + "document.querySelectorAll('script,style,link,iframe').forEach(function(e){e.remove();});"
            + "document.querySelectorAll('li,div,span,p,a,ul,ol').forEach(function(e){"
            + "if(!e.textContent.trim()&&!e.querySelector('img,audio,video'))e.remove();});"
            + "var first=document.body.querySelector('div');"
            + "if(first&&first.textContent.trim().length<90)first.classList.add('dict-head');"
            + "}if(document.readyState==='complete')clean();"
            + "else window.addEventListener('load',clean);})();";

    private static final String LONGMAN_JS =
            "(function(){function lm(){try{"
            + "document.querySelectorAll('span,div').forEach(function(e){"
            + "if(e.children.length)return;var t=e.textContent.trim();"
            + "if(t==='Longman Dictionary of Contemporary English 5++'"
            + "||t==='朗文当代英语 5++'||t==='LDOCE 5++'||t==='朗文 5++')e.remove();});"
            + "var input=document.querySelector('input');"
            + "if(input){var block=input.closest('div');"
            + "if(block){var node=block;while(node){var next=node.nextElementSibling;"
            + "node.remove();node=next;}}}"
            + "document.querySelectorAll('span,div').forEach(function(e){"
            + "var t=e.textContent.trim();"
            + "if(t==='Examples from the Corpus'||t==='Origin'"
            + "||t.indexOf('Related topics:')===0)e.classList.add('lm-section');"
            + "if(t==='MX'){e.textContent='释义';e.classList.add('lm-sense');}"
            + "if(t.charAt(0)==='•')e.classList.add('lm-example');});"
            + "var h=document.querySelector('h1');if(h)h.classList.add('lm-word');"
            + "}catch(e){}}if(document.readyState==='complete')lm();"
            + "else window.addEventListener('load',lm);})();";

    private DictionaryRender() {
    }

    public static String wrap(String body, int fontSizeSp) {
        return shell(body, fontSizeSp, CLEAN_JS);
    }

    public static String wrapLongman(String body, int fontSizeSp) {
        return shell(body, fontSizeSp, LONGMAN_JS + CLEAN_JS);
    }

    private static String shell(String body, int fontSizeSp, String script) {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=3\">"
                + "<style>" + CSS.replace("%d", String.valueOf(fontSizeSp))
                + "</style></head><body>" + body
                + "<script>" + script + "</script></body></html>";
    }
}
