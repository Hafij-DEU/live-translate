package com.hafij.screenlingo;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Shows a running update over one screen: the download, the wait for Android's install screen, or what failed. */
final class UpdateProgress implements UpdateInstall.Listener {
    private final Activity activity;
    private AlertDialog dialog;
    private TextView text;
    private ProgressBar bar;

    UpdateProgress(Activity activity) {
        this.activity = activity;
    }

    void resume() {
        UpdateInstall.resumed(activity, this);
    }

    void pause() {
        UpdateInstall.paused(activity);
        close();
    }

    private void close() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    @Override
    public void onUpdate(int state, int percent, String error) {
        if (state == UpdateInstall.IDLE || state == UpdateInstall.PERMISSION) {
            close();
            return;
        }
        if (state == UpdateInstall.FAILED) {
            close();
            dialog = new AlertDialog.Builder(activity)
                    .setTitle(R.string.update_not_installed)
                    .setMessage(error)
                    .setNegativeButton(R.string.update_close, (d, w) -> UpdateInstall.cancel(activity))
                    .setPositiveButton(R.string.update_open_page, (d, w) -> {
                        UpdateInstall.cancel(activity);
                        UpdateCheck.openPage(activity);
                    })
                    .setOnCancelListener(d -> UpdateInstall.cancel(activity))
                    .show();
            return;
        }
        if (dialog == null) open();
        boolean loading = state == UpdateInstall.DOWNLOADING;
        bar.setIndeterminate(!loading || percent < 0);
        bar.setProgress(Math.max(0, percent));
        text.setText(!loading ? activity.getString(R.string.update_confirm)
                : percent < 0 ? activity.getString(R.string.update_downloading)
                : activity.getString(R.string.update_downloading_percent, percent));
    }

    private void open() {
        int side = Math.round(24 * activity.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(side, side / 2, side, 0);
        text = new TextView(activity);
        text.setTextSize(15);
        text.setTextColor(activity.getColor(R.color.text_primary));
        bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        box.addView(text);
        box.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.update_installing)
                .setView(box)
                .setCancelable(false)
                .setNegativeButton(android.R.string.cancel, (d, w) -> UpdateInstall.cancel(activity))
                .show();
    }
}
