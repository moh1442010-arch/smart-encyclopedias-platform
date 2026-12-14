package com.mohammedmustafa.almizan.bakery;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.LinearLayout;

/** Applies the selected offline UI language to every screen, including dynamically added controls. */
public abstract class LocalizedActivity extends Activity {
    private ViewTreeObserver.OnGlobalLayoutListener languageListener;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
    }
    @Override public void onContentChanged() {
        super.onContentChanged();
        final View decor = getWindow().getDecorView();
        if (languageListener != null && decor.getViewTreeObserver().isAlive())
            decor.getViewTreeObserver().removeOnGlobalLayoutListener(languageListener);
        languageListener = () -> UiText.apply(this, decor);
        decor.getViewTreeObserver().addOnGlobalLayoutListener(languageListener);
        decor.post(() -> UiText.apply(this, decor));
    }
    protected Button addLanguageButton(LinearLayout parent) {
        Button language = new Button(this);
        language.setAllCaps(false);
        language.setText(UiText.languageButtonLabel(this));
        language.setOnClickListener(v -> {
            UiText.toggle(this);
            language.setText(UiText.languageButtonLabel(this));
            UiText.apply(this, getWindow().getDecorView());
        });
        parent.addView(language);
        return language;
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        ThermalPrinterService.onPermissionResult(this,requestCode,grantResults);
    }
    @Override protected void onDestroy() {
        View decor = getWindow().getDecorView();
        if (languageListener != null && decor.getViewTreeObserver().isAlive())
            decor.getViewTreeObserver().removeOnGlobalLayoutListener(languageListener);
        super.onDestroy();
    }
}
