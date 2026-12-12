package com.mohammedmustafa.almizan.bakery;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;

/** Translates dialog chrome and choices using the same offline dictionary as the screens. */
public final class LocalizedAlertDialogBuilder extends AlertDialog.Builder {
    private final Context context;
    public LocalizedAlertDialogBuilder(Context context) { super(context); this.context=context; }
    @Override public LocalizedAlertDialogBuilder setTitle(CharSequence title) { super.setTitle(UiText.translate(context, title == null ? null : title.toString())); return this; }
    @Override public LocalizedAlertDialogBuilder setMessage(CharSequence message) { super.setMessage(UiText.translate(context, message == null ? null : message.toString())); return this; }
    @Override public LocalizedAlertDialogBuilder setPositiveButton(CharSequence text, DialogInterface.OnClickListener listener) { super.setPositiveButton(UiText.translate(context, text == null ? null : text.toString()), listener); return this; }
    @Override public LocalizedAlertDialogBuilder setNegativeButton(CharSequence text, DialogInterface.OnClickListener listener) { super.setNegativeButton(UiText.translate(context, text == null ? null : text.toString()), listener); return this; }
    @Override public LocalizedAlertDialogBuilder setNeutralButton(CharSequence text, DialogInterface.OnClickListener listener) { super.setNeutralButton(UiText.translate(context, text == null ? null : text.toString()), listener); return this; }
    @Override public LocalizedAlertDialogBuilder setItems(CharSequence[] items, DialogInterface.OnClickListener listener) {
        CharSequence[] translated = new CharSequence[items.length];
        for (int i=0;i<items.length;i++) translated[i]=UiText.translate(context, items[i] == null ? null : items[i].toString());
        super.setItems(translated, listener); return this;
    }
    @Override public LocalizedAlertDialogBuilder setSingleChoiceItems(CharSequence[] items, int checked, DialogInterface.OnClickListener listener) {
        CharSequence[] translated = new CharSequence[items.length];
        for (int i=0;i<items.length;i++) translated[i]=UiText.translate(context, items[i] == null ? null : items[i].toString());
        super.setSingleChoiceItems(translated, checked, listener); return this;
    }
}
