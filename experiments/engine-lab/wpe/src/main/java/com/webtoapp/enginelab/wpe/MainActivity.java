package com.webtoapp.enginelab.wpe;
import android.view.View;
import org.wpewebkit.wpeview.WPEView;
import com.webtoapp.enginelab.LabActivity;
public class MainActivity extends LabActivity {
    @Override protected String engineName() { return "WPE Android 0.3.3 / WebKit 2.50.6"; }
    @Override protected Engine createEngine() {
        WPEView browser = new WPEView(this);
        return new Engine() {
            public View view() { return browser; }
            public void load(String url) { browser.loadUrl(url); }
            public void html(String html) { browser.loadHtml(html,null); }
            public boolean canBack() { return browser.canGoBack(); }
            public void back() { browser.goBack(); }
            public void reload() { browser.reload(); }
            public void close() { browser.destroy(); }
        };
    }
}
