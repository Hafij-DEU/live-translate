package com.hafij.screenlingo;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** What's new: one card per release, the latest open and the older ones collapsed. */
public class WhatsNewActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_whats_new);
        EdgeToEdge.apply(this, findViewById(R.id.root), findViewById(R.id.header), findViewById(R.id.content));
        findViewById(R.id.back).setOnClickListener(v -> finish());
        try {
            addReleases(findViewById(R.id.content));
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("The changelog inside the app is damaged", e);
        }
    }

    /** Adds the installed version and the releases before it. */
    private void addReleases(ViewGroup list) throws IOException, JSONException {
        JSONArray all = WhatsNew.changelog(this);
        String installed = WhatsNew.version(this);
        int start = 0;
        for (int i = 0; i < all.length(); i++) {
            if (all.getJSONObject(i).getString("version").equals(installed)) start = i;
        }
        int end = Math.min(all.length(), start + WhatsNew.SHOWN_RELEASES);
        for (int i = start; i < end; i++) {
            addCard(list, all.getJSONObject(i), i == start, i == start && WhatsNew.showNewTags(this));
        }
    }

    private void addCard(ViewGroup list, JSONObject release, boolean latest, boolean tags) throws JSONException {
        LayoutInflater inflater = getLayoutInflater();
        View card = inflater.inflate(R.layout.item_release, list, false);
        TextView title = card.findViewById(R.id.release_version);
        title.setText(getString(R.string.about_version, release.getString("version")));
        TextView date = card.findViewById(R.id.release_date);
        date.setText(LocalDate.parse(release.getString("date"))
                .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)));

        ViewGroup changes = card.findViewById(R.id.release_changes);
        JSONArray items = release.getJSONArray("changes");
        for (int i = 0; i < items.length(); i++) {
            JSONArray item = items.getJSONArray(i);
            View row = inflater.inflate(R.layout.item_change, changes, false);
            TextView kind = row.findViewById(R.id.change_kind);
            kind.setText(item.getString(0));
            kind.setBackgroundTintList(ColorStateList.valueOf(getColor(kindColor(item.getString(0)))));
            ((TextView) row.findViewById(R.id.change_text)).setText(item.getString(1));
            row.findViewById(R.id.change_new).setVisibility(tags ? View.VISIBLE : View.GONE);
            changes.addView(row);
        }

        View head = card.findViewById(R.id.release_head);
        View arrow = card.findViewById(R.id.release_arrow);
        setOpen(arrow, changes, latest);
        head.setOnClickListener(v -> setOpen(arrow, changes, changes.getVisibility() != View.VISIBLE));
        list.addView(card);
    }

    private void setOpen(View arrow, View changes, boolean open) {
        changes.setVisibility(open ? View.VISIBLE : View.GONE);
        arrow.setRotation(open ? 180 : 0);
        arrow.setContentDescription(getString(open ? R.string.collapse : R.string.expand));
    }

    private static int kindColor(String kind) {
        switch (kind) {
            case "New":
                return R.color.c_violet;
            case "Improved":
                return R.color.c_blue;
            case "Fixed":
                return R.color.c_green;
            default:
                return R.color.c_orange;
        }
    }
}
