package com.adityatummuri.awesomewidgets.aw;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** One subclass per preset (see AwList); the subclass only names its preset. */
public abstract class AwProvider extends AppWidgetProvider {
    protected abstract String preset();

    @Override public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
        // keep the broadcast alive until the picture is drawn, so Android does not stop us half-way
        PendingResult r = goAsync();
        AwWidgets.update(ctx, ids, preset(), r::finish);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle options) {
        PendingResult r = goAsync();
        AwWidgets.update(ctx, new int[]{id}, preset(), r::finish);
    }

    @Override public void onDisabled(Context ctx) {
        AwWidgets.cancelIfUnused(ctx);
    }
}
