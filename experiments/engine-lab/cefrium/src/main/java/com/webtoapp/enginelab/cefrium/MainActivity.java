package com.webtoapp.enginelab.cefrium;
import android.content.Intent;
import android.view.View;
import com.cefrium.CefriumBrowser;
import com.webtoapp.enginelab.LabActivity;
public class MainActivity extends LabActivity {
    @Override protected String engineName() { return "Cefrium 0.23.0 / Chromium"; }
    @Override protected Engine createEngine() {
        CefriumBrowser browser = CefriumBrowser.createWithSurface(this);
        return new Engine() {
            public View view() { return browser.getSurfaceContainer(); }
            public void load(String url) { browser.loadUrl(url); }
            public void html(String html) { browser.loadHtml(html); }
            public boolean canBack() { return browser.canGoBack(); }
            public void back() { browser.goBack(); }
            public void reload() { browser.reload(); }
            public void close() { browser.close(); }
            public void pause() { browser.onPause(); }
            public void resume() { browser.onResume(); }
            public void activityResult(int req, int result, Intent data) { browser.onActivityResult(req,result,data); }
            public void permissions(int req,String[] p,int[] r) { browser.onRequestPermissionsResult(req,p,r); }
        };
    }
}
