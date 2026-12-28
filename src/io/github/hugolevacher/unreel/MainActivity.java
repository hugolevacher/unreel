package io.github.hugolevacher.unreel;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Says whether the service is on, and walks through turning it on. */
public class MainActivity extends Activity {
    private LinearLayout layout;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, padding);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(layout);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        layout.removeAllViews();
        if (BlockerService.running) {
            text(R.string.status_on, 22);
            button(R.string.turn_off, v -> openAccessibility());
            return;
        }
        text(R.string.status_off, 26);
        text(R.string.step_enable, 17);
        button(R.string.open_accessibility, v -> openAccessibility());
        text(R.string.step_restricted, 17);
        button(R.string.open_app_info, v -> startActivity(new Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))));
    }

    private void openAccessibility() {
        // Many phones scroll to and highlight the service named here; the others just open the list.
        String service = new ComponentName(this, BlockerService.class).flattenToString();
        Bundle highlight = new Bundle();
        highlight.putString(":settings:fragment_args_key", service);
        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", service)
            .putExtra(":settings:show_fragment_args", highlight));
    }

    private void text(int id, int size) {
        TextView view = new TextView(this);
        view.setText(id);
        view.setTextSize(size);
        view.setPadding(0, size * 2, 0, size);
        layout.addView(view);
    }

    private void button(int id, View.OnClickListener onClick) {
        Button view = new Button(this);
        view.setText(id);
        view.setOnClickListener(onClick);
        layout.addView(view);
    }
}
