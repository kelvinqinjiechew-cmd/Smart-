package com.example.map;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

/**
 * Event Parking (search).
 * Visitors who do not know the campus search for an event here.
 * Tapping an event opens EventDetailActivity (venue on the map + recommended parking).
 */
public class EventParkingActivity extends AppCompatActivity {

    private DatabaseHelper db;

    private EditText etSearch;
    private LinearLayout listEvents;
    private TextView tvNoEvents;

    // =================================
    // ON CREATE
    // =================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // 1. Load XML
        setContentView(R.layout.activity_event_parking);

        // 2. Open the database
        db = new DatabaseHelper(this);

        // 3. Connect views
        TextView tvBack = findViewById(R.id.tvBack);
        etSearch = findViewById(R.id.etSearch);
        listEvents = findViewById(R.id.listEvents);
        tvNoEvents = findViewById(R.id.tvNoEvents);

        tvBack.setOnClickListener(v -> finish());

        // 4. Update the list every time the user types
        etSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                showEvents(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // 5. Show all events at first
        showEvents("");
    }

    // =================================
    // EVENT LIST
    // =================================

    private void showEvents(String searchText) {

        List<DatabaseHelper.Event> events = db.searchEvents(searchText);

        listEvents.removeAllViews();

        if (events.isEmpty()) {
            tvNoEvents.setVisibility(View.VISIBLE);
            return;
        }

        tvNoEvents.setVisibility(View.GONE);

        for (DatabaseHelper.Event event : events) {
            listEvents.addView(createEventCard(event));
        }
    }

    private TextView createEventCard(DatabaseHelper.Event event) {

        // Line 1 (bold): event name.  Line 2-3: venue and date.
        String text = event.name + "\n" + event.venue + "\n" + event.date;

        SpannableString spannable = new SpannableString(text);
        spannable.setSpan(new StyleSpan(Typeface.BOLD), 0, event.name.length(),
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

        TextView card = new TextView(this);

        card.setText(spannable);
        card.setTextSize(16);
        card.setTextColor(Color.parseColor("#22302D"));
        card.setBackgroundResource(R.drawable.input_background);

        int padding = dp(14);
        card.setPadding(padding, padding, padding, padding);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);

        params.setMargins(dp(10), 0, dp(10), dp(10));

        card.setLayoutParams(params);

        // Tap the event -> venue map and recommended parking
        card.setOnClickListener(v -> {

            Intent intent = new Intent(this, EventDetailActivity.class);
            intent.putExtra(EventDetailActivity.EXTRA_EVENT_ID, event.id);
            startActivity(intent);
        });

        return card;
    }

    private int dp(int value) {

        return (int) (value * getResources().getDisplayMetrics().density);
    }

    // =================================
    // CLOSE DATABASE
    // =================================

    @Override
    protected void onDestroy() {

        if (db != null) {
            db.close();
        }

        super.onDestroy();
    }
}
